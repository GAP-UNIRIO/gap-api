package com.gap.api.Service;

import com.gap.api.Model.DTO.*;
import com.gap.api.Model.Entity.ApprovalStage;
import com.gap.api.Model.Entity.Annex;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Model.Entity.OrgUnit;
import com.gap.api.Model.Entity.User;
import com.gap.api.Repository.OrderRepository;
import com.gap.api.Repository.UserRepository;
import com.gap.api.Service.Interface.IOrderService;
import com.gap.api.Service.Interface.IOrderStatusService;
import com.gap.api.Service.Interface.IStorageService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class OrderService implements IOrderService {
    private static final HttpStatusCode UNPROCESSABLE_ENTITY = HttpStatusCode.valueOf(422);
    private static final int MAX_ANNEX_COUNT = 10;

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final IStorageService storageService;
    private final WorkflowEngineService workflowEngineService;
    private final ApprovalDecisionService approvalDecisionService;
    private final IOrderStatusService orderStatusService;
    private final NotificationService notificationService;
    private final OrderTypeAvailabilityService orderTypeAvailabilityService;
    private final OrderProtocolService orderProtocolService;
    private final OrderSensitiveDataService orderSensitiveDataService;

    @Override
    @Transactional
    public OrderResponse create(OrderRequest request, String authenticatedEmail) {
        if (request.annexes() != null && request.annexes().size() > MAX_ANNEX_COUNT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A request can contain at most 10 annexes");
        }
        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (!user.getId().equals(request.userId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cannot create an order for another user");
        }
        orderTypeAvailabilityService.assertOpen(user.getCourse(), request.orderType());
        List<AnnexRequest> requestedAnnexes = request.annexes() == null ? List.of() : request.annexes();
        for (AnnexRequest annex : requestedAnnexes) {
            if (!storageService.isTemporaryKeyIssued(annex.temporaryKey()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid temporary file key");
            if (!storageService.isTemporaryKeyIssuedForUser(annex.temporaryKey(), user.getId()))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot use another user's temporary file key");
            if (storageService.getTemporaryObjectSize(annex.temporaryKey()) > IStorageService.MAX_ANNEX_SIZE_BYTES)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Attachment exceeds the 5 MiB size limit");
        }

        Order order = new Order();
        order.setUser(user);
        order.setOrderType(request.orderType());
        order.setStatus(Order.OrderStatus.ABERTA);
        order.setExtraData(request.extraData());
        order.setProtocolNumber(orderProtocolService.nextProtocol(user.getCourse()));
        List<String> finalKeys = new ArrayList<>();
        try {
            order = orderRepository.save(order);
            orderSensitiveDataService.store(order, request.sensitiveData());
            for (AnnexRequest requested : requestedAnnexes) {
                String finalKey = storageService.moveToOrder(requested.temporaryKey(), order.getId(), requested.name());
                finalKeys.add(finalKey);
                Annex annex = new Annex();
                annex.setOrder(order);
                annex.setName(requested.name());
                annex.setContentType(requested.contentType());
                annex.setUrl(finalKey);
                order.getAnnexes().add(annex);
            }
            if (!requestedAnnexes.isEmpty()) order = orderRepository.save(order);
            workflowEngineService.instantiateWorkflowForOrder(order);
            Order createdOrder = order;
            order.getApprovalStages().stream()
                    .filter(stage -> stage.getStatus() == ApprovalStage.ApprovalStageStatus.PENDING)
                    .min(java.util.Comparator.comparingInt(ApprovalStage::getStepOrder))
                    .ifPresent(stage -> userRepository.findAllByOrgUnits_Id(stage.getResponsibleUnit().getId())
                            .forEach(recipient -> notificationService.createNotification(recipient, createdOrder,
                                    "Approval pending", "You have a pending approval for order #"
                                            + createdOrder.getId() + ".",
                                    "/orders/" + createdOrder.getId())));
            return toResponse(order);
        } catch (RuntimeException failure) {
            for (String key : finalKeys) {
                try { storageService.deleteObject(key); }
                catch (RuntimeException cleanupFailure) { failure.addSuppressed(cleanupFailure); }
            }
            throw failure;
        }
    }

    @Override
    public AnnexUploadResponse generateAnnexUploadUrl(AnnexUploadRequest request, String authenticatedEmail) {
        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        IStorageService.UploadUrlResponse response = storageService.generateUploadUrl(
                user.getId(), request.name(), request.contentType());
        return new AnnexUploadResponse(response.uploadUrl(), response.fileKey(), response.fields());
    }

    @Override
    @Transactional
    public OrderResponse cancel(Long orderId, String authenticatedEmail) {
        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (!order.getUser().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot cancel an order of another user");
        }
        if (order.getStatus() != Order.OrderStatus.ABERTA) {
            throw new ResponseStatusException(UNPROCESSABLE_ENTITY,
                    "Only orders with status ABERTA can be cancelled; current status is " + order.getStatus());
        }
        return toResponse(orderStatusService.transition(order, Order.OrderStatus.CANCELADA, user));
    }

    @Override
    @Transactional
    public OrderResponse decideStage(Long orderId, Long stageId, ApprovalDecisionRequest request,
                                     String authenticatedEmail) {
        ApprovalStage decidedStage = approvalDecisionService.decide(orderId, stageId, authenticatedEmail, request);
        return toResponse(decidedStage.getOrder());
    }

    @Override
    @Transactional
    public OrderResponse complete(Long orderId, String authenticatedEmail) {
        User actor = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));

        if (order.getStatus() != Order.OrderStatus.EM_ANALISE) {
            throw new ResponseStatusException(UNPROCESSABLE_ENTITY,
                    "Only orders under analysis can be completed after delivery.");
        }
        if (order.getApprovalStages().isEmpty() || order.getApprovalStages().stream()
                .anyMatch(stage -> stage.getStatus() != ApprovalStage.ApprovalStageStatus.APPROVED)) {
            throw new ResponseStatusException(UNPROCESSABLE_ENTITY,
                    "All approval stages must be approved before completing the order.");
        }

        OrgUnit secretaryUnit = order.getUser().getCourse() == null
                ? null : order.getUser().getCourse().getSecretaria();
        if (secretaryUnit == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The order owner's course has no secretary unit assigned.");
        }
        if (actor.getOrgUnits().stream().noneMatch(unit -> unit.getId().equals(secretaryUnit.getId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only a member of the secretary unit can complete the order.");
        }

        return toResponse(orderStatusService.transition(order, Order.OrderStatus.CONCLUIDA, actor));
    }

    @Override
    @Transactional
    public List<OrderResponse> findAll(String scope, String status, String authenticatedEmail, boolean administrator) {
        User actor = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Order.OrderStatus requestedStatus = parseStatus(status);
        List<Order> orders;
        if ("mine".equals(scope)) {
            orders = requestedStatus == null
                    ? orderRepository.findAllByUser_Id(actor.getId())
                    : orderRepository.findAllByUser_IdAndStatus(actor.getId(), requestedStatus);
        } else if ("unit".equals(scope)) {
            if (administrator) {
                orders = requestedStatus == null
                        ? orderRepository.findAll()
                        : orderRepository.findAllByStatus(requestedStatus);
            } else {
                List<Long> unitIds = actor.getOrgUnits().stream().map(OrgUnit::getId).filter(Objects::nonNull).toList();
                if (unitIds.isEmpty()) return List.of();
                orders = requestedStatus == null
                        ? orderRepository.findDistinctByApprovalStages_ResponsibleUnit_IdIn(unitIds)
                        : orderRepository.findDistinctByApprovalStages_ResponsibleUnit_IdInAndStatus(unitIds, requestedStatus);
            }
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Scope must be 'mine' or 'unit'");
        }
        return orders.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public OrderResponse findById(Long orderId, String authenticatedEmail, boolean administrator) {
        User actor = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        boolean ownsOrder = order.getUser().getId().equals(actor.getId());
        boolean responsibleForStage = order.getApprovalStages().stream()
                .map(ApprovalStage::getResponsibleUnit)
                .filter(Objects::nonNull)
                .anyMatch(unit -> actor.getOrgUnits().stream()
                        .anyMatch(userUnit -> userUnit.getId().equals(unit.getId())));
        if (!administrator && !ownsOrder && !responsibleForStage) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
        }
        return toResponse(order);
    }

    private Order.OrderStatus parseStatus(String status) {
        if (status == null || status.isBlank()) return null;
        try {
            return Order.OrderStatus.valueOf(status.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid order status: " + status);
        }
    }

    private OrderResponse toResponse(Order order) {
        List<AnnexResponse> annexes = order.getAnnexes().stream()
                .map(annex -> new AnnexResponse(annex.getId(), annex.getName(), annex.getContentType(), annex.getUrl()))
                .toList();
        return new OrderResponse(order.getId(), order.getProtocolNumber(), order.getUser().getId(),
                order.getOrderType(), order.getStatus(),
                order.getCreatedAt(), annexes, order.getApprovalStages().stream()
                .map(ApprovalStageResponse::from).toList());
    }
}

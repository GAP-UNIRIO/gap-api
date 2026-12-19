package com.gap.api.Service;

import com.gap.api.Model.DTO.AnnexRequest;
import com.gap.api.Model.DTO.AnnexUploadRequest;
import com.gap.api.Model.DTO.OrderRequest;
import com.gap.api.Model.DTO.ApprovalDecisionRequest;
import com.gap.api.Model.Entity.Annex;
import com.gap.api.Model.Entity.ApprovalStage;
import com.gap.api.Model.Entity.Course;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Model.Entity.OrgUnit;
import com.gap.api.Model.Entity.User;
import com.gap.api.Repository.OrderRepository;
import com.gap.api.Repository.UserRepository;
import com.gap.api.Service.Interface.IOrderStatusService;
import com.gap.api.Service.Interface.IStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock private OrderRepository orderRepository;
    @Mock private UserRepository userRepository;
    @Mock private IStorageService storageService;
    @Mock private WorkflowEngineService workflowEngineService;
    @Mock private ApprovalDecisionService approvalDecisionService;
    @Mock private IOrderStatusService orderStatusService;
    @Mock private NotificationService notificationService;
    @Mock private OrderTypeAvailabilityService orderTypeAvailabilityService;
    @Mock private OrderProtocolService orderProtocolService;
    @Mock private OrderSensitiveDataService orderSensitiveDataService;
    @InjectMocks private OrderService orderService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(7L);
        user.setName("Test User");
        user.setEmail("order-create@example.test");
        lenient().when(storageService.isTemporaryKeyIssuedForUser(anyString(), anyLong())).thenReturn(true);

    }

    @Test
    @DisplayName("@spec:AC-010 gera autorização para upload assinado")
    void generateAnnexUploadUrl_returnsStorageAuthorization() {
        var authorization = new IStorageService.UploadUrlResponse("https://s3.test", "temporary/key",
                Map.of("key", "temporary/key", "policy", "signed"));
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(storageService.generateUploadUrl(7L, "proof.pdf", "application/pdf")).thenReturn(authorization);

        var response = orderService.generateAnnexUploadUrl(new AnnexUploadRequest("proof.pdf", "application/pdf"), user.getEmail());

        assertEquals("https://s3.test", response.uploadUrl());
        assertEquals("temporary/key", response.fileKey());
        assertEquals("signed", response.fields().get("policy"));
        verify(storageService).generateUploadUrl(7L, "proof.pdf", "application/pdf");
    }

    @Test
    @DisplayName("@spec:AC-004 cria pedido sem anexos quando o usuário autenticado é o dono")
    void create_savesOrderWithoutAnnexes() {
        givenUserAndOrderSave();
        var response = create(request(List.of()));

        assertEquals(23L, response.id());
        assertEquals(7L, response.userId());
        assertTrue(response.annexes().isEmpty());
        verify(storageService, never()).moveToOrder(anyString(), anyLong(), anyString());
        verify(workflowEngineService).instantiateWorkflowForOrder(any(Order.class));
    }

    @Test
    @DisplayName("@spec:AC-208 responsáveis da primeira etapa recebem aviso de aprovação pendente")
    void create_notifiesFirstStageResponsibleUnitMembers() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        Order order = new Order();
        order.setId(23L);
        order.setUser(user);
        OrgUnit unit = new OrgUnit();
        unit.setId(9L);
        ApprovalStage first = new ApprovalStage();
        first.setStepOrder(1);
        first.setStatus(ApprovalStage.ApprovalStageStatus.PENDING);
        first.setOrder(order);
        first.setResponsibleUnit(unit);
        User responsible = new User();
        responsible.setId(10L);
        when(userRepository.findAllByOrgUnits_Id(9L)).thenReturn(List.of(responsible));
        when(orderRepository.save(any(Order.class))).thenReturn(order);
        doAnswer(invocation -> {
            order.getApprovalStages().add(first);
            return null;
        }).when(workflowEngineService).instantiateWorkflowForOrder(order);

        orderService.create(request(List.of()), user.getEmail());

        verify(notificationService).createNotification(responsible, order, "Approval pending",
                "You have a pending approval for order #23.", "/orders/23");
    }

    @Test
    @DisplayName("@spec:AC-177 rejeita mais de 10 anexos sem persistir ou mover arquivos")
    void create_rejectsMoreThanTenAnnexesBeforePersistence() {
        List<AnnexRequest> annexes = java.util.stream.IntStream.range(0, 11)
                .mapToObj(index -> annex("file" + index + ".pdf", "temporary/key" + index))
                .toList();

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> create(request(annexes)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(userRepository, orderRepository, storageService, workflowEngineService);
    }

    @Test
    @DisplayName("@spec:AC-177 aceita exatamente 10 anexos")
    void create_acceptsTenAnnexes() {
        givenUserAndOrderSave();
        when(storageService.isTemporaryKeyIssued(anyString())).thenReturn(true);
        when(storageService.moveToOrder(anyString(), eq(23L), anyString()))
                .thenAnswer(invocation -> "orders/23/" + invocation.getArgument(2));
        List<AnnexRequest> annexes = java.util.stream.IntStream.range(0, 10)
                .mapToObj(index -> annex("file" + index + ".pdf", "temporary/key" + index))
                .toList();

        var response = create(request(annexes));

        assertEquals(10, response.annexes().size());
        verify(storageService, times(10)).moveToOrder(anyString(), eq(23L), anyString());
    }

    @Test
    @DisplayName("@spec:AC-178 rejeita arquivo maior que 5 MiB antes de persistir ou mover")
    void create_rejectsOversizedTemporaryFileBeforePersistence() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(storageService.isTemporaryKeyIssued("temporary/proof")).thenReturn(true);
        when(storageService.getTemporaryObjectSize("temporary/proof"))
                .thenReturn(IStorageService.MAX_ANNEX_SIZE_BYTES + 1);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> create(request(List.of(annex("proof.pdf", "temporary/proof")))));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(orderRepository, never()).save(any(Order.class));
        verify(storageService, never()).moveToOrder(anyString(), anyLong(), anyString());
    }

    @Test
    @DisplayName("@spec:AC-007 move e persiste um anexo na chave final")
    void create_movesAndPersistsSingleAnnexAtFinalKey() {
        givenUserAndOrderSave();
        when(storageService.isTemporaryKeyIssued("temporary/proof")).thenReturn(true);
        when(storageService.moveToOrder("temporary/proof", 23L, "proof.pdf"))
                .thenReturn("orders/23/opaque/proof.pdf");

        var response = create(request(List.of(annex("proof.pdf", "temporary/proof"))));

        assertEquals(1, response.annexes().size());
        assertEquals("orders/23/opaque/proof.pdf", response.annexes().get(0).storageKey());
        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository, atLeastOnce()).save(orderCaptor.capture());
        Order persistedOrder = orderCaptor.getAllValues().get(orderCaptor.getValue().getAnnexes().isEmpty() ? 0 : orderCaptor.getAllValues().size() - 1);
        assertEquals("orders/23/opaque/proof.pdf", persistedOrder.getAnnexes().get(0).getUrl());
        assertSame(persistedOrder, persistedOrder.getAnnexes().get(0).getOrder());
    }

    @Test
    @DisplayName("@spec:AC-007 move e persiste todos os anexos")
    void create_movesAndPersistsEveryAnnex() {
        givenUserAndOrderSave();
        when(storageService.isTemporaryKeyIssued(anyString())).thenReturn(true);
        when(storageService.moveToOrder("temporary/a", 23L, "a.pdf")).thenReturn("orders/23/a/a.pdf");
        when(storageService.moveToOrder("temporary/b", 23L, "b.pdf")).thenReturn("orders/23/b/b.pdf");

        var response = create(request(List.of(
                annex("a.pdf", "temporary/a"), annex("b.pdf", "temporary/b"))));

        assertEquals(List.of("orders/23/a/a.pdf", "orders/23/b/b.pdf"),
                response.annexes().stream().map(item -> item.storageKey()).toList());
        verify(storageService).moveToOrder("temporary/a", 23L, "a.pdf");
        verify(storageService).moveToOrder("temporary/b", 23L, "b.pdf");
    }

    @Test
    @DisplayName("@spec:AC-007 valida usuário e chaves antes de mover arquivos")
    void create_checksUserAndKeysBeforeMovingFiles() {
        givenUserAndOrderSave();
        when(storageService.isTemporaryKeyIssued("temporary/a")).thenReturn(true);
        when(storageService.isTemporaryKeyIssued("temporary/b")).thenReturn(true);
        when(storageService.moveToOrder(anyString(), eq(23L), anyString()))
                .thenReturn("orders/23/a/file.pdf", "orders/23/b/file.pdf");

        create(request(List.of(annex("a.pdf", "temporary/a"), annex("b.pdf", "temporary/b"))));

        InOrder sequence = inOrder(userRepository, storageService);
        sequence.verify(userRepository).findByEmail(user.getEmail());
        sequence.verify(storageService).isTemporaryKeyIssued("temporary/a");
        sequence.verify(storageService).isTemporaryKeyIssued("temporary/b");
        sequence.verify(storageService).moveToOrder("temporary/a", 23L, "a.pdf");
    }

    @Test
    @DisplayName("@spec:AC-006 retorna 404 quando a conta local não existe")
    void create_missingUserDoesNotCallStorageOrRepositories() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> create(request(List.of(annex("proof.pdf", "temporary/proof")))));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verifyNoInteractions(orderRepository, storageService, workflowEngineService);
    }

    @Test
    @DisplayName("@spec:AC-013 rejeita criação para outro userId com 403")
    void create_rejectsAnotherUserId() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        OrderRequest requestForAnotherUser = new OrderRequest(8L, Order.OrderType.INCLUSAO_DISCIPLINA,
                Map.of("reason", "test"), List.of());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> create(requestForAnotherUser));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verifyNoInteractions(orderRepository, storageService, workflowEngineService);
    }

    @Test
    @DisplayName("@spec:AC-008 rejeita chave temporária inválida sem mover arquivo")
    void create_invalidKeyDoesNotMoveOrPersist() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(storageService.isTemporaryKeyIssued("temporary/tampered")).thenReturn(false);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> create(request(List.of(annex("proof.pdf", "temporary/tampered")))));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(orderRepository, never()).save(any(Order.class));
        verify(storageService, never()).moveToOrder(anyString(), anyLong(), anyString());
    }

    @Test
    @DisplayName("@spec:AC-179 rejeita chave válida pertencente a outro usuário")
    void create_rejectsTemporaryKeyOwnedByAnotherUser() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(storageService.isTemporaryKeyIssued("temporary/8/id.signature")).thenReturn(true);
        when(storageService.isTemporaryKeyIssuedForUser("temporary/8/id.signature", 7L)).thenReturn(false);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> create(request(List.of(annex("proof.pdf", "temporary/8/id.signature")))));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(orderRepository, never()).save(any(Order.class));
        verify(storageService, never()).moveToOrder(anyString(), anyLong(), anyString());
    }

    @Test
    @DisplayName("@spec:AC-009 limpa anexos finais se a primeira cópia falhar")
    void create_firstCopyFailureRollsBackAndLeavesNoFinalObject() {
        givenUserAndOrderSave();
        when(storageService.isTemporaryKeyIssued("temporary/proof")).thenReturn(true);
        RuntimeException failure = new RuntimeException("S3 copy failed");
        when(storageService.moveToOrder("temporary/proof", 23L, "proof.pdf")).thenThrow(failure);

        RuntimeException thrown = assertThrows(RuntimeException.class,
                () -> create(request(List.of(annex("proof.pdf", "temporary/proof")))));

        assertSame(failure, thrown);
        verify(storageService, never()).deleteObject(anyString());
    }

    @Test
    @DisplayName("@spec:AC-009 limpa objetos finais se uma cópia posterior falhar")
    void create_laterCopyFailureDeletesEarlierFinalObject() {
        givenUserAndOrderSave();
        when(storageService.isTemporaryKeyIssued(anyString())).thenReturn(true);
        when(storageService.moveToOrder("temporary/a", 23L, "a.pdf")).thenReturn("orders/23/a/a.pdf");
        when(storageService.moveToOrder("temporary/b", 23L, "b.pdf")).thenThrow(new RuntimeException("copy failed"));

        assertThrows(RuntimeException.class, () -> create(request(List.of(
                annex("a.pdf", "temporary/a"), annex("b.pdf", "temporary/b")))));

        verify(storageService).deleteObject("orders/23/a/a.pdf");
    }

    @Test
    @DisplayName("@spec:AC-009 não persiste pedido se a limpeza temporária falhar")
    void create_temporaryCleanupFailureDoesNotPersistOrder() {
        givenUserAndOrderSave();
        when(storageService.isTemporaryKeyIssued("temporary/proof")).thenReturn(true);
        RuntimeException failure = new RuntimeException("temporary cleanup failed");
        when(storageService.moveToOrder("temporary/proof", 23L, "proof.pdf")).thenThrow(failure);

        assertSame(failure, assertThrows(RuntimeException.class,
                () -> create(request(List.of(annex("proof.pdf", "temporary/proof"))))));
        verify(workflowEngineService, never()).instantiateWorkflowForOrder(any(Order.class));
    }

    @Test
    @DisplayName("@spec:AC-009 retorna 503 e limpa anexos se não houver template")
    void create_missingWorkflowDeletesFinalObjectsAndRollsBack() {
        givenUserAndOrderSave();
        when(storageService.isTemporaryKeyIssued("temporary/proof")).thenReturn(true);
        when(storageService.moveToOrder("temporary/proof", 23L, "proof.pdf"))
                .thenReturn("orders/23/opaque/proof.pdf");
        ResponseStatusException missingWorkflow = new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE, "No workflow template found");
        doThrow(missingWorkflow).when(workflowEngineService).instantiateWorkflowForOrder(any(Order.class));

        assertSame(missingWorkflow, assertThrows(RuntimeException.class,
                () -> create(request(List.of(annex("proof.pdf", "temporary/proof"))))));
        verify(storageService).deleteObject("orders/23/opaque/proof.pdf");
    }

    @Test
    @DisplayName("@spec:AC-009 não move arquivos se a gravação do pedido falhar")
    void create_orderSaveFailureDoesNotMoveFiles() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(storageService.isTemporaryKeyIssued("temporary/proof")).thenReturn(true);
        when(orderRepository.save(any(Order.class))).thenThrow(new RuntimeException("database unavailable"));

        assertThrows(RuntimeException.class, () -> create(request(List.of(annex("proof.pdf", "temporary/proof")))));

        verify(storageService, never()).moveToOrder(anyString(), anyLong(), anyString());
    }

    @Test
    @DisplayName("@spec:AC-009 limpa arquivo final se salvar anexos falhar")
    void create_annexCascadeSaveFailureDeletesFinalObjects() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(storageService.isTemporaryKeyIssued("temporary/proof")).thenReturn(true);
        when(storageService.moveToOrder("temporary/proof", 23L, "proof.pdf"))
                .thenReturn("orders/23/opaque/proof.pdf");
        AtomicInteger saves = new AtomicInteger();
        doAnswer(invocation -> {
            if (saves.incrementAndGet() == 2) throw new RuntimeException("annex persistence failed");
            Order order = invocation.getArgument(0);
            order.setId(23L);
            return order;
        }).when(orderRepository).save(any(Order.class));

        assertThrows(RuntimeException.class,
                () -> create(request(List.of(annex("proof.pdf", "temporary/proof")))));

        verify(storageService).deleteObject("orders/23/opaque/proof.pdf");
        verify(workflowEngineService, never()).instantiateWorkflowForOrder(any(Order.class));
    }

    @Test
    @DisplayName("@spec:AC-009 limpa arquivo final se salvar etapas falhar")
    void create_stageSaveFailureDeletesFinalObjectsAndRollsBack() {
        givenUserAndOrderSave();
        when(storageService.isTemporaryKeyIssued("temporary/proof")).thenReturn(true);
        when(storageService.moveToOrder("temporary/proof", 23L, "proof.pdf"))
                .thenReturn("orders/23/opaque/proof.pdf");
        doThrow(new RuntimeException("stage persistence failed"))
                .when(workflowEngineService).instantiateWorkflowForOrder(any(Order.class));

        assertThrows(RuntimeException.class,
                () -> create(request(List.of(annex("proof.pdf", "temporary/proof")))));

        verify(storageService).deleteObject("orders/23/opaque/proof.pdf");
    }

    @Test
    @DisplayName("@spec:AC-132 cria a solicitação com status ABERTA")
    void create_newOrder_startsWithStatusAberta() {
        givenUserAndOrderSave();

        var response = create(request(List.of()));

        assertEquals(Order.OrderStatus.ABERTA, response.status());
        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository, atLeastOnce()).save(orderCaptor.capture());
        assertEquals(Order.OrderStatus.ABERTA, orderCaptor.getValue().getStatus());
    }

    @Test
    @DisplayName("@spec:AC-137 aluno cancela a própria solicitação aberta")
    void cancel_ownOpenOrder_transitionsToCancelada() {
        Order order = existingOrder(user, Order.OrderStatus.ABERTA);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findById(23L)).thenReturn(Optional.of(order));
        when(orderStatusService.transition(order, Order.OrderStatus.CANCELADA, user)).thenAnswer(invocation -> {
            order.setStatus(Order.OrderStatus.CANCELADA);
            return order;
        });

        var response = orderService.cancel(23L, user.getEmail());

        assertEquals(Order.OrderStatus.CANCELADA, response.status());
        verify(orderStatusService).transition(order, Order.OrderStatus.CANCELADA, user);
    }

    @Test
    @DisplayName("@spec:AC-138 recusa cancelamento fora do status ABERTA com HTTP 422")
    void cancel_orderNotOpen_throwsUnprocessable() {
        Order order = existingOrder(user, Order.OrderStatus.EM_ANALISE);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findById(23L)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.cancel(23L, user.getEmail()));

        assertEquals(422, error.getStatusCode().value());
        assertEquals(Order.OrderStatus.EM_ANALISE, order.getStatus());
        verify(orderStatusService, never()).transition(any(), any(), any());
    }

    @Test
    @DisplayName("@spec:AC-139 impede cancelar a solicitação de outro usuário")
    void cancel_orderOfAnotherUser_throwsForbidden() {
        User owner = new User();
        owner.setId(8L);
        Order order = existingOrder(owner, Order.OrderStatus.ABERTA);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findById(23L)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.cancel(23L, user.getEmail()));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        assertEquals(Order.OrderStatus.ABERTA, order.getStatus());
        verify(orderStatusService, never()).transition(any(), any(), any());
    }

    @Test
    @DisplayName("@spec:AC-140 informa 404 ao cancelar solicitação inexistente")
    void cancel_unknownOrder_throwsNotFound() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.cancel(99L, user.getEmail()));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(orderStatusService, never()).transition(any(), any(), any());
    }

    @Test
    @DisplayName("@spec:AC-206 secretaria conclui pedido depois de todas as etapas aprovadas")
    void complete_allStagesApprovedBySecretary_marksOrderComplete() {
        OrgUnit secretaryUnit = new OrgUnit();
        secretaryUnit.setId(44L);
        secretaryUnit.setType(OrgUnit.OrgUnitType.SECRETARIA);
        user.setOrgUnits(java.util.Set.of(secretaryUnit));

        User owner = new User();
        Course course = new Course();
        course.setSecretaria(secretaryUnit);
        owner.setCourse(course);
        Order order = existingOrder(owner, Order.OrderStatus.EM_ANALISE);
        ApprovalStage approved = new ApprovalStage();
        approved.setStatus(ApprovalStage.ApprovalStageStatus.APPROVED);
        order.setApprovalStages(List.of(approved));

        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findById(23L)).thenReturn(Optional.of(order));
        when(orderStatusService.transition(order, Order.OrderStatus.CONCLUIDA, user)).thenAnswer(invocation -> {
            order.setStatus(Order.OrderStatus.CONCLUIDA);
            return order;
        });

        var response = orderService.complete(23L, user.getEmail());

        assertEquals(Order.OrderStatus.CONCLUIDA, response.status());
        verify(orderStatusService).transition(order, Order.OrderStatus.CONCLUIDA, user);
    }

    @Test
    @DisplayName("@spec:AC-206 secretaria não conclui solicitação com etapa pendente")
    void complete_pendingStage_returnsUnprocessable() {
        OrgUnit secretaryUnit = new OrgUnit();
        secretaryUnit.setId(44L);
        user.setOrgUnits(java.util.Set.of(secretaryUnit));
        User owner = new User();
        Course course = new Course();
        course.setSecretaria(secretaryUnit);
        owner.setCourse(course);
        Order order = existingOrder(owner, Order.OrderStatus.EM_ANALISE);
        ApprovalStage pending = new ApprovalStage();
        pending.setStatus(ApprovalStage.ApprovalStageStatus.PENDING);
        order.setApprovalStages(List.of(pending));
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findById(23L)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.complete(23L, user.getEmail()));

        assertEquals(422, error.getStatusCode().value());
        verify(orderStatusService, never()).transition(any(), any(), any());
    }

    @Test
    @DisplayName("@spec:AC-206 usuário que não pertence à secretaria não conclui a solicitação")
    void complete_nonSecretaryMember_returnsForbidden() {
        OrgUnit secretaryUnit = new OrgUnit();
        secretaryUnit.setId(44L);
        User owner = new User();
        Course course = new Course();
        course.setSecretaria(secretaryUnit);
        owner.setCourse(course);
        Order order = existingOrder(owner, Order.OrderStatus.EM_ANALISE);
        ApprovalStage approved = new ApprovalStage();
        approved.setStatus(ApprovalStage.ApprovalStageStatus.APPROVED);
        order.setApprovalStages(List.of(approved));
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findById(23L)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.complete(23L, user.getEmail()));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(orderStatusService, never()).transition(any(), any(), any());
    }

    @Test
    @DisplayName("@spec:AC-206 solicitação sem etapas não pode ser concluída")
    void complete_orderWithoutStages_returnsUnprocessable() {
        Order order = existingOrder(user, Order.OrderStatus.EM_ANALISE);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findById(23L)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.complete(23L, user.getEmail()));

        assertEquals(422, error.getStatusCode().value());
        verify(orderStatusService, never()).transition(any(), any(), any());
    }

    @Test
    @DisplayName("@spec:AC-206 solicitação sem unidade de secretaria retorna conflito")
    void complete_courseWithoutSecretary_returnsConflict() {
        User owner = new User();
        owner.setCourse(new Course());
        Order order = existingOrder(owner, Order.OrderStatus.EM_ANALISE);
        ApprovalStage approved = new ApprovalStage();
        approved.setStatus(ApprovalStage.ApprovalStageStatus.APPROVED);
        order.setApprovalStages(List.of(approved));
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findById(23L)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.complete(23L, user.getEmail()));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(orderStatusService, never()).transition(any(), any(), any());
    }

    @Test
    @DisplayName("@spec:AC-200 decisão da etapa retorna o pedido com o estado atualizado")
    void decideStage_approved_returnsUpdatedOrderResponse() {
        Order order = existingOrder(user, Order.OrderStatus.EM_ANALISE);
        ApprovalStage stage = new ApprovalStage();
        stage.setId(31L);
        stage.setStepOrder(1);
        stage.setType(ApprovalStage.ApprovalStageType.COORDINATOR);
        stage.setStatus(ApprovalStage.ApprovalStageStatus.APPROVED);
        stage.setResponsibleUnit(new OrgUnit(8L, OrgUnit.OrgUnitType.COORDENACAO, "Coordenação", List.of()));
        stage.setOrder(order);
        order.setApprovalStages(List.of(stage));
        when(approvalDecisionService.decide(eq(23L), eq(31L), eq(user.getEmail()), any()))
                .thenReturn(stage);

        var response = orderService.decideStage(23L, 31L,
                new ApprovalDecisionRequest(ApprovalDecisionRequest.Decision.APPROVED, null), user.getEmail());

        assertEquals(Order.OrderStatus.EM_ANALISE, response.status());
        assertEquals(31L, response.approvalStages().get(0).id());
        assertEquals(8L, response.approvalStages().get(0).responsibleUnitId());
    }

    @Test
    @DisplayName("@spec:AC-206 pedido sem curso associado não pode ser concluído")
    void complete_orderWithoutCourse_returnsConflict() {
        User owner = new User();
        Order order = existingOrder(owner, Order.OrderStatus.EM_ANALISE);
        ApprovalStage approved = new ApprovalStage();
        approved.setStatus(ApprovalStage.ApprovalStageStatus.APPROVED);
        order.setApprovalStages(List.of(approved));
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findById(23L)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.complete(23L, user.getEmail()));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(orderStatusService, never()).transition(any(), any(), any());
    }

    @Test
    @DisplayName("@spec:AC-206 solicitação fora de análise não pode ser concluída")
    void complete_orderNotUnderAnalysis_returnsUnprocessable() {
        Order order = existingOrder(user, Order.OrderStatus.ABERTA);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findById(23L)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.complete(23L, user.getEmail()));

        assertEquals(422, error.getStatusCode().value());
        verify(orderStatusService, never()).transition(any(), any(), any());
    }

    @Test
    @DisplayName("@spec:AC-206 conclusão retorna 404 quando o usuário não existe")
    void complete_unknownUser_returnsNotFound() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.complete(23L, user.getEmail()));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verifyNoInteractions(orderRepository, orderStatusService);
    }

    @Test
    @DisplayName("@spec:AC-206 conclusão retorna 404 quando a solicitação não existe")
    void complete_unknownOrder_returnsNotFound() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.complete(99L, user.getEmail()));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verifyNoInteractions(orderStatusService);
    }

    private Order existingOrder(User owner, Order.OrderStatus status) {
        Order order = new Order();
        order.setId(23L);
        order.setUser(owner);
        order.setOrderType(Order.OrderType.INCLUSAO_DISCIPLINA);
        order.setStatus(status);
        return order;
    }

    private void givenUserAndOrderSave() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            if (order.getId() == null) order.setId(23L);
            return order;
        });
    }

    private com.gap.api.Model.DTO.OrderResponse create(OrderRequest request) {
        return orderService.create(request, user.getEmail());
    }

    private OrderRequest request(List<AnnexRequest> annexes) {
        return new OrderRequest(7L, Order.OrderType.INCLUSAO_DISCIPLINA, Map.of("reason", "test"), annexes);
    }

    private AnnexRequest annex(String name, String key) {
        return new AnnexRequest(name, "application/pdf", key);
    }

    @Test
    @DisplayName("@spec:AC-216 lista somente solicitações do usuário autenticado")
    void findAll_mineLimitsToAuthenticatedOwner() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findAllByUser_Id(7L)).thenReturn(List.of(existingOrder(user, Order.OrderStatus.ABERTA)));

        var result = orderService.findAll("mine", null, user.getEmail(), false);

        assertEquals(1, result.size());
        assertEquals(7L, result.getFirst().userId());
        verify(orderRepository).findAllByUser_Id(7L);
        verify(orderRepository, never()).findAll();
    }

    @Test
    @DisplayName("@spec:AC-217 filtra solicitações próprias por status")
    void findAll_mineFiltersByOrderStatus() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findAllByUser_IdAndStatus(7L, Order.OrderStatus.EM_ANALISE))
                .thenReturn(List.of(existingOrder(user, Order.OrderStatus.EM_ANALISE)));

        var result = orderService.findAll("mine", "em_analise", user.getEmail(), false);

        assertEquals(List.of(Order.OrderStatus.EM_ANALISE), result.stream().map(r -> r.status()).toList());
        verify(orderRepository).findAllByUser_IdAndStatus(7L, Order.OrderStatus.EM_ANALISE);
    }

    @Test
    @DisplayName("@spec:AC-218 lista pedidos com etapas da unidade independentemente do status da etapa")
    void findAll_unitIncludesDecidedStagesWithoutFilteringStageStatus() {
        OrgUnit unit = new OrgUnit(); unit.setId(9L); user.setOrgUnits(Set.of(unit));
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findDistinctByApprovalStages_ResponsibleUnit_IdIn(List.of(9L)))
                .thenReturn(List.of(existingOrder(user, Order.OrderStatus.ABERTA)));

        var result = orderService.findAll("unit", null, user.getEmail(), false);

        assertEquals(1, result.size());
        verify(orderRepository).findDistinctByApprovalStages_ResponsibleUnit_IdIn(List.of(9L));
    }

    @Test
    @DisplayName("@spec:AC-219 combina escopo da unidade com o status da solicitação")
    void findAll_unitFiltersByOrderStatus() {
        OrgUnit unit = new OrgUnit(); unit.setId(9L); user.setOrgUnits(Set.of(unit));
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findDistinctByApprovalStages_ResponsibleUnit_IdInAndStatus(
                List.of(9L), Order.OrderStatus.EM_ANALISE))
                .thenReturn(List.of(existingOrder(user, Order.OrderStatus.EM_ANALISE)));

        var result = orderService.findAll("unit", "EM_ANALISE", user.getEmail(), false);

        assertEquals(1, result.size());
        verify(orderRepository).findDistinctByApprovalStages_ResponsibleUnit_IdInAndStatus(
                List.of(9L), Order.OrderStatus.EM_ANALISE);
    }

    @Test
    @DisplayName("@spec:AC-220 unidade responsável pode consultar qualquer etapa da solicitação")
    void findById_memberOfResponsibleUnitCanQuery() {
        OrgUnit unit = new OrgUnit(); unit.setId(9L); user.setOrgUnits(Set.of(unit));
        User owner = new User(); owner.setId(8L);
        Order order = existingOrder(owner, Order.OrderStatus.ABERTA);
        ApprovalStage stage = new ApprovalStage(); stage.setStatus(ApprovalStage.ApprovalStageStatus.APPROVED);
        stage.setResponsibleUnit(unit); order.setApprovalStages(List.of(stage));
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findById(23L)).thenReturn(Optional.of(order));

        assertEquals(8L, orderService.findById(23L, user.getEmail(), false).userId());
    }

    @Test
    @DisplayName("@spec:AC-221 não revela solicitação de outro usuário")
    void findById_unrelatedUserGetsNotFound() {
        User owner = new User(); owner.setId(8L);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findById(23L)).thenReturn(Optional.of(existingOrder(owner, Order.OrderStatus.ABERTA)));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.findById(23L, user.getEmail(), false));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    @DisplayName("@spec:AC-222 administrador consulta solicitação de qualquer proprietário")
    void findById_administratorCanQueryAnyOwner() {
        User owner = new User(); owner.setId(8L);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(orderRepository.findById(23L)).thenReturn(Optional.of(existingOrder(owner, Order.OrderStatus.ABERTA)));

        assertEquals(8L, orderService.findById(23L, user.getEmail(), true).userId());
    }

    @Test
    @DisplayName("@spec:AC-223 rejeita escopo e status inválidos")
    void findAll_invalidScopeOrStatusGetsBadRequest() {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> orderService.findAll("all", null, user.getEmail(), false)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> orderService.findAll("mine", "not-a-status", user.getEmail(), false)).getStatusCode());
        verifyNoInteractions(orderRepository);
    }
}

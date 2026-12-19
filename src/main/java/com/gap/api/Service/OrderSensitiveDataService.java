package com.gap.api.Service;

import com.gap.api.Model.DTO.OrderSensitiveDataResponse;
import com.gap.api.Model.Entity.ApprovalStage;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Model.Entity.OrderSensitiveData;
import com.gap.api.Model.Entity.OrgUnit;
import com.gap.api.Model.Entity.User;
import com.gap.api.Repository.OrderRepository;
import com.gap.api.Repository.OrderSensitiveDataRepository;
import com.gap.api.Repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Grava os dados sensíveis da solicitação em tabela própria, separados de {@code extraData}, e libera a
 * leitura só para administradores que recebem a solicitação (membros de uma unidade responsável por
 * alguma etapa dela). Cada leitura é registrada em log (RF56).
 */
@Service
@RequiredArgsConstructor
public class OrderSensitiveDataService {

    private static final Logger log = LoggerFactory.getLogger(OrderSensitiveDataService.class);
    private static final String NOT_FOUND_MESSAGE = "Dados sensíveis não encontrados para a solicitação.";

    private final OrderSensitiveDataRepository repository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;

    public void store(Order order, Map<String, Object> sensitiveData) {
        if (sensitiveData == null || sensitiveData.isEmpty()) {
            return;
        }
        OrderSensitiveData record = new OrderSensitiveData();
        record.setOrder(order);
        record.setData(new HashMap<>(sensitiveData));
        repository.save(record);
    }

    /**
     * Sem permissão, a resposta é 404, como na consulta de solicitações: não revela se a solicitação
     * ou os dados existem.
     */
    @Transactional(readOnly = true)
    public OrderSensitiveDataResponse read(Long orderId, String authenticatedEmail, boolean administrator) {
        User reader = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, NOT_FOUND_MESSAGE));
        if (!administrator || !receivesOrder(reader, order)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, NOT_FOUND_MESSAGE);
        }
        OrderSensitiveData sensitiveData = repository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, NOT_FOUND_MESSAGE));
        log.info("Sensitive data of order {} read by user {}", orderId, reader.getId());
        return new OrderSensitiveDataResponse(orderId, sensitiveData.getData(), sensitiveData.getCreatedAt());
    }

    private boolean receivesOrder(User reader, Order order) {
        Set<Long> readerUnits = reader.getOrgUnits().stream()
                .map(OrgUnit::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return order.getApprovalStages().stream()
                .map(ApprovalStage::getResponsibleUnit)
                .filter(Objects::nonNull)
                .anyMatch(unit -> readerUnits.contains(unit.getId()));
    }
}

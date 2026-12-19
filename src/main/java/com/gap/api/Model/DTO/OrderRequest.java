package com.gap.api.Model.DTO;

import com.gap.api.Model.Entity.Order;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

/**
 * @param sensitiveData dados sensíveis (ex.: justificativa médica), gravados à parte e nunca
 *                      devolvidos nas respostas de solicitação
 */
public record OrderRequest(@NotNull Long userId, @NotNull Order.OrderType orderType,
                           Map<String, Object> extraData, @Valid @Size(max = 10, message = "A request can contain at most 10 annexes") List<AnnexRequest> annexes,
                           Map<String, Object> sensitiveData) {
    public OrderRequest(Long userId, Order.OrderType orderType, Map<String, Object> extraData,
                        List<AnnexRequest> annexes) {
        this(userId, orderType, extraData, annexes, null);
    }
}

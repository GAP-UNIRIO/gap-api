package com.gap.api.Model.DTO;

import com.gap.api.Model.Entity.Order;

import java.time.ZonedDateTime;

/**
 * Situação de um tipo de solicitação em um curso. {@code updatedAt} é nulo enquanto o tipo nunca
 * foi configurado para o curso (aberto por padrão).
 */
public record OrderTypeAvailabilityResponse(Long courseId, Order.OrderType orderType, boolean open,
                                            ZonedDateTime updatedAt) { }

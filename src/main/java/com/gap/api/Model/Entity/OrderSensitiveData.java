package com.gap.api.Model.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.ZonedDateTime;
import java.util.Map;

/**
 * Dados sensíveis de uma solicitação (ex.: justificativa médica), guardados fora de
 * {@code Order.extraData} para não aparecerem nas respostas da API de solicitações.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "order_sensitive_data")
public class OrderSensitiveData {

    @Id
    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "data", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> data;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private ZonedDateTime createdAt;
}

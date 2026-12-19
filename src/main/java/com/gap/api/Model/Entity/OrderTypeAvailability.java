package com.gap.api.Model.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.ZonedDateTime;

/**
 * Indica se um tipo de solicitação está aberto para novos pedidos em um curso (secretaria).
 * Combinação curso + tipo sem registro é considerada aberta.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "order_type_availability",
        uniqueConstraints = @UniqueConstraint(name = "uk_order_type_availability_course_type",
                columnNames = {"course_id", "order_type"}))
public class OrderTypeAvailability {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_type", nullable = false)
    private Order.OrderType orderType;

    @Column(name = "is_open", nullable = false)
    private boolean open;

    @Column(name = "updated_at", nullable = false)
    private ZonedDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by_id")
    private User updatedBy;
}

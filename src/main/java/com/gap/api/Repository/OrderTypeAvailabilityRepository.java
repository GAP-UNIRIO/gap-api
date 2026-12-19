package com.gap.api.Repository;

import com.gap.api.Model.Entity.Order;
import com.gap.api.Model.Entity.OrderTypeAvailability;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderTypeAvailabilityRepository extends JpaRepository<OrderTypeAvailability, Long> {
    Optional<OrderTypeAvailability> findByCourse_IdAndOrderType(Long courseId, Order.OrderType orderType);

    List<OrderTypeAvailability> findAllByCourse_Id(Long courseId);
}

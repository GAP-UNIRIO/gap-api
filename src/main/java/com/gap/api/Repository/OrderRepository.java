package com.gap.api.Repository;

import com.gap.api.Model.Entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findAllByUser_Id(Long userId);
    List<Order> findAllByUser_IdAndStatus(Long userId, Order.OrderStatus status);
    List<Order> findDistinctByApprovalStages_ResponsibleUnit_IdIn(Collection<Long> unitIds);
    List<Order> findDistinctByApprovalStages_ResponsibleUnit_IdInAndStatus(
            Collection<Long> unitIds, Order.OrderStatus status);
    List<Order> findAllByStatus(Order.OrderStatus status);
}

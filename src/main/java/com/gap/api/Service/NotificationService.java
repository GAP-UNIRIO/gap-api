package com.gap.api.Service;

import com.gap.api.Model.Entity.Notification;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Model.Entity.OrgUnit;
import com.gap.api.Model.Entity.User;
import com.gap.api.Repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final String ORDER_ACTION_URL = "/orders/";

    private final NotificationRepository notificationRepository;

    public void notifyPendingApprovalForUnit(Order order, OrgUnit unit) {
        notificationRepository.findUsersByOrgUnitId(unit.getId())
                .forEach(recipient -> notifyPendingApproval(order, recipient));
    }

    public void notifyPendingApproval(Order order, User recipient) {
        save(order, recipient, "Approval pending", "You have a pending approval for order #" + order.getId() + ".");
    }

    public void notifyApproved(Order order) {
        save(order, order.getUser(), "Approval granted", "An approval stage for your order #" + order.getId() + " was approved.");
    }

    public void notifyRejected(Order order) {
        save(order, order.getUser(), "Order rejected", "Your order #" + order.getId() + " was rejected.");
    }

    private void save(Order order, User recipient, String title, String message) {
        Notification notification = new Notification();
        notification.setOrder(order);
        notification.setUser(recipient);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setActionUrl(ORDER_ACTION_URL + order.getId());
        notificationRepository.save(notification);
    }
}

package com.gap.api.Service;

import com.gap.api.Model.Entity.Notification;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Model.Entity.User;
import com.gap.api.Repository.NotificationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock private NotificationRepository notificationRepository;
    @InjectMocks private NotificationService service;

    @Test
    @DisplayName("@spec:AC-208 persiste os dados genéricos da notificação recebidos")
    void createNotification_savesProvidedNotificationFields() {
        Order order = order();
        User recipient = user(1L);

        service.createNotification(recipient, order, "Approval pending",
                "You have a pending approval for order #12.", "/orders/12");

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertSame(recipient, captor.getValue().getUser());
        assertSame(order, captor.getValue().getOrder());
        assertEquals("Approval pending", captor.getValue().getTitle());
        assertEquals("You have a pending approval for order #12.", captor.getValue().getMessage());
        assertEquals("/orders/12", captor.getValue().getActionUrl());
    }

    private Order order() {
        Order order = new Order();
        order.setId(12L);
        order.setUser(user(70L));
        return order;
    }

    private User user(Long id) {
        User user = new User();
        user.setId(id);
        return user;
    }
}

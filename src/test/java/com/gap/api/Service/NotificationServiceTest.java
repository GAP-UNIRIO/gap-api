package com.gap.api.Service;

import com.gap.api.Model.Entity.Notification;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Model.Entity.User;
import com.gap.api.Repository.NotificationRepository;
import com.gap.api.Repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock private NotificationRepository notificationRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private NotificationService service;

    @Test
    @DisplayName("@spec:AC-212 lista somente as notificações do usuário em ordem de criação")
    void getNotifications_returnsOnlyUsersNotificationsNewestFirst() {
        User recipient = user(70L);
        Order order = order();
        Notification newest = notification(2L, recipient, order, true);
        Notification oldest = notification(1L, recipient, order, false);
        when(userRepository.findByEmail("reader@example.test")).thenReturn(java.util.Optional.of(recipient));
        when(notificationRepository.findAllByUser_IdOrderByCreatedAtDesc(70L))
                .thenReturn(List.of(newest, oldest));

        var results = service.getNotifications("reader@example.test");

        assertEquals(List.of(2L, 1L), results.stream().map(response -> response.id()).toList());
        assertEquals(List.of(true, false), results.stream().map(response -> response.isRead()).toList());
        assertEquals(12L, results.get(0).orderId());
        verify(notificationRepository).findAllByUser_IdOrderByCreatedAtDesc(70L);
    }

    @Test
    @DisplayName("@spec:AC-213 retorna lista vazia quando usuário não tem notificações")
    void getNotifications_withoutNotifications_returnsEmptyList() {
        User recipient = user(70L);
        when(userRepository.findByEmail("reader@example.test")).thenReturn(java.util.Optional.of(recipient));
        when(notificationRepository.findAllByUser_IdOrderByCreatedAtDesc(70L)).thenReturn(List.of());

        assertTrue(service.getNotifications("reader@example.test").isEmpty());
    }

    @Test
    @DisplayName("@spec:AC-214 marca como lida e repetir a operação mantém o estado")
    void markAsRead_ownNotification_marksReadIdempotently() {
        User recipient = user(70L);
        Notification notification = notification(3L, recipient, order(), false);
        when(userRepository.findByEmail("reader@example.test")).thenReturn(java.util.Optional.of(recipient));
        when(notificationRepository.findByIdAndUser_Id(3L, 70L)).thenReturn(java.util.Optional.of(notification));
        when(notificationRepository.save(notification)).thenReturn(notification);

        var first = service.markAsRead(3L, "reader@example.test");
        var second = service.markAsRead(3L, "reader@example.test");

        assertTrue(first.isRead());
        assertTrue(second.isRead());
        verify(notificationRepository, times(1)).save(notification);
    }

    @Test
    @DisplayName("@spec:AC-215 não encontra notificação que pertence a outro usuário")
    void markAsRead_notificationBelongsToAnotherUser_returnsNotFound() {
        User recipient = user(70L);
        when(userRepository.findByEmail("reader@example.test")).thenReturn(java.util.Optional.of(recipient));
        when(notificationRepository.findByIdAndUser_Id(3L, 70L)).thenReturn(java.util.Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.markAsRead(3L, "reader@example.test"));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(notificationRepository, never()).save(any());
    }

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

    private Notification notification(Long id, User recipient, Order order, boolean read) {
        Notification notification = new Notification();
        notification.setId(id);
        notification.setUser(recipient);
        notification.setOrder(order);
        notification.setTitle("Notice");
        notification.setMessage("Notice message");
        notification.setActionUrl("/orders/12");
        notification.setRead(read);
        return notification;
    }
}

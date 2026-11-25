package com.gap.api.Service;

import com.gap.api.Model.Entity.Notification;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Model.Entity.OrgUnit;
import com.gap.api.Model.Entity.User;
import com.gap.api.Repository.NotificationRepository;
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
    @InjectMocks private NotificationService service;

    @Test
    @DisplayName("@spec:AC-208 cria aviso de aprovação pendente para cada membro da unidade")
    void notifyPendingApprovalForUnit_savesNotificationForEachUnitMember() {
        Order order = order();
        OrgUnit unit = new OrgUnit();
        unit.setId(8L);
        User first = user(1L);
        User second = user(2L);
        when(notificationRepository.findUsersByOrgUnitId(8L)).thenReturn(List.of(first, second));

        service.notifyPendingApprovalForUnit(order, unit);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(2)).save(captor.capture());
        assertEquals(List.of(first, second), captor.getAllValues().stream().map(Notification::getUser).toList());
        assertTrue(captor.getAllValues().stream().allMatch(notification -> notification.getOrder() == order
                && notification.getTitle().contains("pending")
                && notification.getMessage().contains("pending")
                && notification.getActionUrl().equals("/orders/12")));
    }

    @Test
    @DisplayName("@spec:AC-209 aprovação salva aviso para o solicitante")
    void notifyApproved_savesNotificationForOrderOwner() {
        Order order = order();

        service.notifyApproved(order);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertSame(order.getUser(), captor.getValue().getUser());
        assertSame(order, captor.getValue().getOrder());
        assertTrue(captor.getValue().getMessage().contains("approved"));
    }

    @Test
    @DisplayName("@spec:AC-211 recusa salva aviso para o solicitante")
    void notifyRejected_savesNotificationForOrderOwner() {
        Order order = order();

        service.notifyRejected(order);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertSame(order.getUser(), captor.getValue().getUser());
        assertSame(order, captor.getValue().getOrder());
        assertTrue(captor.getValue().getMessage().contains("rejected"));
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

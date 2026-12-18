package com.gap.api.Service;

import com.gap.api.Model.Entity.Notification;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Model.Entity.User;
import com.gap.api.Model.DTO.NotificationResponse;
import com.gap.api.Repository.NotificationRepository;
import com.gap.api.Repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public void createNotification(User recipient, Order order, String title, String message, String actionUrl) {
        Notification notification = new Notification();
        notification.setOrder(order);
        notification.setUser(recipient);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setActionUrl(actionUrl);
        notificationRepository.save(notification);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getNotifications(String authenticatedEmail) {
        User recipient = findUserByEmail(authenticatedEmail);
        return notificationRepository.findAllByUser_IdOrderByCreatedAtDesc(recipient.getId()).stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @Transactional
    public NotificationResponse markAsRead(Long notificationId, String authenticatedEmail) {
        User recipient = findUserByEmail(authenticatedEmail);
        Notification notification = notificationRepository.findByIdAndUser_Id(notificationId, recipient.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found."));
        if (!notification.isRead()) {
            notification.setRead(true);
            notification = notificationRepository.save(notification);
        }
        return NotificationResponse.from(notification);
    }

    private User findUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
    }
}

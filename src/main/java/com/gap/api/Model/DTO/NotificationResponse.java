package com.gap.api.Model.DTO;

import com.gap.api.Model.Entity.Notification;

import java.time.ZonedDateTime;

public record NotificationResponse(
        Long id,
        String title,
        String message,
        boolean isRead,
        String actionUrl,
        ZonedDateTime createdAt,
        Long orderId
) {
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getTitle(),
                notification.getMessage(),
                notification.isRead(),
                notification.getActionUrl(),
                notification.getCreatedAt(),
                notification.getOrder().getId());
    }
}

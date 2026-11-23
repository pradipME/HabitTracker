package com.habitflow.habitflow.dto;

import com.habitflow.habitflow.entity.Notification;
import com.habitflow.habitflow.entity.NotificationType;

import java.time.LocalDateTime;
import java.util.UUID;

/** Safe API view of a database-backed in-app notification. */
public record NotificationResponse(
        UUID id,
        NotificationType type,
        String title,
        String message,
        boolean read,
        LocalDateTime createdAt,
        LocalDateTime readAt
) {
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.isRead(),
                notification.getCreatedAt(),
                notification.getReadAt()
        );
    }
}

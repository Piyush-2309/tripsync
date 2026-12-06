package com.tripsync.notification.dto;

import com.tripsync.notification.enums.NotificationType;

import java.time.LocalDateTime;

public record NotificationResponse(
        Long id,
        Long tripId,
        NotificationType notificationType,
        String title,
        String message,
        boolean read,
        LocalDateTime createdAt
) {
}

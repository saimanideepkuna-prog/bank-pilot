package com.bankpilot.notification.dto;

import com.bankpilot.notification.entity.NotificationType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(name = "Notification")
public record NotificationResponse(UUID notificationId, UUID profileId, NotificationType type, String title,
        String message, UUID applicationId, boolean read, Instant createdAt) {
}

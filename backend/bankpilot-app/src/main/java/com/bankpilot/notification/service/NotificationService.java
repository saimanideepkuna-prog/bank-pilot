package com.bankpilot.notification.service;

import com.bankpilot.notification.dto.NotificationResponse;
import com.bankpilot.notification.entity.NotificationType;
import java.util.List;
import java.util.UUID;

public interface NotificationService {

    /** Lists the notifications of a profile, newest first; null filters mean no filter. */
    List<NotificationResponse> list(UUID profileId, boolean unreadOnly, NotificationType type);

    /** Marks a notification as read; repeating the call is harmless. */
    NotificationResponse markRead(UUID notificationId);

    /** Creates a notification (internal use by listeners and other services; not exposed over HTTP). */
    NotificationResponse create(UUID profileId, NotificationType type, String title, String message,
            UUID applicationId, String referenceKey);
}

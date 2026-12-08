package com.bankpilot.notification.service;

import com.bankpilot.notification.dto.NotificationResponse;
import com.bankpilot.notification.entity.Notification;
import com.bankpilot.notification.entity.NotificationType;
import com.bankpilot.notification.exception.NotificationNotFoundException;
import com.bankpilot.notification.repository.NotificationRepository;
import com.bankpilot.profile.service.ProfileService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class NotificationServiceImpl implements NotificationService {

    private static final Comparator<Notification> NEWEST_FIRST = Comparator
            .comparing(Notification::getCreatedAt).thenComparingLong(Notification::getSeq).reversed();

    private final NotificationRepository repository;
    private final ProfileService profileService;
    private final NotificationSequence sequence;

    public NotificationServiceImpl(NotificationRepository repository, ProfileService profileService,
            NotificationSequence sequence) {
        this.repository = repository;
        this.profileService = profileService;
        this.sequence = sequence;
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationResponse> list(UUID profileId, boolean unreadOnly, NotificationType type) {
        // Throws ProfileNotFoundException (404) for an unknown profile.
        profileService.getProfile(profileId);
        return repository.findByProfileId(profileId).stream()
                .filter(notification -> !unreadOnly || !notification.isRead())
                .filter(notification -> type == null || notification.getType() == type)
                .sorted(NEWEST_FIRST)
                .map(NotificationServiceImpl::toResponse)
                .toList();
    }

    @Override
    public NotificationResponse markRead(UUID notificationId) {
        Notification notification = repository.findById(notificationId)
                .orElseThrow(NotificationNotFoundException::new);
        if (!notification.isRead()) {
            notification.setRead(true);
            repository.save(notification);
        }
        return toResponse(notification);
    }

    @Override
    public NotificationResponse create(UUID profileId, NotificationType type, String title, String message,
            UUID applicationId, String referenceKey) {
        Notification notification = new Notification();
        notification.setProfileId(profileId);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setApplicationId(applicationId);
        notification.setReferenceKey(referenceKey);
        notification.setRead(false);
        notification.setCreatedAt(Instant.now().truncatedTo(ChronoUnit.MICROS));
        notification.setSeq(sequence.next());
        return toResponse(repository.save(notification));
    }

    private static NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(notification.getNotificationId(), notification.getProfileId(),
                notification.getType(), notification.getTitle(), notification.getMessage(),
                notification.getApplicationId(), notification.isRead(), notification.getCreatedAt());
    }
}

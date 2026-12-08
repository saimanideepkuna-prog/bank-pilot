package com.bankpilot.notification.repository;

import com.bankpilot.notification.entity.Notification;
import com.bankpilot.notification.entity.NotificationType;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findByProfileId(UUID profileId);

    boolean existsByApplicationIdAndTypeAndReferenceKeyAndReadFalse(UUID applicationId, NotificationType type,
            String referenceKey);

    @Query("select coalesce(max(n.seq), 0) from Notification n")
    long findMaxSeq();
}

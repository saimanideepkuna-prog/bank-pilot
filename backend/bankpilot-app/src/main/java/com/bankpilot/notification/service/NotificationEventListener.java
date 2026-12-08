package com.bankpilot.notification.service;

import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.event.ApplicationStatusChangedEvent;
import com.bankpilot.loan.event.DocumentUploadedEvent;
import com.bankpilot.loan.repository.LoanApplicationRepository;
import com.bankpilot.loan.repository.LoanDocumentRepository;
import com.bankpilot.notification.entity.NotificationType;
import com.bankpilot.notification.repository.NotificationRepository;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Turns loan events into notifications. Listeners run synchronously inside the publisher's transaction, so a
 * rolled-back status change also rolls back its notification.
 */
@Component
public class NotificationEventListener {

    static final String STATUS_TITLE = "Application status updated";
    static final String DOCUMENT_TITLE = "Document required";

    private final NotificationService notificationService;
    private final NotificationRepository notificationRepository;
    private final LoanApplicationRepository applicationRepository;
    private final LoanDocumentRepository documentRepository;

    public NotificationEventListener(NotificationService notificationService,
            NotificationRepository notificationRepository, LoanApplicationRepository applicationRepository,
            LoanDocumentRepository documentRepository) {
        this.notificationService = notificationService;
        this.notificationRepository = notificationRepository;
        this.applicationRepository = applicationRepository;
        this.documentRepository = documentRepository;
    }

    @EventListener
    public void onStatusChanged(ApplicationStatusChangedEvent event) {
        notificationService.create(event.profileId(), NotificationType.STATUS_UPDATE, STATUS_TITLE,
                "Your application status is now " + event.newStatus().name() + ".", event.applicationId(), null);
    }

    @EventListener
    public void onDocumentUploaded(DocumentUploadedEvent event) {
        applicationRepository.findById(event.applicationId()).ifPresent(application -> {
            Set<DocumentType> uploaded = new HashSet<>(
                    documentRepository.findDistinctDocumentTypesByApplicationId(event.applicationId()));
            for (DocumentType required : application.getRequiredDocuments()) {
                if (uploaded.contains(required)) {
                    continue;
                }
                String key = "DOC:" + required.name();
                if (notificationRepository.existsByApplicationIdAndTypeAndReferenceKeyAndReadFalse(
                        event.applicationId(), NotificationType.DOCUMENT_REQUEST, key)) {
                    continue;
                }
                notificationService.create(application.getProfileId(), NotificationType.DOCUMENT_REQUEST,
                        DOCUMENT_TITLE, "Please upload your " + humanize(required)
                                + " to continue your loan application.",
                        event.applicationId(), key);
            }
        });
    }

    private static String humanize(DocumentType type) {
        return type.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}

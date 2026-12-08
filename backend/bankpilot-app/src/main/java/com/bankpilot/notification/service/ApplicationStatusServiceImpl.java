package com.bankpilot.notification.service;

import com.bankpilot.loan.entity.ApplicationStatus;
import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanApplication;
import com.bankpilot.loan.entity.LoanDocument;
import com.bankpilot.loan.entity.ValidationStatus;
import com.bankpilot.loan.exception.ApplicationNotFoundException;
import com.bankpilot.loan.repository.LoanApplicationRepository;
import com.bankpilot.loan.repository.LoanDocumentRepository;
import com.bankpilot.loan.service.DocumentValidationResult;
import com.bankpilot.loan.service.DocumentValidator;
import com.bankpilot.notification.dto.ApplicationStatusResponse;
import com.bankpilot.notification.dto.DocumentValidationResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ApplicationStatusServiceImpl implements ApplicationStatusService {

    static final String UPLOAD_PENDING_STEP = "Upload the pending document so the officer can proceed.";

    private final LoanApplicationRepository applicationRepository;
    private final LoanDocumentRepository documentRepository;
    private final DocumentValidator documentValidator;

    public ApplicationStatusServiceImpl(LoanApplicationRepository applicationRepository,
            LoanDocumentRepository documentRepository, DocumentValidator documentValidator) {
        this.applicationRepository = applicationRepository;
        this.documentRepository = documentRepository;
        this.documentValidator = documentValidator;
    }

    @Override
    public ApplicationStatusResponse getStatus(UUID applicationId) {
        LoanApplication application = applicationRepository.findById(applicationId)
                .orElseThrow(ApplicationNotFoundException::new);
        List<LoanDocument> documents = documentRepository.findByApplicationIdOrderByUploadedAtAsc(applicationId);

        List<DocumentValidationResponse> validations = new ArrayList<>();
        Set<DocumentType> uploaded = EnumSet.noneOf(DocumentType.class);
        List<String> pendingItems = new ArrayList<>();
        Instant updatedAt = application.getUpdatedAt() != null ? application.getUpdatedAt()
                : application.getCreatedAt();
        List<String> reuploads = new ArrayList<>();
        for (LoanDocument document : documents) {
            // Validation is computed on read; the stored value stays PENDING.
            DocumentValidationResult result = documentValidator.validate(document.getDocumentType(),
                    document.getFileName(), document.getSizeBytes());
            validations.add(new DocumentValidationResponse(document.getDocumentId(), document.getDocumentType(),
                    result.status(), result.issues()));
            uploaded.add(document.getDocumentType());
            if (result.status() == ValidationStatus.INVALID) {
                reuploads.add("Re-upload " + document.getDocumentType().name());
            }
            if (document.getUploadedAt() != null && document.getUploadedAt().isAfter(updatedAt)) {
                updatedAt = document.getUploadedAt();
            }
        }
        for (DocumentType required : application.getRequiredDocuments()) {
            if (!uploaded.contains(required)) {
                pendingItems.add("Upload " + required.name());
            }
        }
        pendingItems.addAll(reuploads);

        return new ApplicationStatusResponse(application.getApplicationId(), application.getStatus(),
                application.getPriority(), validations, pendingItems,
                nextStep(application.getStatus(), pendingItems), updatedAt);
    }

    static String nextStep(ApplicationStatus status, List<String> pendingItems) {
        return switch (status) {
            case DRAFT -> pendingItems.isEmpty() ? "Submit your application for review." : UPLOAD_PENDING_STEP;
            case SUBMITTED -> "Your application is submitted and waiting for an officer to pick it up.";
            case UNDER_REVIEW -> pendingItems.isEmpty() ? "An officer is reviewing your application."
                    : UPLOAD_PENDING_STEP;
            case APPROVED -> "Your loan is approved and will be disbursed shortly.";
            case REJECTED -> "Your application was not approved. Contact your branch for details.";
            case DISBURSED -> "Your loan has been disbursed. No further action is needed.";
        };
    }
}

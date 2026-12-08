package com.bankpilot.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.bankpilot.loan.entity.ApplicationStatus;
import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanApplication;
import com.bankpilot.loan.entity.LoanDocument;
import com.bankpilot.loan.exception.ApplicationNotFoundException;
import com.bankpilot.loan.repository.LoanApplicationRepository;
import com.bankpilot.loan.repository.LoanDocumentRepository;
import com.bankpilot.loan.service.MockDocumentValidator;
import com.bankpilot.notification.dto.ApplicationStatusResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ApplicationStatusServiceImplTest {

    private static final UUID APPLICATION_ID = UUID.randomUUID();
    private static final Instant CREATED = Instant.parse("2026-12-07T10:00:00Z");

    @Mock
    private LoanApplicationRepository applicationRepository;
    @Mock
    private LoanDocumentRepository documentRepository;

    private ApplicationStatusServiceImpl service() {
        return new ApplicationStatusServiceImpl(applicationRepository, documentRepository,
                new MockDocumentValidator());
    }

    private void application(ApplicationStatus status, Instant updatedAt) {
        LoanApplication application = new LoanApplication();
        application.setApplicationId(APPLICATION_ID);
        application.setStatus(status);
        application.setCreatedAt(CREATED);
        application.setUpdatedAt(updatedAt);
        application.setRequiredDocuments(new ArrayList<>(List.of(DocumentType.ID_PROOF, DocumentType.SALARY_SLIP)));
        when(applicationRepository.findById(APPLICATION_ID)).thenReturn(Optional.of(application));
    }

    private static LoanDocument document(DocumentType type, String name, long size, Instant uploadedAt) {
        LoanDocument document = new LoanDocument();
        document.setDocumentId(UUID.randomUUID());
        document.setDocumentType(type);
        document.setFileName(name);
        document.setSizeBytes(size);
        document.setUploadedAt(uploadedAt);
        return document;
    }

    @Test
    void draftWithNothingUploadedListsEveryRequiredDocumentAndFallsBackToCreatedAt() {
        application(ApplicationStatus.DRAFT, null);
        when(documentRepository.findByApplicationIdOrderByUploadedAtAsc(APPLICATION_ID)).thenReturn(List.of());

        ApplicationStatusResponse status = service().getStatus(APPLICATION_ID);

        assertThat(status.pendingItems()).containsExactly("Upload ID_PROOF", "Upload SALARY_SLIP");
        assertThat(status.nextStep()).isEqualTo(ApplicationStatusServiceImpl.UPLOAD_PENDING_STEP);
        assertThat(status.updatedAt()).isEqualTo(CREATED);
    }

    @Test
    void emptyDocumentIsInvalidAndAsksForReuploadWhileLaterUploadMovesUpdatedAt() {
        application(ApplicationStatus.DRAFT, Instant.parse("2026-12-07T10:30:00Z"));
        Instant uploaded = Instant.parse("2026-12-07T11:00:00Z");
        when(documentRepository.findByApplicationIdOrderByUploadedAtAsc(APPLICATION_ID)).thenReturn(List.of(
                document(DocumentType.ID_PROOF, "id.pdf", 0, uploaded),
                document(DocumentType.SALARY_SLIP, "salary.pdf", 10, uploaded)));

        ApplicationStatusResponse status = service().getStatus(APPLICATION_ID);

        assertThat(status.documents()).hasSize(2);
        assertThat(status.documents().get(0).validationStatus().name()).isEqualTo("INVALID");
        assertThat(status.documents().get(1).validationStatus().name()).isEqualTo("VALID");
        assertThat(status.pendingItems()).containsExactly("Re-upload ID_PROOF");
        assertThat(status.updatedAt()).isEqualTo(uploaded);
    }

    @Test
    void nextStepFollowsTheStatus() {
        List<String> none = List.of();
        assertThat(ApplicationStatusServiceImpl.nextStep(ApplicationStatus.DRAFT, none))
                .isEqualTo("Submit your application for review.");
        for (ApplicationStatus status : ApplicationStatus.values()) {
            assertThat(ApplicationStatusServiceImpl.nextStep(status, none)).isNotBlank();
        }
        assertThat(ApplicationStatusServiceImpl.nextStep(ApplicationStatus.UNDER_REVIEW, List.of("Upload X")))
                .isEqualTo(ApplicationStatusServiceImpl.UPLOAD_PENDING_STEP);
    }

    @Test
    void unknownApplicationIsNotFound() {
        when(applicationRepository.findById(APPLICATION_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().getStatus(APPLICATION_ID))
                .isInstanceOf(ApplicationNotFoundException.class);
    }
}

package com.bankpilot.loan.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanDocument;
import com.bankpilot.loan.entity.ValidationStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

@DataJpaTest
class LoanDocumentRepositoryTest {

    private static final Instant T0 = Instant.parse("2026-12-07T10:00:00Z");

    @Autowired
    private LoanDocumentRepository repository;
    @Autowired
    private TestEntityManager entityManager;

    private static LoanDocument document(UUID applicationId, DocumentType type, Instant uploadedAt) {
        LoanDocument document = new LoanDocument();
        document.setApplicationId(applicationId);
        document.setDocumentType(type);
        document.setFileName("file.pdf");
        document.setContentType("application/pdf");
        document.setSizeBytes(12L);
        document.setUploadedAt(uploadedAt);
        return document;
    }

    @Test
    void savesAndReadsBackWithGeneratedUuidAndPendingDefault() {
        UUID applicationId = UUID.randomUUID();

        LoanDocument saved = repository.saveAndFlush(document(applicationId, DocumentType.SALARY_SLIP, T0));
        entityManager.clear();

        assertThat(saved.getDocumentId()).isNotNull();
        LoanDocument found = repository.findById(saved.getDocumentId()).orElseThrow();
        assertThat(found.getApplicationId()).isEqualTo(applicationId);
        assertThat(found.getDocumentType()).isEqualTo(DocumentType.SALARY_SLIP);
        assertThat(found.getFileName()).isEqualTo("file.pdf");
        assertThat(found.getContentType()).isEqualTo("application/pdf");
        assertThat(found.getSizeBytes()).isEqualTo(12L);
        assertThat(found.getValidationStatus()).isEqualTo(ValidationStatus.PENDING);
        assertThat(found.getIssues()).isEmpty();
        assertThat(found.getUploadedAt()).isEqualTo(T0);
    }

    @Test
    void duplicatesOfOneTypeAreAllowed() {
        UUID applicationId = UUID.randomUUID();
        repository.saveAndFlush(document(applicationId, DocumentType.ID_PROOF, T0));
        repository.saveAndFlush(document(applicationId, DocumentType.ID_PROOF, T0.plusSeconds(1)));

        assertThat(repository.findByApplicationIdOrderByUploadedAtAsc(applicationId)).hasSize(2);
    }

    @Test
    void issuesListRoundTripsInOrder() {
        LoanDocument document = document(UUID.randomUUID(), DocumentType.SALARY_SLIP, T0);
        document.setValidationStatus(ValidationStatus.NEEDS_REVIEW);
        document.setIssues(new ArrayList<>(List.of("Income mismatch", "Blurry scan")));
        LoanDocument saved = repository.saveAndFlush(document);
        entityManager.clear();

        LoanDocument found = repository.findById(saved.getDocumentId()).orElseThrow();
        assertThat(found.getValidationStatus()).isEqualTo(ValidationStatus.NEEDS_REVIEW);
        assertThat(found.getIssues()).containsExactly("Income mismatch", "Blurry scan");
    }

    @Test
    void listByApplicationIsScopedAndOrderedByUploadTime() {
        UUID mine = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        repository.saveAndFlush(document(mine, DocumentType.BANK_STATEMENT, T0.plusSeconds(5)));
        repository.saveAndFlush(document(mine, DocumentType.ID_PROOF, T0));
        repository.saveAndFlush(document(other, DocumentType.OTHER, T0));

        assertThat(repository.findByApplicationIdOrderByUploadedAtAsc(mine))
                .extracting(LoanDocument::getDocumentType)
                .containsExactly(DocumentType.ID_PROOF, DocumentType.BANK_STATEMENT);
        assertThat(repository.findByApplicationIdOrderByUploadedAtAsc(UUID.randomUUID())).isEmpty();
    }

    @Test
    void existsByApplicationIdAndDocumentTypeIsScoped() {
        UUID mine = UUID.randomUUID();
        repository.saveAndFlush(document(mine, DocumentType.ID_PROOF, T0));
        repository.saveAndFlush(document(UUID.randomUUID(), DocumentType.ADDRESS_PROOF, T0));

        assertThat(repository.existsByApplicationIdAndDocumentType(mine, DocumentType.ID_PROOF)).isTrue();
        assertThat(repository.existsByApplicationIdAndDocumentType(mine, DocumentType.ADDRESS_PROOF)).isFalse();
    }

    @Test
    void distinctTypesQueryCollapsesDuplicatesAndExcludesOtherApplications() {
        UUID mine = UUID.randomUUID();
        repository.saveAndFlush(document(mine, DocumentType.ID_PROOF, T0));
        repository.saveAndFlush(document(mine, DocumentType.ID_PROOF, T0.plusSeconds(1)));
        repository.saveAndFlush(document(mine, DocumentType.OTHER, T0.plusSeconds(2)));
        repository.saveAndFlush(document(UUID.randomUUID(), DocumentType.SALARY_SLIP, T0));

        assertThat(repository.findDistinctDocumentTypesByApplicationId(mine))
                .containsExactlyInAnyOrder(DocumentType.ID_PROOF, DocumentType.OTHER);
        assertThat(repository.findDistinctDocumentTypesByApplicationId(UUID.randomUUID())).isEmpty();
    }
}

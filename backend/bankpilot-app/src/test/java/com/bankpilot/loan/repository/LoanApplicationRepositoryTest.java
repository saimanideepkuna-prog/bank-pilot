package com.bankpilot.loan.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bankpilot.loan.entity.ApplicationPriority;
import com.bankpilot.loan.entity.ApplicationStatus;
import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanApplication;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
class LoanApplicationRepositoryTest {

    private static final Instant T0 = Instant.parse("2026-12-07T10:00:00Z");

    @Autowired
    private LoanApplicationRepository repository;
    @Autowired
    private TestEntityManager entityManager;

    private static LoanApplication application(String accountNumber, DocumentType... documents) {
        LoanApplication application = new LoanApplication();
        application.setProfileId(UUID.randomUUID());
        application.setProductId("PL-001");
        application.setRequestedAmount(new BigDecimal("800000.00"));
        application.setTenureMonths(36);
        application.setPurpose("Home renovation");
        application.setLoanAccountNumber(accountNumber);
        application.setRequiredDocuments(new ArrayList<>(List.of(documents)));
        application.setCreatedAt(T0);
        return application;
    }

    @Test
    void savesWithGeneratedUuidAndDefaultsDraftAndNormal() {
        LoanApplication saved = repository.saveAndFlush(application(null, DocumentType.ID_PROOF));
        entityManager.clear();

        assertThat(saved.getApplicationId()).isNotNull();
        LoanApplication found = repository.findById(saved.getApplicationId()).orElseThrow();
        assertThat(found.getStatus()).isEqualTo(ApplicationStatus.DRAFT);
        assertThat(found.getPriority()).isEqualTo(ApplicationPriority.NORMAL);
        assertThat(found.getProductId()).isEqualTo("PL-001");
        assertThat(found.getRequestedAmount()).isEqualByComparingTo("800000");
        assertThat(found.getTenureMonths()).isEqualTo(36);
        assertThat(found.getPurpose()).isEqualTo("Home renovation");
        assertThat(found.getLoanAccountNumber()).isNull();
        assertThat(found.getCreatedAt()).isEqualTo(T0);
    }

    @Test
    void requiredDocumentSnapshotRoundTripsInOrder() {
        LoanApplication saved = repository.saveAndFlush(application(null, DocumentType.SALARY_SLIP,
                DocumentType.ID_PROOF, DocumentType.ADDRESS_PROOF));
        entityManager.clear();

        assertThat(repository.findById(saved.getApplicationId()).orElseThrow().getRequiredDocuments())
                .containsExactly(DocumentType.SALARY_SLIP, DocumentType.ID_PROOF, DocumentType.ADDRESS_PROOF);
    }

    @Test
    void statusAndPriorityAreUpdatedAndPersisted() {
        LoanApplication saved = repository.saveAndFlush(application(null));
        saved.setStatus(ApplicationStatus.SUBMITTED);
        saved.setPriority(ApplicationPriority.URGENT);
        repository.saveAndFlush(saved);
        entityManager.clear();

        LoanApplication found = repository.findById(saved.getApplicationId()).orElseThrow();
        assertThat(found.getStatus()).isEqualTo(ApplicationStatus.SUBMITTED);
        assertThat(found.getPriority()).isEqualTo(ApplicationPriority.URGENT);
    }

    @Test
    void manyApplicationsMayHaveNullLoanAccountNumber() {
        repository.saveAndFlush(application(null));
        repository.saveAndFlush(application(null));

        assertThat(repository.count()).isEqualTo(2);
    }

    @Test
    void duplicateNonNullLoanAccountNumberViolatesUniqueConstraint() {
        repository.saveAndFlush(application("LN-2026-000001"));

        assertThatThrownBy(() -> repository.saveAndFlush(application("LN-2026-000001")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void existsByLoanAccountNumberReflectsStoredNumbers() {
        repository.saveAndFlush(application("LN-2026-000002"));

        assertThat(repository.existsByLoanAccountNumber("LN-2026-000002")).isTrue();
        assertThat(repository.existsByLoanAccountNumber("LN-2026-999999")).isFalse();
    }
}

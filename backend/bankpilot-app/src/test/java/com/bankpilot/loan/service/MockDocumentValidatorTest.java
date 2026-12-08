package com.bankpilot.loan.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.ValidationStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class MockDocumentValidatorTest {

    private final MockDocumentValidator validator = new MockDocumentValidator();

    @Test
    void aSalarySlipWhoseNameSaysMismatchNeedsReviewWithAnIssue() {
        DocumentValidationResult result = validator.validate(DocumentType.SALARY_SLIP, "Salary-MISMATCH.pdf", 10);

        assertThat(result.status()).isEqualTo(ValidationStatus.NEEDS_REVIEW);
        assertThat(result.issues()).hasSize(1);
        assertThat(result.issues().get(0)).contains("does not match");
    }

    @Test
    void aNormalSalarySlipIsValid() {
        DocumentValidationResult result = validator.validate(DocumentType.SALARY_SLIP, "salary-nov-2026.pdf", 10);

        assertThat(result.status()).isEqualTo(ValidationStatus.VALID);
        assertThat(result.issues()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = DocumentType.class, names = "SALARY_SLIP", mode = EnumSource.Mode.EXCLUDE)
    void otherTypesAreValidEvenWhenTheNameSaysMismatch(DocumentType type) {
        assertThat(validator.validate(type, "mismatch.pdf", 10).status()).isEqualTo(ValidationStatus.VALID);
    }

    @Test
    void anEmptyFileIsInvalid() {
        DocumentValidationResult result = validator.validate(DocumentType.ID_PROOF, "id.pdf", 0);

        assertThat(result.status()).isEqualTo(ValidationStatus.INVALID);
        assertThat(result.issues()).hasSize(1);
    }

    @Test
    void sameInputGivesTheSameResult() {
        assertThat(validator.validate(DocumentType.SALARY_SLIP, "mismatch.pdf", 1))
                .isEqualTo(validator.validate(DocumentType.SALARY_SLIP, "mismatch.pdf", 1));
    }
}

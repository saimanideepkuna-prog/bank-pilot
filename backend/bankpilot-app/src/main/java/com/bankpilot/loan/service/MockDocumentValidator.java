package com.bankpilot.loan.service;

import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.ValidationStatus;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Deterministic demo validator: a salary slip whose file name contains "mismatch" needs review, all else is valid. */
@Component
public class MockDocumentValidator implements DocumentValidator {

    @Override
    public DocumentValidationResult validate(DocumentType type, String fileName, long sizeBytes) {
        if (type == DocumentType.SALARY_SLIP && fileName.toLowerCase(Locale.ROOT).contains("mismatch")) {
            return new DocumentValidationResult(ValidationStatus.NEEDS_REVIEW,
                    List.of("Income on the salary slip does not match the declared income."));
        }
        return new DocumentValidationResult(ValidationStatus.VALID, List.of());
    }
}

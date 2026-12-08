package com.bankpilot.loan.service;

import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.ValidationStatus;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Deterministic demo validator: an empty file is invalid, a salary slip whose file name contains "mismatch" needs
 * review, everything else is valid.
 */
@Component
public class MockDocumentValidator implements DocumentValidator {

    @Override
    public DocumentValidationResult validate(DocumentType type, String fileName, long sizeBytes) {
        if (sizeBytes == 0) {
            return new DocumentValidationResult(ValidationStatus.INVALID, List.of("The uploaded file is empty."));
        }
        if (type == DocumentType.SALARY_SLIP && fileName.toLowerCase(Locale.ROOT).contains("mismatch")) {
            return new DocumentValidationResult(ValidationStatus.NEEDS_REVIEW,
                    List.of("Income on payslip (85000) does not match bank statement credits (62000)."));
        }
        return new DocumentValidationResult(ValidationStatus.VALID, List.of());
    }
}

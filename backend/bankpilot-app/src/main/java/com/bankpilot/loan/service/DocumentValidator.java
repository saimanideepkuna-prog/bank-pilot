package com.bankpilot.loan.service;

import com.bankpilot.loan.entity.DocumentType;

/** Extension point for document validation; the status API (KAN-7) is expected to apply its result later. */
public interface DocumentValidator {

    DocumentValidationResult validate(DocumentType type, String fileName, long sizeBytes);
}

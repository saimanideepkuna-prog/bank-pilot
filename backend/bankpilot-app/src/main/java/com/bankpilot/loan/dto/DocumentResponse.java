package com.bankpilot.loan.dto;

import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.ValidationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(name = "Document")
public record DocumentResponse(
        UUID documentId,
        UUID applicationId,
        DocumentType documentType,
        String fileName,
        ValidationStatus validationStatus,
        Instant uploadedAt) {
}

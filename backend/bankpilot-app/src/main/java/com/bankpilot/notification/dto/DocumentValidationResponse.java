package com.bankpilot.notification.dto;

import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.ValidationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

@Schema(name = "DocumentValidation")
public record DocumentValidationResponse(UUID documentId, DocumentType documentType,
        ValidationStatus validationStatus, List<String> issues) {
}

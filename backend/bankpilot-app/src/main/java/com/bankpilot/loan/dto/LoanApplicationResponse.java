package com.bankpilot.loan.dto;

import com.bankpilot.loan.entity.ApplicationStatus;
import com.bankpilot.loan.entity.DocumentType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Schema(name = "LoanApplication")
public record LoanApplicationResponse(
        UUID applicationId,
        UUID profileId,
        String productId,
        BigDecimal requestedAmount,
        int tenureMonths,
        String purpose,
        ApplicationStatus status,
        @Schema(nullable = true, description = "Set on DISBURSED. Appears as productNumber (productType LOAN) in "
                + "GET /profiles/{profileId}/linked-products.")
        String loanAccountNumber,
        List<DocumentType> requiredDocuments,
        Instant createdAt) {
}

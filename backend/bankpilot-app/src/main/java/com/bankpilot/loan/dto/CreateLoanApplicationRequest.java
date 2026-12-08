package com.bankpilot.loan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

@Schema(name = "CreateLoanApplicationRequest")
public record CreateLoanApplicationRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "profileId is mandatory") UUID profileId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "productId is mandatory")
        @Size(max = 255, message = "productId must be at most 255 characters") String productId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "requestedAmount is mandatory")
        @Positive(message = "requestedAmount must be positive")
        @Digits(integer = 13, fraction = 2, message = "requestedAmount must have at most 13 integer digits "
                + "and 2 decimals") BigDecimal requestedAmount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "tenureMonths is mandatory")
        @Positive(message = "tenureMonths must be positive") Integer tenureMonths,
        @Size(max = 255, message = "purpose must be at most 255 characters") String purpose) {
}

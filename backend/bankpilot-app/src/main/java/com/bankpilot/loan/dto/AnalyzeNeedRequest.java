package com.bankpilot.loan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

@Schema(name = "AnalyzeNeedRequest",
        description = "Free-text need plus optional income and amount. Documents are uploaded later, against an application.")
public record AnalyzeNeedRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "profileId is mandatory") UUID profileId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "description is mandatory")
        @Size(max = 2000, message = "description must be at most 2000 characters") String description,
        @Positive(message = "monthlyIncome must be positive")
        @Digits(integer = 13, fraction = 2, message = "monthlyIncome must have at most 13 integer digits "
                + "and 2 decimals") BigDecimal monthlyIncome,
        @Positive(message = "requestedAmount must be positive")
        @Digits(integer = 13, fraction = 2, message = "requestedAmount must have at most 13 integer digits "
                + "and 2 decimals") BigDecimal requestedAmount) {

    /** Excludes the free-text description and income so personal data never reaches logs. */
    @Override
    public String toString() {
        return "AnalyzeNeedRequest[profileId=" + profileId + "]";
    }
}

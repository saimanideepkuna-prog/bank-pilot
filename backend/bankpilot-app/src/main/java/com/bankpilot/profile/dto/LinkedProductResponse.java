package com.bankpilot.profile.dto;

import com.bankpilot.profile.entity.LinkedProductStatus;
import com.bankpilot.profile.entity.LinkedProductType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(name = "LinkedProduct")
public record LinkedProductResponse(
        UUID linkId,
        UUID profileId,
        LinkedProductType productType,
        String productNumber,
        @Schema(nullable = true, description = "Set only for loans created from a BankPilot loan application "
                + "(loanAccountNumber of that application equals productNumber).")
        UUID applicationId,
        LinkedProductStatus status,
        @Schema(format = "double", description = "Current balance, or outstanding amount for loans.")
        double balance,
        @Schema(example = "INR") String currency) {
}

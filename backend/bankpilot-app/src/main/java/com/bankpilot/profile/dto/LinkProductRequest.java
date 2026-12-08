package com.bankpilot.profile.dto;

import com.bankpilot.profile.entity.LinkedProductType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(name = "LinkProductRequest")
public record LinkProductRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "productType is mandatory") LinkedProductType productType,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Existing account, loan or card number.")
        @NotBlank(message = "productNumber is mandatory")
        @Size(max = 255, message = "productNumber must be at most 255 characters") String productNumber) {
}

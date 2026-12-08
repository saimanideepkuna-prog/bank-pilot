package com.bankpilot.booking.dto;

import com.bankpilot.booking.entity.FeedbackTargetType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

@Schema(name = "CreateFeedbackRequest")
public record CreateFeedbackRequest(
        @NotNull(message = "profileId is mandatory") UUID profileId,
        @NotNull(message = "targetType is mandatory") FeedbackTargetType targetType,
        @Schema(description = "Booking id for CONSULTATION, application id for AI_GUIDANCE.")
        @NotBlank(message = "targetId is mandatory")
        @Size(max = 255, message = "targetId must be at most 255 characters") String targetId,
        @NotNull(message = "rating is mandatory")
        @Min(value = 1, message = "rating must be between 1 and 5")
        @Max(value = 5, message = "rating must be between 1 and 5") Integer rating,
        @Size(max = 1000, message = "comment must be at most 1000 characters") String comment) {
}

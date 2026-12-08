package com.bankpilot.notification.dto;

import com.bankpilot.loan.entity.ApplicationPriority;
import com.bankpilot.loan.entity.ApplicationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Schema(name = "ApplicationStatusResponse")
public record ApplicationStatusResponse(UUID applicationId, ApplicationStatus status, ApplicationPriority priority,
        List<DocumentValidationResponse> documents,
        @Schema(description = "What the customer still needs to do.") List<String> pendingItems,
        String nextStep, Instant updatedAt) {
}

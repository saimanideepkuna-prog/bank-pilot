package com.bankpilot.notification.dto;

import com.bankpilot.loan.entity.ApplicationPriority;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Schema(name = "PriorityResult")
public record PriorityResultResponse(UUID applicationId, ApplicationPriority priority,
        @Schema(type = "string", format = "date") LocalDate deadline,
        @Schema(description = "Offered for urgent applications.") List<String> alternativeSuggestions) {
}

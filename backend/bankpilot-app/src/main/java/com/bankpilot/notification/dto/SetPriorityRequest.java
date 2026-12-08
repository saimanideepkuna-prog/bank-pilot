package com.bankpilot.notification.dto;

import com.bankpilot.loan.entity.ApplicationPriority;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

@Schema(name = "SetPriorityRequest")
public record SetPriorityRequest(
        @NotNull(message = "priority is mandatory") ApplicationPriority priority,
        @Size(max = 255, message = "reason must be at most 255 characters") String reason,
        @Schema(type = "string", format = "date", example = "2026-12-15") LocalDate deadline) {
}

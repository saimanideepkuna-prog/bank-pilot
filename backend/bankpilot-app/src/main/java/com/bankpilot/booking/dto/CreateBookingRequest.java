package com.bankpilot.booking.dto;

import com.bankpilot.booking.entity.BookingMode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

@Schema(name = "CreateBookingRequest")
public record CreateBookingRequest(
        @NotNull(message = "profileId is mandatory") UUID profileId,
        @NotBlank(message = "officerId is mandatory")
        @Size(max = 255, message = "officerId must be at most 255 characters") String officerId,
        @Schema(description = "Optional loan application this consultation is about.") UUID applicationId,
        @NotNull(message = "mode is mandatory") BookingMode mode,
        @NotNull(message = "slotStart is mandatory") Instant slotStart,
        @Size(max = 255, message = "topic must be at most 255 characters") String topic) {
}

package com.bankpilot.booking.dto;

import com.bankpilot.booking.entity.BookingMode;
import com.bankpilot.booking.entity.BookingStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(name = "Booking")
public record BookingResponse(UUID bookingId, UUID profileId, String officerId, UUID applicationId,
        BookingMode mode, Instant slotStart, BookingStatus status,
        @Schema(description = "Only for VIDEO bookings.") String meetingLink,
        @Schema(description = "Only for BRANCH_VISIT bookings.") String branchId, String topic) {
}

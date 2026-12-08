package com.bankpilot.booking.dto;

import com.bankpilot.booking.entity.OfficerRole;
import com.bankpilot.booking.entity.ProductCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

@Schema(name = "Officer")
public record OfficerResponse(String officerId, String name, OfficerRole role,
        List<ProductCategory> specializations, String branchId, String branchName,
        @Schema(format = "email") String email, String phone,
        @Schema(description = "Future slots that are not booked yet, ascending.")
        List<Instant> availableSlots) {
}

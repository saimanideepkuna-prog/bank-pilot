package com.bankpilot.booking.dto;

import com.bankpilot.booking.entity.LocationType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(name = "Branch")
public record BranchResponse(String branchId, String name, LocationType locationType, String address,
        String pinCode, double latitude, double longitude,
        @Schema(description = "Distance from the search origin in kilometres, rounded to 2 decimals.")
        double distanceKm,
        String workingHours, List<String> services) {
}

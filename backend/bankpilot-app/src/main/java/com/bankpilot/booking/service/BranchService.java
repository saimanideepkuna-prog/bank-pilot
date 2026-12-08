package com.bankpilot.booking.service;

import com.bankpilot.booking.dto.BranchResponse;
import com.bankpilot.booking.entity.LocationType;
import java.util.List;

public interface BranchService {

    /**
     * Finds locations around a pin code or coordinates, sorted by distance. Coordinates win over the pin code
     * when both are supplied. {@code locationType} may be null (no filter).
     */
    List<BranchResponse> search(String pinCode, Double latitude, Double longitude, double radiusKm,
            LocationType locationType);
}

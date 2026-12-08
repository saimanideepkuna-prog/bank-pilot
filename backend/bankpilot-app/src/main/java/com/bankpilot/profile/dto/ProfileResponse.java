package com.bankpilot.profile.dto;

import com.bankpilot.profile.entity.ProfileType;
import com.bankpilot.profile.entity.Tier;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(name = "Profile")
public record ProfileResponse(
        UUID profileId,
        ProfileType profileType,
        String name,
        @Schema(format = "email") String email,
        String phone,
        @Schema(description = "PREMIUM customers get advanced features (preferential rates, dedicated RM).")
        Tier tier,
        Instant createdAt) {

    /** Excludes email and phone so personal data never reaches logs. */
    @Override
    public String toString() {
        return "ProfileResponse[profileId=" + profileId + ", profileType=" + profileType + ", tier=" + tier + "]";
    }
}

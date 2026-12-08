package com.bankpilot.auth.dto;

import com.bankpilot.auth.entity.UserType;
import java.util.UUID;

public record AuthResponse(UUID userId, UserType userType, String username, String apiKey, UUID profileId) {

    @Override
    public String toString() {
        return "AuthResponse[userId=" + userId + ", userType=" + userType + ", username=" + username + "]";
    }
}

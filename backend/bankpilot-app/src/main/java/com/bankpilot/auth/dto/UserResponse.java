package com.bankpilot.auth.dto;

import com.bankpilot.auth.entity.UserType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(name = "User")
public record UserResponse(UUID userId, UserType userType, String username, String name, String email,
        String phone, String employeeId, UUID profileId) {
}

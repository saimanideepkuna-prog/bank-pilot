package com.bankpilot.auth.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "username is mandatory") String username,
        @NotBlank(message = "password is mandatory") String password) {

    @JsonIgnore
    @AssertTrue(message = "password must be at most 72 bytes")
    public boolean isPasswordWithinBcryptLimit() {
        return PasswordLimits.withinBcryptLimit(password);
    }

    @Override
    public String toString() {
        return "LoginRequest[username=" + username + "]";
    }
}

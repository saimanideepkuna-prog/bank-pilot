package com.bankpilot.auth.dto;

import com.bankpilot.auth.entity.UserType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SignUpRequest(
        @NotNull(message = "userType is mandatory") UserType userType,
        @NotBlank(message = "name is mandatory")
        @Size(max = 255, message = "name must be at most 255 characters") String name,
        @NotBlank(message = "email is mandatory")
        @Email(message = "email must be a valid email address")
        @Size(max = 255, message = "email must be at most 255 characters") String email,
        @NotBlank(message = "phone is mandatory")
        @Size(max = 255, message = "phone must be at most 255 characters") String phone,
        // Usernames are stored and matched verbatim: case-sensitive and not trimmed.
        @NotBlank(message = "username is mandatory")
        @Size(min = 4, max = 255, message = "username must be between 4 and 255 characters") String username,
        @NotBlank(message = "password is mandatory")
        @Size(min = 8, message = "password must be at least 8 characters") String password,
        @Size(max = 255, message = "employeeId must be at most 255 characters") String employeeId) {

    @JsonIgnore
    @AssertTrue(message = "employeeId is required for BANK_EMPLOYEE")
    public boolean isEmployeeIdProvidedForEmployee() {
        return userType != UserType.BANK_EMPLOYEE || (employeeId != null && !employeeId.isBlank());
    }

    @JsonIgnore
    @AssertTrue(message = "password must be at most 72 bytes")
    public boolean isPasswordWithinBcryptLimit() {
        return PasswordLimits.withinBcryptLimit(password);
    }

    @Override
    public String toString() {
        return "SignUpRequest[userType=" + userType + ", username=" + username + "]";
    }
}

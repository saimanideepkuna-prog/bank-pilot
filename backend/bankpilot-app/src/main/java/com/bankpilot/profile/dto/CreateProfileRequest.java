package com.bankpilot.profile.dto;

import com.bankpilot.profile.entity.ProfileType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(name = "CreateProfileRequest")
public record CreateProfileRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "profileType is mandatory") ProfileType profileType,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                description = "Person name, or business name for SMALL_BUSINESS.")
        @NotBlank(message = "name is mandatory")
        @Size(max = 255, message = "name must be at most 255 characters") String name,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, format = "email")
        @NotBlank(message = "email is mandatory")
        @Email(message = "email is invalid")
        @Size(max = 255, message = "email must be at most 255 characters") String email,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "phone is mandatory")
        @Size(max = 255, message = "phone must be at most 255 characters") String phone) {

    /** Excludes email and phone so personal data never reaches logs. */
    @Override
    public String toString() {
        return "CreateProfileRequest[profileType=" + profileType + "]";
    }
}

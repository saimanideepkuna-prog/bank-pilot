package com.bankpilot.assistant.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(name = "AssistantChatMessage")
public record AssistantChatMessage(
        @NotNull(message = "role is mandatory") AssistantRole role,
        @NotBlank(message = "content is mandatory")
        @Size(max = 2000, message = "content must be at most 2000 characters") String content) {
}

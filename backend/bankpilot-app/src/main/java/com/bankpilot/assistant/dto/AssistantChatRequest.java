package com.bankpilot.assistant.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(name = "AssistantChatRequest")
public record AssistantChatRequest(
        @NotBlank(message = "message is mandatory")
        @Size(max = 2000, message = "message must be at most 2000 characters") String message,
        @NotNull(message = "history is mandatory")
        @Size(max = 12, message = "history must contain at most 12 messages")
        List<@Valid AssistantChatMessage> history,
        @NotNull(message = "groqConsent is mandatory")
        @AssertTrue(message = "groqConsent must be accepted") Boolean groqConsent) {
}

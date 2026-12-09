package com.bankpilot.assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Request payload for chat completion.
 */
public record ChatRequest(
    @NotBlank(message = "Message cannot be blank")
    @Size(max = 2000, message = "Message cannot exceed 2000 characters")
    String message,

    List<ChatHistoryEntry> history
) {
    public ChatRequest {
        if (history == null) {
            history = List.of();
        }
    }
}

package com.bankpilot.assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * A single chat history entry containing role and content.
 */
public record ChatHistoryEntry(
    @NotBlank
    @Pattern(regexp = "user|assistant", message = "Role must be 'user' or 'assistant'")
    String role,

    @NotBlank
    String content
) {}

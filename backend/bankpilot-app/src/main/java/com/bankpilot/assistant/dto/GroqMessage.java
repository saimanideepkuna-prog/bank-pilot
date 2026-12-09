package com.bankpilot.assistant.dto;

/**
 * A single message in the GROQ chat format.
 */
public record GroqMessage(
    String role,
    String content
) {}

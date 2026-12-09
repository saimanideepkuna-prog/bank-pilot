package com.bankpilot.assistant.dto;

/**
 * A single choice from GROQ response.
 */
public record GroqChoice(
    GroqMessage message
) {}

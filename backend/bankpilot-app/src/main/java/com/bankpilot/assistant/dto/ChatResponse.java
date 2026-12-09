package com.bankpilot.assistant.dto;

/**
 * Response payload for chat completion.
 */
public record ChatResponse(
    String reply,
    String model
) {}

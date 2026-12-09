package com.bankpilot.assistant.dto;

import java.util.List;

/**
 * Response payload from GROQ Chat Completions API.
 */
public record GroqChatCompletionResponse(
    List<GroqChoice> choices,
    String model
) {}

package com.bankpilot.assistant.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Request payload for GROQ Chat Completions API.
 */
public record GroqChatCompletionRequest(
    String model,
    List<GroqMessage> messages,
    @JsonProperty("max_completion_tokens") Integer maxCompletionTokens,
    Double temperature
) {}

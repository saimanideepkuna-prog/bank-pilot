package com.bankpilot.assistant.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "AssistantChatResponse")
public record AssistantChatResponse(String reply, String model) {
}

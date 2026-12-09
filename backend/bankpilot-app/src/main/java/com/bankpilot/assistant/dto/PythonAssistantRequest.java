package com.bankpilot.assistant.dto;

import java.util.List;

public record PythonAssistantRequest(
        String message,
        List<AssistantChatMessage> history,
        boolean groqConsent,
        List<AssistantLoanProduct> products) {
}

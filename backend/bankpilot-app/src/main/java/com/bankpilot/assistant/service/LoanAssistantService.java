package com.bankpilot.assistant.service;

import com.bankpilot.assistant.dto.AssistantChatRequest;
import com.bankpilot.assistant.dto.AssistantChatResponse;

public interface LoanAssistantService {

    AssistantChatResponse chat(AssistantChatRequest request);
}

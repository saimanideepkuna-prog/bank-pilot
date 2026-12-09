package com.bankpilot.assistant.service;

import com.bankpilot.assistant.dto.AssistantChatResponse;
import com.bankpilot.assistant.dto.PythonAssistantRequest;

public interface PythonAssistantClient {

    AssistantChatResponse chat(PythonAssistantRequest request);
}

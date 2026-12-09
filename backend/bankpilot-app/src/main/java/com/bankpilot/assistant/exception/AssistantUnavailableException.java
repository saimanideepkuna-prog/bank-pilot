package com.bankpilot.assistant.exception;

public class AssistantUnavailableException extends RuntimeException {

    public AssistantUnavailableException() {
        super("AI assistant is temporarily unavailable");
    }
}

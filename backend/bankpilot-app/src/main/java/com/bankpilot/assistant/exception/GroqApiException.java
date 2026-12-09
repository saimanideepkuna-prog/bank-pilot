package com.bankpilot.assistant.exception;

/**
 * Exception thrown when GROQ API calls fail.
 */
public class GroqApiException extends RuntimeException {

    public GroqApiException(String message) {
        super(message);
    }

    public GroqApiException(String message, Throwable cause) {
        super(message, cause);
    }
}

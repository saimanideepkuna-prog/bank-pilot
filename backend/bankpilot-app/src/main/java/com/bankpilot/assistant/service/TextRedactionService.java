package com.bankpilot.assistant.service;

import org.springframework.stereotype.Service;
import java.util.regex.Pattern;

/**
 * Service for redacting sensitive information from text.
 */
@Service
public class TextRedactionService {

    private static final Pattern[] SENSITIVE_PATTERNS = {
        // Email addresses
        Pattern.compile("\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b", Pattern.CASE_INSENSITIVE),
        // PAN card format: 5 letters, 4 digits, 1 letter
        Pattern.compile("\\b[A-Z]{5}\\d{4}[A-Z]\\b", Pattern.CASE_INSENSITIVE),
        // Phone numbers with optional country code and formatting
        Pattern.compile("(?<![A-Za-z0-9])(?:\\+?\\d[\\d ()\\-]{6,}\\d)(?![A-Za-z0-9])"),
        // Password/token patterns
        Pattern.compile("(?i)\\b(?:password|passwd|otp|api[-_ ]?key|token|secret)\\s*[:=]\\s*\\S+")
    };

    /**
     * Redact sensitive information from the given text.
     *
     * @param text the text to redact
     * @return redacted text with sensitive information replaced with [REDACTED]
     */
    public String redact(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }

        String redacted = text;
        for (Pattern pattern : SENSITIVE_PATTERNS) {
            redacted = pattern.matcher(redacted).replaceAll("[REDACTED]");
        }

        return redacted;
    }
}

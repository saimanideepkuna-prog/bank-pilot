package com.bankpilot.assistant.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextRedactionServiceTest {

    private final TextRedactionService service = new TextRedactionService();

    @Test
    void redact_shouldRedactEmailAddresses() {
        String input = "Contact me at user@example.com for details";
        String result = service.redact(input);
        assertThat(result).isEqualTo("Contact me at [REDACTED] for details");
    }

    @Test
    void redact_shouldRedactPanCardNumbers() {
        String input = "My PAN is ABCDE1234F";
        String result = service.redact(input);
        assertThat(result).isEqualTo("My PAN is [REDACTED]");
    }

    @Test
    void redact_shouldRedactPhoneNumbers() {
        String input = "Call me at +91 98765 43210";
        String result = service.redact(input);
        assertThat(result).isEqualTo("Call me at [REDACTED]");
    }

    @Test
    void redact_shouldRedactPasswordPatterns() {
        String input = "My password: secret123";
        String result = service.redact(input);
        assertThat(result).isEqualTo("My [REDACTED]");
    }

    @Test
    void redact_shouldRedactApiKeyPatterns() {
        String input = "api_key=abc123xyz";
        String result = service.redact(input);
        assertThat(result).isEqualTo("[REDACTED]");
    }

    @Test
    void redact_shouldHandleMultipleSensitivePatterns() {
        String input = "Email: test@test.com, PAN: ABCDE1234F, Phone: 9876543210";
        String result = service.redact(input);
        assertThat(result).contains("[REDACTED]");
        assertThat(result).doesNotContain("test@test.com");
        assertThat(result).doesNotContain("ABCDE1234F");
        assertThat(result).doesNotContain("9876543210");
    }

    @Test
    void redact_shouldReturnNullForNullInput() {
        assertThat(service.redact(null)).isNull();
    }

    @Test
    void redact_shouldReturnBlankForBlankInput() {
        assertThat(service.redact("   ")).isEqualTo("   ");
    }

    @Test
    void redact_shouldNotModifyCleanText() {
        String input = "What documents do I need for a home loan?";
        String result = service.redact(input);
        assertThat(result).isEqualTo(input);
    }
}

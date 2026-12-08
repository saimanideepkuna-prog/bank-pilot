package com.bankpilot.booking.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/** Produces demo video meeting links of the form {@code https://meet.bankpilot.example.com/abc-defg-hij}. */
@Component
public class MeetingLinkGenerator {

    private static final String BASE_URL = "https://meet.bankpilot.example.com/";
    private static final String LETTERS = "abcdefghijklmnopqrstuvwxyz";

    private final SecureRandom random = new SecureRandom();

    public String generate() {
        return BASE_URL + part(3) + "-" + part(4) + "-" + part(3);
    }

    private String part(int length) {
        StringBuilder builder = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            builder.append(LETTERS.charAt(random.nextInt(LETTERS.length())));
        }
        return builder.toString();
    }
}

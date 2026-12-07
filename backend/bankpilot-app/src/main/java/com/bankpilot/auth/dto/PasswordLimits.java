package com.bankpilot.auth.dto;

import java.nio.charset.StandardCharsets;

final class PasswordLimits {

    // BCrypt only hashes the first 72 bytes, so longer passwords are rejected rather than silently truncated.
    static final int MAX_BYTES = 72;

    private PasswordLimits() {
    }

    static boolean withinBcryptLimit(String password) {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }
}

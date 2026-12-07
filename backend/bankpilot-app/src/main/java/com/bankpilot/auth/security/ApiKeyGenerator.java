package com.bankpilot.auth.security;

import java.security.SecureRandom;
import java.util.HexFormat;
import org.springframework.stereotype.Component;

@Component
public class ApiKeyGenerator {

    private static final String PREFIX = "bp_";
    private static final int KEY_BYTES = 16;

    private final SecureRandom secureRandom = new SecureRandom();

    public String generate() {
        byte[] bytes = new byte[KEY_BYTES];
        secureRandom.nextBytes(bytes);
        return PREFIX + HexFormat.of().formatHex(bytes);
    }
}

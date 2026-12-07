package com.bankpilot.auth.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ApiKeyHasherTest {

    private final ApiKeyHasher hasher = new ApiKeyHasher();

    @Test
    void hashIsDeterministicSha256Hex() {
        String key = "bp_3f9c1d7e5a2b4c8d9e0f1a2b3c4d5e6f";

        assertThat(hasher.hash(key)).isEqualTo(hasher.hash(key)).matches("^[0-9a-f]{64}$");
    }

    @Test
    void hashMatchesKnownSha256Vector() {
        assertThat(hasher.hash("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void hashDiffersFromKeyAndBetweenKeys() {
        assertThat(hasher.hash("bp_a")).isNotEqualTo("bp_a").isNotEqualTo(hasher.hash("bp_b"));
    }
}

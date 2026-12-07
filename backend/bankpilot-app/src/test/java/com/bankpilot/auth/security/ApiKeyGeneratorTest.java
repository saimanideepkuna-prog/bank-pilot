package com.bankpilot.auth.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ApiKeyGeneratorTest {

    private final ApiKeyGenerator generator = new ApiKeyGenerator();

    @Test
    void generatesPrefixedLowercaseHexKey() {
        assertThat(generator.generate()).matches("^bp_[0-9a-f]{32}$");
    }

    @Test
    void generatedKeysAreUnique() {
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            keys.add(generator.generate());
        }
        assertThat(keys).hasSize(1000);
    }
}

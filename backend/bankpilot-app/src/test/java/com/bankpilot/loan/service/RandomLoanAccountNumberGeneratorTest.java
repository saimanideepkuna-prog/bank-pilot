package com.bankpilot.loan.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RandomLoanAccountNumberGeneratorTest {

    private static final Clock CLOCK_2031 = Clock.fixed(Instant.parse("2031-03-04T10:00:00Z"), ZoneOffset.UTC);

    @Test
    void matchesTheAccountNumberFormat() {
        RandomLoanAccountNumberGenerator generator = new RandomLoanAccountNumberGenerator();

        for (int i = 0; i < 50; i++) {
            assertThat(generator.generate()).matches("^LN-\\d{4}-\\d{6}$");
        }
    }

    @Test
    void usesTheYearOfTheClock() {
        assertThat(new RandomLoanAccountNumberGenerator(CLOCK_2031, new Random(1)).generate())
                .startsWith("LN-2031-");
    }

    @Test
    void padsTheSuffixWithLeadingZeros() {
        RandomLoanAccountNumberGenerator generator = new RandomLoanAccountNumberGenerator(CLOCK_2031,
                new Random() {
                    @Override
                    public int nextInt(int bound) {
                        return 42;
                    }
                });

        assertThat(generator.generate()).isEqualTo("LN-2031-000042");
    }

    @Test
    void repeatedCallsVary() {
        RandomLoanAccountNumberGenerator generator = new RandomLoanAccountNumberGenerator();
        Set<String> numbers = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            numbers.add(generator.generate());
        }

        assertThat(numbers.size()).isGreaterThan(1);
    }
}

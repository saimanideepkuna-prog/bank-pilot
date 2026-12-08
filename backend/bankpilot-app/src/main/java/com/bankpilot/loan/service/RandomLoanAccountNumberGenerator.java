package com.bankpilot.loan.service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Year;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

@Component
public class RandomLoanAccountNumberGenerator implements LoanAccountNumberGenerator {

    private static final int SUFFIX_BOUND = 1_000_000;

    private final Clock clock;
    private final RandomGenerator random;

    public RandomLoanAccountNumberGenerator() {
        this(Clock.systemDefaultZone(), new SecureRandom());
    }

    RandomLoanAccountNumberGenerator(Clock clock, RandomGenerator random) {
        this.clock = clock;
        this.random = random;
    }

    @Override
    public String generate() {
        return "LN-%d-%06d".formatted(Year.now(clock).getValue(), random.nextInt(SUFFIX_BOUND));
    }
}

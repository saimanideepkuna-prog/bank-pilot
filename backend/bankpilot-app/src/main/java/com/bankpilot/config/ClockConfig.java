package com.bankpilot.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /** UTC clock injected into time-dependent services so tests can substitute a fixed clock. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}

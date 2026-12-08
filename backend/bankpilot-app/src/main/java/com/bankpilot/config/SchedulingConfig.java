package com.bankpilot.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Enables the demo status progression job. */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}

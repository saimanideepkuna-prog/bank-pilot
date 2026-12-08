package com.bankpilot.loan.service;

import com.bankpilot.loan.entity.ValidationStatus;
import java.util.List;

/** Outcome of validating an uploaded document: a status plus human readable issues (empty when valid). */
public record DocumentValidationResult(ValidationStatus status, List<String> issues) {

    public DocumentValidationResult {
        issues = List.copyOf(issues);
    }
}

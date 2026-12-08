package com.bankpilot.loan.exception;

import org.springframework.http.HttpStatus;

/** Raised when a loan application id does not exist (HTTP 404). */
public class ApplicationNotFoundException extends LoanException {

    public ApplicationNotFoundException() {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", "Application not found");
    }
}

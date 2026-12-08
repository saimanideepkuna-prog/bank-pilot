package com.bankpilot.loan.exception;

import org.springframework.http.HttpStatus;

/** Raised when an operation needs a DRAFT application but it has already moved on (HTTP 409). */
public class ApplicationNotDraftException extends LoanException {

    public ApplicationNotDraftException() {
        super(HttpStatus.CONFLICT, "APPLICATION_NOT_DRAFT", "Application is not in DRAFT");
    }
}

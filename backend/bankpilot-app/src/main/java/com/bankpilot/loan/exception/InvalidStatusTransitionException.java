package com.bankpilot.loan.exception;

import org.springframework.http.HttpStatus;

/** Raised when a status change is not a legal step of the application lifecycle (HTTP 409). */
public class InvalidStatusTransitionException extends LoanException {

    private static final String CODE = "INVALID_STATUS_TRANSITION";

    public InvalidStatusTransitionException(String from, String to) {
        super(HttpStatus.CONFLICT, CODE, "Cannot move application from " + from + " to " + to);
    }

    /** For an advance request from a status that has no next step. */
    public InvalidStatusTransitionException(String from) {
        super(HttpStatus.CONFLICT, CODE, "Cannot advance application from " + from);
    }
}

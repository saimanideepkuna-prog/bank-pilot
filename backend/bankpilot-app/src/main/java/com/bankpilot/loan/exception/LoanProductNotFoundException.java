package com.bankpilot.loan.exception;

import org.springframework.http.HttpStatus;

/** Raised when a loan product id does not exist (HTTP 404). */
public class LoanProductNotFoundException extends LoanException {

    public LoanProductNotFoundException() {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", "Product not found");
    }
}

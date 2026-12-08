package com.bankpilot.loan.exception;

import org.springframework.http.HttpStatus;

/** Raised for a syntactically valid request that breaks a business rule, such as an amount outside the product range. */
public class InvalidLoanRequestException extends LoanException {

    public InvalidLoanRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, "BAD_REQUEST", message);
    }
}

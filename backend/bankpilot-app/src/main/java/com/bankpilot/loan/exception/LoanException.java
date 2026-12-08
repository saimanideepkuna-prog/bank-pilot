package com.bankpilot.loan.exception;

import org.springframework.http.HttpStatus;

/** Base type for loan application errors; the global exception handler maps status, code and message. */
public abstract class LoanException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    protected LoanException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}

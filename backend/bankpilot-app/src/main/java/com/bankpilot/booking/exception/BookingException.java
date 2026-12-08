package com.bankpilot.booking.exception;

import org.springframework.http.HttpStatus;

/** Base type for booking errors; the global exception handler maps status, code and message. */
public abstract class BookingException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    protected BookingException(HttpStatus status, String code, String message) {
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

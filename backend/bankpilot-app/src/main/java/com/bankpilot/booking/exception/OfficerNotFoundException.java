package com.bankpilot.booking.exception;

import org.springframework.http.HttpStatus;

/** Raised when an officer id does not exist (HTTP 404). */
public class OfficerNotFoundException extends BookingException {

    public OfficerNotFoundException() {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", "Officer not found");
    }
}

package com.bankpilot.booking.exception;

import org.springframework.http.HttpStatus;

/** Raised for request rules that bean validation cannot express (HTTP 400). */
public class InvalidBookingRequestException extends BookingException {

    public InvalidBookingRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, "BAD_REQUEST", message);
    }
}

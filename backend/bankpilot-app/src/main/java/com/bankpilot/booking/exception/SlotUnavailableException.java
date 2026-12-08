package com.bankpilot.booking.exception;

import org.springframework.http.HttpStatus;

/** Raised when the requested slot is not offered by the officer or is already booked (HTTP 409). */
public class SlotUnavailableException extends BookingException {

    public SlotUnavailableException() {
        super(HttpStatus.CONFLICT, "SLOT_UNAVAILABLE", "Selected slot is already booked");
    }
}

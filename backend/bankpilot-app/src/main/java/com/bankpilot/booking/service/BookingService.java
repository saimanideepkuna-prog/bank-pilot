package com.bankpilot.booking.service;

import com.bankpilot.booking.dto.BookingResponse;
import com.bankpilot.booking.dto.CreateBookingRequest;

public interface BookingService {

    /**
     * Confirms a consultation. Fails with 400 for a past slot, 404 for an unknown profile, officer or
     * application, and 409 SLOT_UNAVAILABLE when the slot is not offered or already booked (also when a
     * concurrent request wins the race).
     */
    BookingResponse create(CreateBookingRequest request);
}

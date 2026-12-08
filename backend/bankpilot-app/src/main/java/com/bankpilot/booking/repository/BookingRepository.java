package com.bankpilot.booking.repository;

import com.bankpilot.booking.entity.Booking;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    boolean existsByOfficerIdAndSlotStart(String officerId, Instant slotStart);
}

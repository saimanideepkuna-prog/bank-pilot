package com.bankpilot.booking.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bankpilot.booking.entity.Booking;
import com.bankpilot.booking.entity.BookingMode;
import com.bankpilot.booking.entity.BookingStatus;
import com.bankpilot.booking.entity.OfficerSlot;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
class BookingRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-12-08T09:00:00Z");
    private static final Instant PAST = Instant.parse("2026-12-07T10:00:00Z");
    private static final Instant BOOKED = Instant.parse("2026-12-09T10:00:00Z");
    private static final Instant FREE = Instant.parse("2026-12-09T11:00:00Z");

    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private OfficerSlotRepository officerSlotRepository;

    private static Booking booking(String officerId, Instant slot) {
        Booking booking = new Booking();
        booking.setProfileId(UUID.randomUUID());
        booking.setOfficerId(officerId);
        booking.setMode(BookingMode.VIDEO);
        booking.setSlotStart(slot);
        booking.setStatus(BookingStatus.CONFIRMED);
        return booking;
    }

    @Test
    void secondBookingOfSameOfficerSlotViolatesUniqueConstraint() {
        bookingRepository.saveAndFlush(booking("OFF-1", BOOKED));
        // Same slot for another officer is fine.
        assertThat(bookingRepository.saveAndFlush(booking("OFF-2", BOOKED))).isNotNull();

        assertThatThrownBy(() -> bookingRepository.saveAndFlush(booking("OFF-1", BOOKED)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void availabilityExcludesBookedAndPastSlotsAndIsAscending() {
        officerSlotRepository.saveAll(List.of(new OfficerSlot("OFF-1", FREE), new OfficerSlot("OFF-1", BOOKED),
                new OfficerSlot("OFF-1", PAST), new OfficerSlot("OFF-2", BOOKED)));
        bookingRepository.saveAndFlush(booking("OFF-1", BOOKED));

        List<OfficerSlot> available = officerSlotRepository.findAvailable(List.of("OFF-1", "OFF-2"), NOW);

        assertThat(available).extracting(OfficerSlot::getOfficerId, OfficerSlot::getSlotStart)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("OFF-2", BOOKED),
                        org.assertj.core.groups.Tuple.tuple("OFF-1", FREE));
        assertThat(officerSlotRepository.existsByOfficerIdAndSlotStart("OFF-1", FREE)).isTrue();
        assertThat(officerSlotRepository.existsByOfficerIdAndSlotStart("OFF-2", FREE)).isFalse();
    }
}

package com.bankpilot.booking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bankpilot.booking.dto.BookingResponse;
import com.bankpilot.booking.dto.CreateBookingRequest;
import com.bankpilot.booking.entity.Booking;
import com.bankpilot.booking.entity.BookingMode;
import com.bankpilot.booking.entity.BookingStatus;
import com.bankpilot.booking.entity.Officer;
import com.bankpilot.booking.exception.InvalidBookingRequestException;
import com.bankpilot.booking.exception.OfficerNotFoundException;
import com.bankpilot.booking.exception.SlotUnavailableException;
import com.bankpilot.booking.repository.BookingRepository;
import com.bankpilot.booking.repository.OfficerRepository;
import com.bankpilot.booking.repository.OfficerSlotRepository;
import com.bankpilot.loan.exception.ApplicationNotFoundException;
import com.bankpilot.loan.repository.LoanApplicationRepository;
import com.bankpilot.profile.service.ProfileService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class BookingServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-08T09:00:00Z");
    private static final Instant SLOT = Instant.parse("2026-12-09T10:00:00Z");
    private static final UUID PROFILE = UUID.randomUUID();

    @Mock
    private ProfileService profileService;
    @Mock
    private LoanApplicationRepository loanApplicationRepository;
    @Mock
    private OfficerRepository officerRepository;
    @Mock
    private OfficerSlotRepository officerSlotRepository;
    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private MeetingLinkGenerator meetingLinkGenerator;

    private BookingServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new BookingServiceImpl(profileService, loanApplicationRepository, officerRepository,
                officerSlotRepository, bookingRepository, meetingLinkGenerator, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static CreateBookingRequest request(BookingMode mode, Instant slot, UUID applicationId) {
        return new CreateBookingRequest(PROFILE, " OFF-101 ", applicationId, mode, slot, "Topic");
    }

    private static Officer officer() {
        Officer officer = new Officer();
        officer.setOfficerId("OFF-101");
        officer.setBranchId("BR-001");
        return officer;
    }

    private void givenOfficerAndOfferedFreeSlot() {
        when(officerRepository.findById("OFF-101")).thenReturn(Optional.of(officer()));
        when(officerSlotRepository.existsByOfficerIdAndSlotStart("OFF-101", SLOT)).thenReturn(true);
        when(bookingRepository.existsByOfficerIdAndSlotStart("OFF-101", SLOT)).thenReturn(false);
    }

    @Test
    void videoBookingGetsMeetingLinkAndNoBranch() {
        givenOfficerAndOfferedFreeSlot();
        when(meetingLinkGenerator.generate()).thenReturn("https://meet.bankpilot.example.com/abc-defg-hij");
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(call -> call.getArgument(0));

        BookingResponse response = service.create(request(BookingMode.VIDEO, SLOT, null));

        assertThat(response.status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(response.meetingLink()).isEqualTo("https://meet.bankpilot.example.com/abc-defg-hij");
        assertThat(response.branchId()).isNull();
        assertThat(response.officerId()).isEqualTo("OFF-101");
    }

    @Test
    void branchVisitGetsOfficersBranchAndNoMeetingLink() {
        givenOfficerAndOfferedFreeSlot();
        UUID applicationId = UUID.randomUUID();
        when(loanApplicationRepository.existsById(applicationId)).thenReturn(true);
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(call -> call.getArgument(0));

        BookingResponse response = service.create(request(BookingMode.BRANCH_VISIT, SLOT, applicationId));

        assertThat(response.branchId()).isEqualTo("BR-001");
        assertThat(response.meetingLink()).isNull();
        assertThat(response.applicationId()).isEqualTo(applicationId);
        verify(meetingLinkGenerator, never()).generate();
    }

    @Test
    void pastSlotIsRejected() {
        assertThatThrownBy(() -> service.create(request(BookingMode.VIDEO, NOW, null)))
                .isInstanceOf(InvalidBookingRequestException.class)
                .hasMessage("slotStart must be in the future");
    }

    @Test
    void unknownOfficerAndUnknownApplicationAreNotFound() {
        when(officerRepository.findById("OFF-101")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.create(request(BookingMode.VIDEO, SLOT, null)))
                .isInstanceOf(OfficerNotFoundException.class);

        UUID applicationId = UUID.randomUUID();
        when(officerRepository.findById("OFF-101")).thenReturn(Optional.of(officer()));
        when(loanApplicationRepository.existsById(applicationId)).thenReturn(false);
        assertThatThrownBy(() -> service.create(request(BookingMode.VIDEO, SLOT, applicationId)))
                .isInstanceOf(ApplicationNotFoundException.class);
    }

    @Test
    void slotNotOfferedOrAlreadyBookedIsUnavailable() {
        when(officerRepository.findById("OFF-101")).thenReturn(Optional.of(officer()));
        when(officerSlotRepository.existsByOfficerIdAndSlotStart("OFF-101", SLOT)).thenReturn(false);
        assertThatThrownBy(() -> service.create(request(BookingMode.VIDEO, SLOT, null)))
                .isInstanceOf(SlotUnavailableException.class);

        when(officerSlotRepository.existsByOfficerIdAndSlotStart("OFF-101", SLOT)).thenReturn(true);
        when(bookingRepository.existsByOfficerIdAndSlotStart("OFF-101", SLOT)).thenReturn(true);
        assertThatThrownBy(() -> service.create(request(BookingMode.VIDEO, SLOT, null)))
                .isInstanceOf(SlotUnavailableException.class);
        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void uniqueConstraintViolationFromRaceIsTranslatedToSlotUnavailable() {
        givenOfficerAndOfferedFreeSlot();
        when(bookingRepository.saveAndFlush(any(Booking.class)))
                .thenThrow(new DataIntegrityViolationException("uk_booking_officer_slot"));

        assertThatThrownBy(() -> service.create(request(BookingMode.BRANCH_VISIT, SLOT, null)))
                .isInstanceOf(SlotUnavailableException.class)
                .hasMessage("Selected slot is already booked");
    }
}

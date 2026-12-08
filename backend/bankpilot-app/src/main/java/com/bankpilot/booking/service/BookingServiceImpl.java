package com.bankpilot.booking.service;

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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class BookingServiceImpl implements BookingService {

    private final ProfileService profileService;
    private final LoanApplicationRepository loanApplicationRepository;
    private final OfficerRepository officerRepository;
    private final OfficerSlotRepository officerSlotRepository;
    private final BookingRepository bookingRepository;
    private final MeetingLinkGenerator meetingLinkGenerator;
    private final Clock clock;

    public BookingServiceImpl(ProfileService profileService, LoanApplicationRepository loanApplicationRepository,
            OfficerRepository officerRepository, OfficerSlotRepository officerSlotRepository,
            BookingRepository bookingRepository, MeetingLinkGenerator meetingLinkGenerator, Clock clock) {
        this.profileService = profileService;
        this.loanApplicationRepository = loanApplicationRepository;
        this.officerRepository = officerRepository;
        this.officerSlotRepository = officerSlotRepository;
        this.bookingRepository = bookingRepository;
        this.meetingLinkGenerator = meetingLinkGenerator;
        this.clock = clock;
    }

    @Override
    public BookingResponse create(CreateBookingRequest request) {
        if (!request.slotStart().isAfter(Instant.now(clock))) {
            throw new InvalidBookingRequestException("slotStart must be in the future");
        }
        profileService.getProfile(request.profileId());
        Officer officer = officerRepository.findById(request.officerId().trim())
                .orElseThrow(OfficerNotFoundException::new);
        if (request.applicationId() != null && !loanApplicationRepository.existsById(request.applicationId())) {
            throw new ApplicationNotFoundException();
        }
        String officerId = officer.getOfficerId();
        if (!officerSlotRepository.existsByOfficerIdAndSlotStart(officerId, request.slotStart())
                || bookingRepository.existsByOfficerIdAndSlotStart(officerId, request.slotStart())) {
            throw new SlotUnavailableException();
        }

        Booking booking = new Booking();
        booking.setProfileId(request.profileId());
        booking.setOfficerId(officerId);
        booking.setApplicationId(request.applicationId());
        booking.setMode(request.mode());
        booking.setSlotStart(request.slotStart());
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setTopic(request.topic());
        if (request.mode() == BookingMode.VIDEO) {
            booking.setMeetingLink(meetingLinkGenerator.generate());
        } else {
            booking.setBranchId(officer.getBranchId());
        }
        return toResponse(saveOrTranslateRace(booking));
    }

    /** The unique (officer, slot) constraint decides races: the loser is reported as an unavailable slot. */
    private Booking saveOrTranslateRace(Booking booking) {
        try {
            return bookingRepository.saveAndFlush(booking);
        } catch (DataIntegrityViolationException ex) {
            throw new SlotUnavailableException();
        }
    }

    private static BookingResponse toResponse(Booking booking) {
        return new BookingResponse(booking.getBookingId(), booking.getProfileId(), booking.getOfficerId(),
                booking.getApplicationId(), booking.getMode(), booking.getSlotStart(), booking.getStatus(),
                booking.getMeetingLink(), booking.getBranchId(), booking.getTopic());
    }
}

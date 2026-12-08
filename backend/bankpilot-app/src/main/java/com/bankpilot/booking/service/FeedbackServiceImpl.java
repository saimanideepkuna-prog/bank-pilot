package com.bankpilot.booking.service;

import com.bankpilot.booking.dto.CreateFeedbackRequest;
import com.bankpilot.booking.dto.FeedbackResponse;
import com.bankpilot.booking.entity.Feedback;
import com.bankpilot.booking.repository.FeedbackRepository;
import com.bankpilot.profile.service.ProfileService;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class FeedbackServiceImpl implements FeedbackService {

    private final ProfileService profileService;
    private final FeedbackRepository feedbackRepository;
    private final Clock clock;

    public FeedbackServiceImpl(ProfileService profileService, FeedbackRepository feedbackRepository, Clock clock) {
        this.profileService = profileService;
        this.feedbackRepository = feedbackRepository;
        this.clock = clock;
    }

    @Override
    public FeedbackResponse submit(CreateFeedbackRequest request) {
        profileService.getProfile(request.profileId());
        Feedback feedback = new Feedback();
        feedback.setProfileId(request.profileId());
        feedback.setTargetType(request.targetType());
        feedback.setTargetId(request.targetId().trim());
        feedback.setRating(request.rating());
        feedback.setComment(request.comment());
        feedback.setCreatedAt(Instant.now(clock).truncatedTo(ChronoUnit.MICROS));
        Feedback saved = feedbackRepository.save(feedback);
        return new FeedbackResponse(saved.getFeedbackId(), saved.getProfileId(), saved.getTargetType(),
                saved.getTargetId(), saved.getRating(), saved.getComment(), saved.getCreatedAt());
    }
}

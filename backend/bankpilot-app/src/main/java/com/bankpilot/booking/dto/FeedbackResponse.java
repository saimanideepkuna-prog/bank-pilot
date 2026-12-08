package com.bankpilot.booking.dto;

import com.bankpilot.booking.entity.FeedbackTargetType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(name = "Feedback")
public record FeedbackResponse(UUID feedbackId, UUID profileId, FeedbackTargetType targetType, String targetId,
        int rating, String comment, Instant createdAt) {
}

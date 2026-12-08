package com.bankpilot.booking.service;

import com.bankpilot.booking.dto.CreateFeedbackRequest;
import com.bankpilot.booking.dto.FeedbackResponse;

public interface FeedbackService {

    /** Records a rating for an existing profile; fails with 404 when the profile is unknown. */
    FeedbackResponse submit(CreateFeedbackRequest request);
}

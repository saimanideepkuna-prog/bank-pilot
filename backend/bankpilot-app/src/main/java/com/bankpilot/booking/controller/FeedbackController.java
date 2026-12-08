package com.bankpilot.booking.controller;

import com.bankpilot.booking.dto.CreateFeedbackRequest;
import com.bankpilot.booking.dto.FeedbackResponse;
import com.bankpilot.booking.service.FeedbackService;
import com.bankpilot.config.OpenApiConfig;
import com.bankpilot.exception.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping("/feedback")
    @ResponseStatus(HttpStatus.CREATED)
    @Tag(name = "Feedback")
    @Operation(operationId = "submitFeedback", summary = "Rate AI guidance or an officer consultation",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME))
    @ApiResponse(responseCode = "201", description = "Feedback recorded",
            content = @Content(schema = @Schema(implementation = FeedbackResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Profile not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public FeedbackResponse submitFeedback(@Valid @RequestBody CreateFeedbackRequest request) {
        return feedbackService.submit(request);
    }
}

package com.bankpilot.notification.controller;

import com.bankpilot.config.OpenApiConfig;
import com.bankpilot.exception.ApiError;
import com.bankpilot.notification.dto.ApplicationStatusResponse;
import com.bankpilot.notification.dto.PriorityResultResponse;
import com.bankpilot.notification.dto.SetPriorityRequest;
import com.bankpilot.notification.service.ApplicationPriorityService;
import com.bankpilot.notification.service.ApplicationStatusService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/loan-applications")
public class ApplicationStatusController {

    private final ApplicationStatusService statusService;
    private final ApplicationPriorityService priorityService;

    public ApplicationStatusController(ApplicationStatusService statusService,
            ApplicationPriorityService priorityService) {
        this.statusService = statusService;
        this.priorityService = priorityService;
    }

    @GetMapping("/{applicationId}/status")
    @Tag(name = "Application Status")
    @Operation(operationId = "getApplicationStatus",
            summary = "Get current status, document validation and next steps",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME),
            description = "applicationId is the id returned by POST /loan-applications. Documents listed are those "
                    + "uploaded to that application.")
    @ApiResponse(responseCode = "200", description = "Application status",
            content = @Content(schema = @Schema(implementation = ApplicationStatusResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid application id",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Resource not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ApplicationStatusResponse getApplicationStatus(@PathVariable UUID applicationId) {
        return statusService.getStatus(applicationId);
    }

    @PutMapping("/{applicationId}/priority")
    @Tag(name = "Application Status")
    @Operation(operationId = "setApplicationPriority", summary = "Flag or unflag an application as urgent",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME),
            description = "Urgent applications get an alert and alternative suggestions (for example a "
                    + "pre-approved top-up or overdraft).")
    @ApiResponse(responseCode = "200", description = "Priority updated",
            content = @Content(schema = @Schema(implementation = PriorityResultResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Resource not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public PriorityResultResponse setApplicationPriority(@PathVariable UUID applicationId,
            @Valid @RequestBody SetPriorityRequest request) {
        return priorityService.setPriority(applicationId, request);
    }
}

package com.bankpilot.notification.controller;

import com.bankpilot.config.OpenApiConfig;
import com.bankpilot.exception.ApiError;
import com.bankpilot.notification.dto.NotificationResponse;
import com.bankpilot.notification.entity.NotificationType;
import com.bankpilot.notification.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/profiles/{profileId}/notifications")
    @Tag(name = "Notifications")
    @Operation(operationId = "listNotifications", summary = "List notifications for a customer profile",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME),
            description = "profileId is the id returned by POST /profiles. Notifications with an applicationId "
                    + "relate to that loan application. Newest first.")
    @ApiResponse(responseCode = "200", description = "Notifications, newest first",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = NotificationResponse.class))))
    @ApiResponse(responseCode = "400", description = "Invalid id or query parameter",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Resource not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public List<NotificationResponse> listNotifications(@PathVariable UUID profileId,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(required = false) NotificationType type) {
        return notificationService.list(profileId, unreadOnly, type);
    }

    @PutMapping("/notifications/{notificationId}/read")
    @Tag(name = "Notifications")
    @Operation(operationId = "markNotificationRead", summary = "Mark a notification as read",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME))
    @ApiResponse(responseCode = "200", description = "Notification updated",
            content = @Content(schema = @Schema(implementation = NotificationResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid id",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Resource not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public NotificationResponse markNotificationRead(@PathVariable UUID notificationId) {
        return notificationService.markRead(notificationId);
    }
}

package com.bankpilot.notification.controller;

import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bankpilot.auth.dto.UserResponse;
import com.bankpilot.auth.entity.UserType;
import com.bankpilot.auth.exception.UnauthorizedException;
import com.bankpilot.auth.service.AuthService;
import com.bankpilot.notification.dto.NotificationResponse;
import com.bankpilot.notification.entity.NotificationType;
import com.bankpilot.notification.exception.NotificationNotFoundException;
import com.bankpilot.notification.service.NotificationService;
import com.bankpilot.profile.exception.ProfileNotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(NotificationController.class)
class NotificationControllerTest {

    private static final String KEY = "bp_valid";
    private static final UUID PROFILE_ID = UUID.fromString("3fa85f64-5717-4562-b3fc-2c963f66afa6");
    private static final UUID NOTIFICATION_ID = UUID.fromString("4d6a5b7c-8e9f-4a1b-b2c3-d4e5f6a7b8c9");
    private static final UUID APPLICATION_ID = UUID.fromString("7c9e6679-7425-40de-944b-e07fc1f90ae7");

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private NotificationService notificationService;
    @MockBean
    private AuthService authService;

    @BeforeEach
    void stubApiKeys() {
        when(authService.resolveApiKey(KEY)).thenReturn(new UserResponse(UUID.randomUUID(), UserType.CUSTOMER,
                "priya.sharma", "Priya Sharma", "priya.sharma@example.com", "+919876543210", null, PROFILE_ID));
        when(authService.resolveApiKey(isNull())).thenThrow(new UnauthorizedException());
    }

    private static NotificationResponse notification(boolean read) {
        return new NotificationResponse(NOTIFICATION_ID, PROFILE_ID, NotificationType.DOCUMENT_REQUEST,
                "Document required", "Please upload your address proof to continue your loan application.",
                APPLICATION_ID, read, Instant.parse("2026-12-07T11:05:00Z"));
    }

    @Test
    void listReturnsTheContractShapeAndPassesFilters() throws Exception {
        when(notificationService.list(PROFILE_ID, true, NotificationType.DOCUMENT_REQUEST))
                .thenReturn(List.of(notification(false)));

        mockMvc.perform(get("/profiles/{id}/notifications?unreadOnly=true&type=DOCUMENT_REQUEST", PROFILE_ID)
                .header("x-api-key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].notificationId").value(NOTIFICATION_ID.toString()))
                .andExpect(jsonPath("$[0].profileId").value(PROFILE_ID.toString()))
                .andExpect(jsonPath("$[0].type").value("DOCUMENT_REQUEST"))
                .andExpect(jsonPath("$[0].applicationId").value(APPLICATION_ID.toString()))
                .andExpect(jsonPath("$[0].read").value(false))
                .andExpect(jsonPath("$[0].createdAt").value("2026-12-07T11:05:00Z"));
    }

    @Test
    void listDefaultsToAllNotifications() throws Exception {
        when(notificationService.list(PROFILE_ID, false, null)).thenReturn(List.of());

        mockMvc.perform(get("/profiles/{id}/notifications", PROFILE_ID).header("x-api-key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        verify(notificationService).list(PROFILE_ID, false, null);
    }

    @Test
    void listMapsAnUnknownProfileToNotFoundAndBadParametersToBadRequest() throws Exception {
        when(notificationService.list(PROFILE_ID, false, null)).thenThrow(new ProfileNotFoundException());

        mockMvc.perform(get("/profiles/{id}/notifications", PROFILE_ID).header("x-api-key", KEY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mockMvc.perform(get("/profiles/not-a-uuid/notifications").header("x-api-key", KEY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("profileId is invalid"));
        mockMvc.perform(get("/profiles/{id}/notifications?type=BAD", PROFILE_ID).header("x-api-key", KEY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("type is invalid"));
    }

    @Test
    void markReadReturnsTheUpdatedNotificationAndMapsUnknownIdsToNotFound() throws Exception {
        when(notificationService.markRead(NOTIFICATION_ID)).thenReturn(notification(true));
        UUID unknown = UUID.randomUUID();
        when(notificationService.markRead(unknown)).thenThrow(new NotificationNotFoundException());

        mockMvc.perform(put("/notifications/{id}/read", NOTIFICATION_ID).header("x-api-key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
        mockMvc.perform(put("/notifications/{id}/read", unknown).header("x-api-key", KEY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Notification not found"));
        mockMvc.perform(put("/notifications/not-a-uuid/read").header("x-api-key", KEY))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingKeyIsUnauthorized() throws Exception {
        mockMvc.perform(get("/profiles/{id}/notifications", PROFILE_ID)).andExpect(status().isUnauthorized());
    }
}

package com.bankpilot.notification.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bankpilot.auth.dto.UserResponse;
import com.bankpilot.auth.entity.UserType;
import com.bankpilot.auth.service.AuthService;
import com.bankpilot.loan.entity.ApplicationPriority;
import com.bankpilot.loan.entity.ApplicationStatus;
import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.ValidationStatus;
import com.bankpilot.loan.exception.ApplicationNotFoundException;
import com.bankpilot.notification.dto.ApplicationStatusResponse;
import com.bankpilot.notification.dto.DocumentValidationResponse;
import com.bankpilot.notification.dto.PriorityResultResponse;
import com.bankpilot.notification.dto.SetPriorityRequest;
import com.bankpilot.notification.exception.InvalidPriorityRequestException;
import com.bankpilot.notification.service.ApplicationPriorityService;
import com.bankpilot.notification.service.ApplicationStatusService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ApplicationStatusController.class)
class ApplicationStatusControllerTest {

    private static final String KEY = "bp_valid";
    private static final UUID APPLICATION_ID = UUID.fromString("7c9e6679-7425-40de-944b-e07fc1f90ae7");
    private static final UUID DOCUMENT_ID = UUID.fromString("1b4e28ba-2fa1-11d2-883f-0016d3cca427");

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private ApplicationStatusService statusService;
    @MockBean
    private ApplicationPriorityService priorityService;
    @MockBean
    private AuthService authService;

    @BeforeEach
    void stubApiKey() {
        when(authService.resolveApiKey(KEY)).thenReturn(new UserResponse(UUID.randomUUID(), UserType.CUSTOMER,
                "priya.sharma", "Priya Sharma", "priya.sharma@example.com", "+919876543210", null, UUID.randomUUID()));
    }

    @Test
    void statusReturnsTheContractShape() throws Exception {
        when(statusService.getStatus(APPLICATION_ID)).thenReturn(new ApplicationStatusResponse(APPLICATION_ID,
                ApplicationStatus.UNDER_REVIEW, ApplicationPriority.NORMAL,
                List.of(new DocumentValidationResponse(DOCUMENT_ID, DocumentType.SALARY_SLIP,
                        ValidationStatus.NEEDS_REVIEW, List.of("Income mismatch"))),
                List.of("Upload ADDRESS_PROOF"), "Upload the pending document so the officer can proceed.",
                Instant.parse("2026-12-07T11:00:00Z")));

        mockMvc.perform(get("/loan-applications/{id}/status", APPLICATION_ID).header("x-api-key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationId").value(APPLICATION_ID.toString()))
                .andExpect(jsonPath("$.status").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.priority").value("NORMAL"))
                .andExpect(jsonPath("$.documents[0].documentId").value(DOCUMENT_ID.toString()))
                .andExpect(jsonPath("$.documents[0].validationStatus").value("NEEDS_REVIEW"))
                .andExpect(jsonPath("$.documents[0].issues[0]").value("Income mismatch"))
                .andExpect(jsonPath("$.pendingItems[0]").value("Upload ADDRESS_PROOF"))
                .andExpect(jsonPath("$.updatedAt").value("2026-12-07T11:00:00Z"));
    }

    @Test
    void statusMapsUnknownApplicationToNotFoundAndBadIdToBadRequest() throws Exception {
        UUID unknown = UUID.randomUUID();
        when(statusService.getStatus(unknown)).thenThrow(new ApplicationNotFoundException());

        mockMvc.perform(get("/loan-applications/{id}/status", unknown).header("x-api-key", KEY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Application not found"));
        mockMvc.perform(get("/loan-applications/not-a-uuid/status").header("x-api-key", KEY))
                .andExpect(status().isBadRequest());
    }

    @Test
    void priorityReturnsTheResultForAValidRequest() throws Exception {
        when(priorityService.setPriority(eq(APPLICATION_ID), any(SetPriorityRequest.class)))
                .thenReturn(new PriorityResultResponse(APPLICATION_ID, ApplicationPriority.URGENT,
                        LocalDate.parse("2026-12-15"), List.of("Overdraft facility up to 50000")));

        mockMvc.perform(put("/loan-applications/{id}/priority", APPLICATION_ID).header("x-api-key", KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"priority\":\"URGENT\",\"reason\":\"Medical emergency\",\"deadline\":\"2026-12-15\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("URGENT"))
                .andExpect(jsonPath("$.deadline").value("2026-12-15"))
                .andExpect(jsonPath("$.alternativeSuggestions[0]").value("Overdraft facility up to 50000"));
    }

    @Test
    void priorityRejectsMissingPriorityMalformedBodiesAndServiceErrors() throws Exception {
        mockMvc.perform(put("/loan-applications/{id}/priority", APPLICATION_ID).header("x-api-key", KEY)
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("priority is mandatory"));
        mockMvc.perform(put("/loan-applications/{id}/priority", APPLICATION_ID).header("x-api-key", KEY)
                .contentType(MediaType.APPLICATION_JSON).content("{\"priority\":\"HIGH\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed request body"));
        verifyNoInteractions(priorityService);

        when(priorityService.setPriority(eq(APPLICATION_ID), any(SetPriorityRequest.class)))
                .thenThrow(new InvalidPriorityRequestException("deadline must be a future date"));
        mockMvc.perform(put("/loan-applications/{id}/priority", APPLICATION_ID).header("x-api-key", KEY)
                .contentType(MediaType.APPLICATION_JSON).content("{\"priority\":\"URGENT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("deadline must be a future date"));
    }
}

package com.bankpilot.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** POST /bookings and POST /feedback through the real application context. Books only OFF-103 slots. */
@SpringBootTest
@AutoConfigureMockMvc
class BookingApiIntegrationTest {

    private static final String OFFICER = "OFF-103";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;

    private String apiKey;
    private String profileId;

    @BeforeEach
    void signUp() throws Exception {
        BookingTestSupport.Customer customer = BookingTestSupport.signUpCustomer(mockMvc, objectMapper);
        apiKey = customer.apiKey();
        profileId = customer.profileId();
    }

    private ResultActions postJson(String path, Object body, String key) throws Exception {
        var builder = post(path).contentType(MediaType.APPLICATION_JSON)
                .content(body instanceof String text ? text : objectMapper.writeValueAsString(body));
        if (key != null) {
            builder.header("x-api-key", key);
        }
        return mockMvc.perform(builder);
    }

    private Map<String, Object> bookingBody(String mode, Instant slotStart) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("profileId", profileId);
        body.put("officerId", OFFICER);
        body.put("mode", mode);
        body.put("slotStart", slotStart.toString());
        body.put("topic", "Home loan restructuring");
        return body;
    }

    private List<String> availableSlots() throws Exception {
        String json = mockMvc.perform(get("/officers").param("branchId", "BR-002").header("x-api-key", apiKey))
                .andReturn().getResponse().getContentAsString();
        for (JsonNode officer : objectMapper.readTree(json)) {
            if (OFFICER.equals(officer.get("officerId").asText())) {
                return objectMapper.convertValue(officer.get("availableSlots"),
                        objectMapper.getTypeFactory().constructCollectionType(List.class, String.class));
            }
        }
        throw new AssertionError("officer not listed");
    }

    @Test
    void videoAndBranchVisitBookingsAreConfirmedAndSlotsAreConsumedOnce() throws Exception {
        List<String> before = availableSlots();
        Instant videoSlot = Instant.parse(before.get(0));
        Instant visitSlot = Instant.parse(before.get(1));

        postJson("/bookings", bookingBody("VIDEO", videoSlot), apiKey)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingId").isNotEmpty())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.mode").value("VIDEO"))
                .andExpect(jsonPath("$.officerId").value(OFFICER))
                .andExpect(jsonPath("$.slotStart").value(videoSlot.toString()))
                .andExpect(jsonPath("$.branchId").doesNotExist())
                .andExpect(jsonPath("$.meetingLink", matchesPattern(
                        "^https://meet\\.bankpilot\\.example\\.com/[a-z]{3}-[a-z]{4}-[a-z]{3}$")));

        assertThat(availableSlots()).doesNotContain(videoSlot.toString()).contains(visitSlot.toString());

        postJson("/bookings", bookingBody("VIDEO", videoSlot), apiKey)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLOT_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value("Selected slot is already booked"));

        postJson("/bookings", bookingBody("BRANCH_VISIT", visitSlot), apiKey)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.branchId").value("BR-002"))
                .andExpect(jsonPath("$.meetingLink").doesNotExist());
    }

    @Test
    void slotNotOfferedByOfficerReturns409() throws Exception {
        Instant offHours = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.DAYS)
                .plus(3, ChronoUnit.HOURS);

        postJson("/bookings", bookingBody("VIDEO", offHours), apiKey)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLOT_UNAVAILABLE"));
    }

    @Test
    void invalidBookingRequestsReturn400() throws Exception {
        Instant future = Instant.now().plus(1, ChronoUnit.DAYS);
        Map<String, Object> noMode = bookingBody("VIDEO", future);
        noMode.remove("mode");
        postJson("/bookings", noMode, apiKey)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("mode is mandatory"));

        postJson("/bookings", bookingBody("PHONE", future), apiKey)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed request body"));

        postJson("/bookings", "{bad", apiKey)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed request body"));

        postJson("/bookings", bookingBody("VIDEO", Instant.now().minus(1, ChronoUnit.DAYS)), apiKey)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("slotStart must be in the future"));
    }

    @Test
    void unknownProfileOfficerOrApplicationReturn404() throws Exception {
        Instant future = Instant.now().plus(1, ChronoUnit.DAYS);

        Map<String, Object> unknownProfile = bookingBody("VIDEO", future);
        unknownProfile.put("profileId", UUID.randomUUID().toString());
        postJson("/bookings", unknownProfile, apiKey)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Profile not found"));

        Map<String, Object> unknownOfficer = bookingBody("VIDEO", future);
        unknownOfficer.put("officerId", "OFF-999");
        postJson("/bookings", unknownOfficer, apiKey)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Officer not found"));

        Map<String, Object> unknownApplication = bookingBody("VIDEO", future);
        unknownApplication.put("applicationId", UUID.randomUUID().toString());
        postJson("/bookings", unknownApplication, apiKey)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Application not found"));
    }

    @Test
    void bookingWithoutKeyReturns401() throws Exception {
        postJson("/bookings", bookingBody("VIDEO", Instant.now().plus(1, ChronoUnit.DAYS)), null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void feedbackIsRecordedForValidRatingEdges() throws Exception {
        for (int rating : new int[] {1, 5}) {
            Map<String, Object> body = feedbackBody("CONSULTATION", rating);
            postJson("/feedback", body, apiKey)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.feedbackId").isNotEmpty())
                    .andExpect(jsonPath("$.profileId").value(profileId))
                    .andExpect(jsonPath("$.targetType").value("CONSULTATION"))
                    .andExpect(jsonPath("$.rating").value(rating))
                    .andExpect(jsonPath("$.comment").value("Officer was very helpful."))
                    .andExpect(jsonPath("$.createdAt").isNotEmpty());
        }
        postJson("/feedback", feedbackBody("AI_GUIDANCE", 3), apiKey)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.targetType").value("AI_GUIDANCE"));
    }

    @Test
    void invalidFeedbackReturns400Or404() throws Exception {
        for (int rating : new int[] {0, 6}) {
            postJson("/feedback", feedbackBody("CONSULTATION", rating), apiKey)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("rating must be between 1 and 5"));
        }
        Map<String, Object> noTarget = feedbackBody("CONSULTATION", 4);
        noTarget.remove("targetId");
        postJson("/feedback", noTarget, apiKey)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("targetId is mandatory"));
        postJson("/feedback", feedbackBody("OTHER", 4), apiKey)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed request body"));

        Map<String, Object> unknownProfile = feedbackBody("CONSULTATION", 4);
        unknownProfile.put("profileId", UUID.randomUUID().toString());
        postJson("/feedback", unknownProfile, apiKey)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Profile not found"));

        postJson("/feedback", feedbackBody("CONSULTATION", 4), null)
                .andExpect(status().isUnauthorized());
    }

    private Map<String, Object> feedbackBody(String targetType, int rating) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("profileId", profileId);
        body.put("targetType", targetType);
        body.put("targetId", UUID.randomUUID().toString());
        body.put("rating", rating);
        body.put("comment", "Officer was very helpful.");
        return body;
    }
}

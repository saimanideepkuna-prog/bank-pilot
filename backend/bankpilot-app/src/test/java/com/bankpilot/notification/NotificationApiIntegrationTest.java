package com.bankpilot.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.bankpilot.notification.service.StatusProgressionJob;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

/** One journey over all four notification and status endpoints, including the progression job. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "bankpilot.status-progression.step-delay-seconds=0",
        "spring.datasource.url=jdbc:h2:mem:kan7journey;DB_CLOSE_DELAY=-1"})
class NotificationApiIntegrationTest {

    private static final String PASSWORD = "Integ@Pass-9876";

    @Autowired
    private TestRestTemplate rest;
    @Autowired
    private StatusProgressionJob progressionJob;

    private String apiKey;
    private String profileId;

    private ResponseEntity<JsonNode> json(HttpMethod method, String path, Object body, String key) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (key != null) {
            headers.set("x-api-key", key);
        }
        return rest.exchange(path, method, new HttpEntity<>(body, headers), JsonNode.class);
    }

    private ResponseEntity<JsonNode> call(HttpMethod method, String path, Object body) {
        return json(method, path, body, apiKey);
    }

    private ResponseEntity<JsonNode> upload(String applicationId, String documentType, String fileName) {
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("documentType", documentType);
        parts.add("file", new ByteArrayResource("content".getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return fileName;
            }
        });
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.set("x-api-key", apiKey);
        return rest.exchange("/loan-applications/" + applicationId + "/documents", HttpMethod.POST,
                new HttpEntity<>(parts, headers), JsonNode.class);
    }

    private static List<String> texts(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(node -> values.add(node.asText()));
        return values;
    }

    private static void assertError(ResponseEntity<JsonNode> response, HttpStatus status, String code,
            String message) {
        assertThat(response.getStatusCode()).isEqualTo(status);
        assertThat(response.getBody().get("code").asText()).isEqualTo(code);
        assertThat(response.getBody().get("message").asText()).isEqualTo(message);
    }

    private List<JsonNode> notifications(String query) {
        ResponseEntity<JsonNode> response = call(HttpMethod.GET,
                "/profiles/" + profileId + "/notifications" + query, null);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<JsonNode> items = new ArrayList<>();
        response.getBody().forEach(items::add);
        return items;
    }

    @Test
    void notificationsStatusAndPriorityJourneyFromDraftToDisbursed() {
        // sign up and create an application
        Map<String, Object> signUp = new LinkedHashMap<>();
        signUp.put("userType", "CUSTOMER");
        signUp.put("name", "Notification Customer");
        signUp.put("email", "notif-" + UUID.randomUUID() + "@example.com");
        signUp.put("phone", "+910000000002");
        signUp.put("username", "notif-" + UUID.randomUUID());
        signUp.put("password", PASSWORD);
        ResponseEntity<JsonNode> registered = json(HttpMethod.POST, "/auth/signup", signUp, null);
        assertThat(registered.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        apiKey = registered.getBody().get("apiKey").asText();
        profileId = registered.getBody().get("profileId").asText();

        Map<String, Object> create = new LinkedHashMap<>();
        create.put("profileId", profileId);
        create.put("productId", "PL-001");
        create.put("requestedAmount", 100000);
        create.put("tenureMonths", 24);
        create.put("purpose", "Medical");
        String applicationId = call(HttpMethod.POST, "/loan-applications", create).getBody()
                .get("applicationId").asText();
        String statusPath = "/loan-applications/" + applicationId + "/status";
        String priorityPath = "/loan-applications/" + applicationId + "/priority";

        // DRAFT status: nothing uploaded yet
        JsonNode draft = call(HttpMethod.GET, statusPath, null).getBody();
        assertThat(draft.get("applicationId").asText()).isEqualTo(applicationId);
        assertThat(draft.get("status").asText()).isEqualTo("DRAFT");
        assertThat(draft.get("priority").asText()).isEqualTo("NORMAL");
        assertThat(draft.get("documents")).isEmpty();
        assertThat(texts(draft.get("pendingItems"))).containsExactly("Upload ID_PROOF", "Upload ADDRESS_PROOF",
                "Upload SALARY_SLIP", "Upload BANK_STATEMENT");
        assertThat(draft.get("nextStep").asText()).isEqualTo("Upload the pending document so the officer can proceed.");
        assertThat(draft.get("updatedAt").asText()).isNotBlank();

        // a mismatching salary slip needs review and asks for the three missing documents
        assertThat(upload(applicationId, "SALARY_SLIP", "salary-mismatch.pdf").getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        JsonNode review = call(HttpMethod.GET, statusPath, null).getBody();
        assertThat(review.get("documents")).hasSize(1);
        JsonNode slip = review.get("documents").get(0);
        assertThat(slip.get("documentType").asText()).isEqualTo("SALARY_SLIP");
        assertThat(slip.get("validationStatus").asText()).isEqualTo("NEEDS_REVIEW");
        assertThat(texts(slip.get("issues"))).containsExactly(
                "Income on payslip (85000) does not match bank statement credits (62000).");
        assertThat(texts(review.get("pendingItems"))).containsExactly("Upload ID_PROOF", "Upload ADDRESS_PROOF",
                "Upload BANK_STATEMENT");

        assertThat(upload(applicationId, "ID_PROOF", "id.pdf").getStatusCode()).isEqualTo(HttpStatus.CREATED);
        List<JsonNode> requests = notifications("?type=DOCUMENT_REQUEST");
        assertThat(requests).hasSize(3);
        requests.forEach(request -> {
            assertThat(request.get("applicationId").asText()).isEqualTo(applicationId);
            assertThat(request.get("read").asBoolean()).isFalse();
        });

        // remaining uploads and submit
        assertThat(upload(applicationId, "ADDRESS_PROOF", "address.pdf").getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(upload(applicationId, "BANK_STATEMENT", "bank.pdf").getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(notifications("?type=DOCUMENT_REQUEST")).hasSize(3);
        assertThat(call(HttpMethod.POST, "/loan-applications/" + applicationId + "/submit", null).getBody()
                .get("status").asText()).isEqualTo("SUBMITTED");
        JsonNode submitted = call(HttpMethod.GET, statusPath, null).getBody();
        assertThat(submitted.get("status").asText()).isEqualTo("SUBMITTED");
        assertThat(submitted.get("pendingItems")).isEmpty();
        assertThat(notifications("?type=STATUS_UPDATE")).hasSize(1);

        // priority: bad deadline, urgent, repeat, normal
        Map<String, Object> urgent = new LinkedHashMap<>();
        urgent.put("priority", "URGENT");
        urgent.put("reason", "Medical emergency");
        urgent.put("deadline", LocalDate.now().minusDays(1).toString());
        assertError(call(HttpMethod.PUT, priorityPath, urgent), HttpStatus.BAD_REQUEST, "BAD_REQUEST",
                "deadline must be a future date");
        urgent.put("deadline", LocalDate.now().plusDays(5).toString());
        JsonNode flagged = call(HttpMethod.PUT, priorityPath, urgent).getBody();
        assertThat(flagged.get("priority").asText()).isEqualTo("URGENT");
        assertThat(flagged.get("deadline").asText()).isEqualTo(urgent.get("deadline"));
        assertThat(texts(flagged.get("alternativeSuggestions"))).containsExactly(
                "Pre-approved top-up of 100000 on your existing loan", "Overdraft facility up to 50000");
        assertThat(call(HttpMethod.GET, statusPath, null).getBody().get("priority").asText()).isEqualTo("URGENT");
        assertThat(call(HttpMethod.PUT, priorityPath, urgent).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(notifications("?type=URGENT_ALERT")).hasSize(1);
        JsonNode normal = call(HttpMethod.PUT, priorityPath, Map.of("priority", "NORMAL")).getBody();
        assertThat(normal.get("priority").asText()).isEqualTo("NORMAL");
        assertThat(normal.get("alternativeSuggestions")).isEmpty();

        assertError(call(HttpMethod.PUT, priorityPath, Map.of("reason", "x")), HttpStatus.BAD_REQUEST,
                "BAD_REQUEST", "priority is mandatory");
        assertError(call(HttpMethod.PUT, priorityPath, "{\"priority\": \"HIGH\"}"), HttpStatus.BAD_REQUEST,
                "BAD_REQUEST", "Malformed request body");
        String unknown = UUID.randomUUID().toString();
        assertError(call(HttpMethod.GET, "/loan-applications/" + unknown + "/status", null), HttpStatus.NOT_FOUND,
                "NOT_FOUND", "Application not found");
        assertError(call(HttpMethod.PUT, "/loan-applications/" + unknown + "/priority",
                Map.of("priority", "URGENT")), HttpStatus.NOT_FOUND, "NOT_FOUND", "Application not found");

        // scheduler-driven progression to DISBURSED
        progressionJob.advanceDueApplications();
        assertThat(call(HttpMethod.GET, statusPath, null).getBody().get("status").asText())
                .isEqualTo("UNDER_REVIEW");
        progressionJob.advanceDueApplications();
        progressionJob.advanceDueApplications();
        assertThat(call(HttpMethod.GET, statusPath, null).getBody().get("status").asText()).isEqualTo("DISBURSED");
        progressionJob.advanceDueApplications();
        assertThat(call(HttpMethod.GET, statusPath, null).getBody().get("status").asText()).isEqualTo("DISBURSED");

        JsonNode linked = call(HttpMethod.GET, "/profiles/" + profileId + "/linked-products", null).getBody();
        assertThat(linked).hasSize(1);
        assertThat(linked.get(0).get("productType").asText()).isEqualTo("LOAN");
        assertThat(linked.get(0).get("applicationId").asText()).isEqualTo(applicationId);

        // notifications: 4 status updates, newest first, filters, mark read
        List<JsonNode> statusUpdates = notifications("?type=STATUS_UPDATE");
        assertThat(statusUpdates).hasSize(4);
        assertThat(statusUpdates.get(0).get("message").asText()).isEqualTo("Your application status is now DISBURSED.");
        assertThat(statusUpdates.get(3).get("message").asText()).isEqualTo("Your application status is now SUBMITTED.");
        List<JsonNode> all = notifications("");
        assertThat(all).hasSize(8);
        assertThat(all.get(0).get("type").asText()).isEqualTo("STATUS_UPDATE");
        assertThat(all.get(0).get("profileId").asText()).isEqualTo(profileId);

        String firstId = all.get(0).get("notificationId").asText();
        for (int i = 0; i < 2; i++) {
            ResponseEntity<JsonNode> read = call(HttpMethod.PUT, "/notifications/" + firstId + "/read", null);
            assertThat(read.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(read.getBody().get("read").asBoolean()).isTrue();
        }
        assertThat(notifications("?unreadOnly=true")).hasSize(7);
        assertThat(notifications("?unreadOnly=true&type=STATUS_UPDATE")).hasSize(3);

        // errors and security
        assertError(call(HttpMethod.PUT, "/notifications/" + unknown + "/read", null), HttpStatus.NOT_FOUND,
                "NOT_FOUND", "Notification not found");
        assertError(call(HttpMethod.GET, "/profiles/" + unknown + "/notifications", null), HttpStatus.NOT_FOUND,
                "NOT_FOUND", "Profile not found");
        assertThat(call(HttpMethod.GET, "/profiles/" + profileId + "/notifications?type=BAD", null)
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(json(HttpMethod.GET, "/profiles/" + profileId + "/notifications", null, null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(json(HttpMethod.GET, statusPath, null, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}

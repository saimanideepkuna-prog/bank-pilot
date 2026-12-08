package com.bankpilot.loan;

import static org.assertj.core.api.Assertions.assertThat;

import com.bankpilot.loan.entity.LoanApplication;
import com.bankpilot.loan.repository.LoanApplicationRepository;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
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

/**
 * Runs the real servlet multipart handling with tiny limits so an over-size upload can be sent without streaming
 * megabytes; the shipped limits (10MB file, 12MB request) are asserted in {@link LoanApplicationApiIntegrationTest}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.servlet.multipart.max-file-size=1KB", "spring.servlet.multipart.max-request-size=2KB"})
class LoanUploadSizeLimitIntegrationTest {

    @Autowired
    private TestRestTemplate rest;
    @Autowired
    private LoanApplicationRepository applicationRepository;

    private String signUpKey() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userType", "CUSTOMER");
        body.put("name", "Size Limit Customer");
        body.put("email", "size-" + UUID.randomUUID() + "@example.com");
        body.put("phone", "+910000000003");
        body.put("username", "size-cust-" + UUID.randomUUID());
        body.put("password", "Integ@Pass-9876");
        return rest.postForEntity("/auth/signup", body, JsonNode.class).getBody().get("apiKey").asText();
    }

    private ResponseEntity<JsonNode> upload(String key, UUID applicationId, int size) {
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("documentType", "ID_PROOF");
        parts.add("file", new ByteArrayResource(new byte[size]) {
            @Override
            public String getFilename() {
                return "scan.pdf";
            }
        });
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.set("x-api-key", key);
        return rest.exchange("/loan-applications/" + applicationId + "/documents", HttpMethod.POST,
                new HttpEntity<>(parts, headers), JsonNode.class);
    }

    private UUID newApplication() {
        LoanApplication application = new LoanApplication();
        application.setProfileId(UUID.randomUUID());
        application.setProductId("PL-001");
        application.setRequestedAmount(new BigDecimal("100000.00"));
        application.setTenureMonths(12);
        application.setCreatedAt(Instant.now());
        return applicationRepository.save(application).getApplicationId();
    }

    @Test
    void aFileOverTheLimitIsRejectedWith413AndTheErrorShape() {
        String key = signUpKey();
        UUID applicationId = newApplication();

        ResponseEntity<JsonNode> response = upload(key, applicationId, 8 * 1024);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(response.getBody().get("code").asText()).isEqualTo("PAYLOAD_TOO_LARGE");
        assertThat(response.getBody().get("message").asText()).isEqualTo("Uploaded file is too large");
    }

    @Test
    void aFileWithinTheLimitIsAccepted() {
        String key = signUpKey();
        UUID applicationId = newApplication();

        ResponseEntity<JsonNode> response = upload(key, applicationId, 512);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody().get("validationStatus").asText()).isEqualTo("PENDING");
    }
}

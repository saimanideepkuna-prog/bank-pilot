package com.bankpilot.loan;

import static org.assertj.core.api.Assertions.assertThat;

import com.bankpilot.loan.dto.LoanApplicationResponse;
import com.bankpilot.loan.entity.ApplicationStatus;
import com.bankpilot.loan.service.LoanApplicationService;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.web.servlet.MultipartProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.unit.DataSize;
import org.springframework.util.MultiValueMap;

/** One journey through the real application: products, analysis, application, documents, submit, disbursal. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ExtendWith(OutputCaptureExtension.class)
class LoanApplicationApiIntegrationTest {

    private static final String PASSWORD = "Integ@Pass-9876";
    private static final String FILE_CONTENT_MARKER = "TOP-SECRET-FILE-CONTENT-7f3a";
    private static final String DESCRIPTION_MARKER = "renovation of the lakeside cottage 91b2";

    @Autowired
    private TestRestTemplate rest;
    @Autowired
    private LoanApplicationService loanApplicationService;
    @Autowired
    private MultipartProperties multipartProperties;

    private String apiKey;
    private String profileId;

    @BeforeEach
    void signUpCustomer() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userType", "CUSTOMER");
        body.put("name", "Loan Journey Customer");
        body.put("email", "loan-" + UUID.randomUUID() + "@example.com");
        body.put("phone", "+910000000001");
        body.put("username", "loan-cust-" + UUID.randomUUID());
        body.put("password", PASSWORD);
        ResponseEntity<JsonNode> signUp = json(HttpMethod.POST, "/auth/signup", body, null);
        assertThat(signUp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        apiKey = signUp.getBody().get("apiKey").asText();
        profileId = signUp.getBody().get("profileId").asText();
    }

    // ---- helpers ----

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

    private ResponseEntity<JsonNode> upload(String applicationId, String documentType, String fileName,
            byte[] content, String key) {
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        if (documentType != null) {
            parts.add("documentType", documentType);
        }
        if (content != null) {
            parts.add("file", new ByteArrayResource(content) {
                @Override
                public String getFilename() {
                    return fileName;
                }
            });
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        if (key != null) {
            headers.set("x-api-key", key);
        }
        return rest.exchange("/loan-applications/" + applicationId + "/documents", HttpMethod.POST,
                new HttpEntity<>(parts, headers), JsonNode.class);
    }

    private ResponseEntity<JsonNode> uploadValid(String applicationId, String documentType) {
        return upload(applicationId, documentType, documentType.toLowerCase() + ".pdf",
                FILE_CONTENT_MARKER.getBytes(StandardCharsets.UTF_8), apiKey);
    }

    private Map<String, Object> createBody(String productId, Object amount) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("profileId", profileId);
        body.put("productId", productId);
        body.put("requestedAmount", amount);
        body.put("tenureMonths", 36);
        body.put("purpose", "Home renovation");
        return body;
    }

    private String createDraft() {
        ResponseEntity<JsonNode> created = call(HttpMethod.POST, "/loan-applications", createBody("PL-001", 800000));
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return created.getBody().get("applicationId").asText();
    }

    private static void assertError(ResponseEntity<JsonNode> response, HttpStatus status, String code) {
        assertThat(response.getStatusCode()).isEqualTo(status);
        assertThat(response.getBody().get("code").asText()).isEqualTo(code);
        assertThat(response.getBody().has("message")).isTrue();
        assertThat(response.getBody().toString()).doesNotContain("Exception", "at com.bankpilot", "trace");
    }

    private static List<String> texts(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(node -> values.add(node.asText()));
        return values;
    }

    // ---- happy path ----

    @Test
    void fullLoanJourneyFromProductsToDisbursalAndLinkedLoan(CapturedOutput output) {
        // 1. products (AC1)
        ResponseEntity<JsonNode> products = call(HttpMethod.GET, "/loan-products", null);
        assertThat(products.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(products.getBody().isArray()).isTrue();
        List<String> categories = new ArrayList<>();
        products.getBody().forEach(product -> categories.add(product.get("category").asText()));
        assertThat(categories).contains("HOME", "PERSONAL", "BUSINESS", "VEHICLE", "EDUCATION");
        JsonNode personal = null;
        for (JsonNode product : products.getBody()) {
            if ("PL-001".equals(product.get("productId").asText())) {
                personal = product;
            }
        }
        assertThat(personal).isNotNull();
        assertThat(personal.get("name").asText()).isEqualTo("BankPilot Personal Loan");
        assertThat(personal.get("minAmount").asDouble()).isEqualTo(50000d);
        assertThat(personal.get("maxAmount").asDouble()).isEqualTo(2000000d);
        assertThat(personal.get("interestRateFrom").asDouble()).isEqualTo(10.5);
        assertThat(personal.get("interestRateTo").asDouble()).isEqualTo(14.5);
        assertThat(personal.get("processingFeePercent").asDouble()).isEqualTo(1.5);
        assertThat(personal.get("prepaymentTerms").asText()).isEqualTo("No charges after 6 months");
        assertThat(personal.get("collateralRequired").asBoolean()).isFalse();
        assertThat(personal.get("minMonthlyIncome").asDouble()).isEqualTo(25000d);
        assertThat(texts(personal.get("requiredDocuments")))
                .containsExactly("ID_PROOF", "ADDRESS_PROOF", "SALARY_SLIP", "BANK_STATEMENT");

        JsonNode homeOnly = call(HttpMethod.GET, "/loan-products?category=HOME", null).getBody();
        assertThat(homeOnly).isNotEmpty();
        homeOnly.forEach(product -> assertThat(product.get("category").asText()).isEqualTo("HOME"));

        // 2. analyze (AC2)
        Map<String, Object> need = new LinkedHashMap<>();
        need.put("profileId", profileId);
        need.put("description", "I need funds for a home renovation, " + DESCRIPTION_MARKER);
        need.put("monthlyIncome", 85000);
        need.put("requestedAmount", 800000);
        ResponseEntity<JsonNode> analysis = call(HttpMethod.POST, "/loan-needs/analyze", need);
        assertThat(analysis.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode analysisBody = analysis.getBody();
        assertThat(analysisBody.get("suggestedCategory").asText()).isEqualTo("PERSONAL");
        assertThat(analysisBody.get("suggestedProduct").get("productId").asText()).isEqualTo("PL-001");
        assertThat(texts(analysisBody.get("requiredDocuments")))
                .containsExactly("ID_PROOF", "ADDRESS_PROOF", "SALARY_SLIP", "BANK_STATEMENT");
        assertThat(analysisBody.get("eligibility").asText()).isEqualTo("LIKELY_ELIGIBLE");
        assertThat(analysisBody.get("estimatedOffer").get("amount").asDouble()).isEqualTo(800000d);
        assertThat(analysisBody.get("estimatedOffer").get("tenureMonths").asInt()).isEqualTo(36);
        assertThat(analysisBody.get("estimatedOffer").get("emi").asDouble()).isPositive();
        assertThat(analysisBody.get("reasons")).isNotEmpty();

        // 3. create (AC3)
        ResponseEntity<JsonNode> created = call(HttpMethod.POST, "/loan-applications",
                createBody(analysisBody.get("suggestedProduct").get("productId").asText(), 800000));
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode application = created.getBody();
        String applicationId = application.get("applicationId").asText();
        assertThat(UUID.fromString(applicationId)).isNotNull();
        assertThat(application.get("profileId").asText()).isEqualTo(profileId);
        assertThat(application.get("productId").asText()).isEqualTo("PL-001");
        assertThat(application.get("status").asText()).isEqualTo("DRAFT");
        assertThat(application.get("loanAccountNumber").isNull()).isTrue();
        assertThat(application.get("purpose").asText()).isEqualTo("Home renovation");
        assertThat(application.get("tenureMonths").asInt()).isEqualTo(36);
        assertThat(texts(application.get("requiredDocuments")))
                .containsExactly("ID_PROOF", "ADDRESS_PROOF", "SALARY_SLIP", "BANK_STATEMENT");
        assertThat(application.get("createdAt").asText()).isNotBlank();

        // 4. submit before any document (AC7)
        ResponseEntity<JsonNode> early = call(HttpMethod.POST, "/loan-applications/" + applicationId + "/submit",
                null);
        assertError(early, HttpStatus.CONFLICT, "DOCUMENTS_MISSING");
        assertThat(early.getBody().get("message").asText())
                .isEqualTo("Missing documents - ID_PROOF, ADDRESS_PROOF, SALARY_SLIP, BANK_STATEMENT");

        // 5. upload three documents (AC5)
        for (String type : List.of("ID_PROOF", "SALARY_SLIP", "BANK_STATEMENT")) {
            ResponseEntity<JsonNode> uploaded = uploadValid(applicationId, type);
            assertThat(uploaded.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(uploaded.getBody().get("applicationId").asText()).isEqualTo(applicationId);
            assertThat(uploaded.getBody().get("documentType").asText()).isEqualTo(type);
            assertThat(uploaded.getBody().get("fileName").asText()).isEqualTo(type.toLowerCase() + ".pdf");
            assertThat(uploaded.getBody().get("validationStatus").asText()).isEqualTo("PENDING");
            assertThat(UUID.fromString(uploaded.getBody().get("documentId").asText())).isNotNull();
            assertThat(uploaded.getBody().get("uploadedAt").asText()).isNotBlank();
        }

        // 6. one document still missing (AC7)
        ResponseEntity<JsonNode> partial = call(HttpMethod.POST, "/loan-applications/" + applicationId + "/submit",
                null);
        assertError(partial, HttpStatus.CONFLICT, "DOCUMENTS_MISSING");
        assertThat(partial.getBody().get("message").asText()).isEqualTo("Missing documents - ADDRESS_PROOF");

        // 7. last document then submit (AC6)
        assertThat(uploadValid(applicationId, "ADDRESS_PROOF").getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ResponseEntity<JsonNode> submitted = call(HttpMethod.POST,
                "/loan-applications/" + applicationId + "/submit", null);
        assertThat(submitted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(submitted.getBody().get("status").asText()).isEqualTo("SUBMITTED");
        assertThat(submitted.getBody().get("applicationId").asText()).isEqualTo(applicationId);

        // 8. submitting again is a conflict (AC7)
        ResponseEntity<JsonNode> again = call(HttpMethod.POST, "/loan-applications/" + applicationId + "/submit",
                null);
        assertError(again, HttpStatus.CONFLICT, "APPLICATION_NOT_DRAFT");
        assertThat(again.getBody().get("message").asText()).isEqualTo("Application is not in DRAFT");

        // 9. nothing is linked before disbursal
        JsonNode before = call(HttpMethod.GET, "/profiles/" + profileId + "/linked-products?productType=LOAN",
                null).getBody();
        assertThat(before).isEmpty();

        // 10. disbursal through the service-level hook (AC8)
        UUID id = UUID.fromString(applicationId);
        assertThat(loanApplicationService.advanceStatus(id).status()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
        assertThat(loanApplicationService.advanceStatus(id).status()).isEqualTo(ApplicationStatus.APPROVED);
        LoanApplicationResponse disbursed = loanApplicationService.advanceStatus(id);
        assertThat(disbursed.status()).isEqualTo(ApplicationStatus.DISBURSED);
        assertThat(disbursed.loanAccountNumber()).matches("LN-\\d{4}-\\d{6}");

        JsonNode linked = call(HttpMethod.GET, "/profiles/" + profileId + "/linked-products", null).getBody();
        assertThat(linked).hasSize(1);
        assertThat(linked.get(0).get("productType").asText()).isEqualTo("LOAN");
        assertThat(linked.get(0).get("applicationId").asText()).isEqualTo(applicationId);
        assertThat(linked.get(0).get("productNumber").asText()).isEqualTo(disbursed.loanAccountNumber());
        assertThat(linked.get(0).get("profileId").asText()).isEqualTo(profileId);
        assertThat(linked.get(0).get("status").asText()).isEqualTo("ACTIVE");
        JsonNode loansOnly = call(HttpMethod.GET, "/profiles/" + profileId + "/linked-products?productType=LOAN",
                null).getBody();
        assertThat(loansOnly).hasSize(1);
        assertThat(call(HttpMethod.GET, "/profiles/" + profileId + "/linked-products?productType=ACCOUNT", null)
                .getBody()).isEmpty();

        // 11. a disbursed application cannot move or be submitted again
        assertError(call(HttpMethod.POST, "/loan-applications/" + applicationId + "/submit", null),
                HttpStatus.CONFLICT, "APPLICATION_NOT_DRAFT");

        // no file content, free text description or stack trace in the logs
        assertThat(output.getAll()).doesNotContain(FILE_CONTENT_MARKER, DESCRIPTION_MARKER);
    }

    @Test
    void uploadingTheSameTypeTwiceAndExtraTypesAreAllowed() {
        String applicationId = createDraft();

        assertThat(uploadValid(applicationId, "ID_PROOF").getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(uploadValid(applicationId, "ID_PROOF").getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(uploadValid(applicationId, "OTHER").getStatusCode()).isEqualTo(HttpStatus.CREATED);
        // OTHER is not required, so it does not complete the application.
        ResponseEntity<JsonNode> submit = call(HttpMethod.POST, "/loan-applications/" + applicationId + "/submit",
                null);
        assertThat(submit.getBody().get("message").asText())
                .isEqualTo("Missing documents - ADDRESS_PROOF, SALARY_SLIP, BANK_STATEMENT");
    }

    @Test
    void sanitizedFileNameIsReturnedForAPathTraversalName() {
        String applicationId = createDraft();

        ResponseEntity<JsonNode> uploaded = upload(applicationId, "ID_PROOF", "..\\..\\evil.pdf", new byte[] {1, 2},
                apiKey);

        assertThat(uploaded.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(uploaded.getBody().get("fileName").asText()).isEqualTo("evil.pdf");
    }

    // ---- negative paths ----

    @Test
    void everyLoanEndpointRejectsAMissingOrInvalidKey() {
        String applicationId = UUID.randomUUID().toString();
        Map<String, Object> body = createBody("PL-001", 800000);
        for (String key : new String[] {null, "bp_00000000000000000000000000000000"}) {
            assertError(json(HttpMethod.GET, "/loan-products", null, key), HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
            assertError(json(HttpMethod.POST, "/loan-needs/analyze", body, key), HttpStatus.UNAUTHORIZED,
                    "UNAUTHORIZED");
            assertError(json(HttpMethod.POST, "/loan-applications", body, key), HttpStatus.UNAUTHORIZED,
                    "UNAUTHORIZED");
            assertError(json(HttpMethod.POST, "/loan-applications/" + applicationId + "/submit", null, key),
                    HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
            assertError(upload(applicationId, "ID_PROOF", "a.pdf", new byte[] {1}, key), HttpStatus.UNAUTHORIZED,
                    "UNAUTHORIZED");
        }
    }

    @Test
    void createRejectsUnknownProfileUnknownProductAndOutOfRangeAmounts() {
        Map<String, Object> unknownProfile = createBody("PL-001", 800000);
        unknownProfile.put("profileId", UUID.randomUUID().toString());
        ResponseEntity<JsonNode> noProfile = call(HttpMethod.POST, "/loan-applications", unknownProfile);
        assertError(noProfile, HttpStatus.NOT_FOUND, "NOT_FOUND");
        assertThat(noProfile.getBody().get("message").asText()).isEqualTo("Profile not found");

        ResponseEntity<JsonNode> noProduct = call(HttpMethod.POST, "/loan-applications",
                createBody("XX-999", 800000));
        assertError(noProduct, HttpStatus.NOT_FOUND, "NOT_FOUND");
        assertThat(noProduct.getBody().get("message").asText()).isEqualTo("Product not found");

        assertError(call(HttpMethod.POST, "/loan-applications", createBody("PL-001", "49999.99")),
                HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        ResponseEntity<JsonNode> high = call(HttpMethod.POST, "/loan-applications",
                createBody("PL-001", "2000000.01"));
        assertError(high, HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        assertThat(high.getBody().get("message").asText())
                .isEqualTo("requestedAmount must be between 50000 and 2000000");
        assertThat(call(HttpMethod.POST, "/loan-applications", createBody("PL-001", 50000)).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(call(HttpMethod.POST, "/loan-applications", createBody("PL-001", 2000000)).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void validationAndMalformedRequestsAreBadRequests() {
        Map<String, Object> noDescription = new LinkedHashMap<>();
        noDescription.put("profileId", profileId);
        ResponseEntity<JsonNode> missing = call(HttpMethod.POST, "/loan-needs/analyze", noDescription);
        assertError(missing, HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        assertThat(missing.getBody().get("message").asText()).isEqualTo("description is mandatory");

        Map<String, Object> zeroTenure = createBody("PL-001", 800000);
        zeroTenure.put("tenureMonths", 0);
        assertError(call(HttpMethod.POST, "/loan-applications", zeroTenure), HttpStatus.BAD_REQUEST, "BAD_REQUEST");

        assertError(call(HttpMethod.POST, "/loan-applications", "{\"profileId\": "), HttpStatus.BAD_REQUEST,
                "BAD_REQUEST");
        assertError(call(HttpMethod.GET, "/loan-products?category=FOO", null), HttpStatus.BAD_REQUEST,
                "BAD_REQUEST");
        assertError(call(HttpMethod.POST, "/loan-applications/not-a-uuid/submit", null), HttpStatus.BAD_REQUEST,
                "BAD_REQUEST");
    }

    @Test
    void unknownApplicationIsNotFoundForSubmitAndUpload() {
        String unknown = UUID.randomUUID().toString();

        ResponseEntity<JsonNode> submit = call(HttpMethod.POST, "/loan-applications/" + unknown + "/submit", null);
        assertError(submit, HttpStatus.NOT_FOUND, "NOT_FOUND");
        assertThat(submit.getBody().get("message").asText()).isEqualTo("Application not found");
        assertError(uploadValid(unknown, "ID_PROOF"), HttpStatus.NOT_FOUND, "NOT_FOUND");
    }

    @Test
    void uploadRejectsMissingPartsInvalidTypesAndEmptyFiles() {
        String applicationId = createDraft();
        byte[] content = {1, 2, 3};

        ResponseEntity<JsonNode> noFile = upload(applicationId, "ID_PROOF", "a.pdf", null, apiKey);
        assertError(noFile, HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        assertThat(noFile.getBody().get("message").asText()).isEqualTo("file is mandatory");

        ResponseEntity<JsonNode> noType = upload(applicationId, null, "a.pdf", content, apiKey);
        assertError(noType, HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        assertThat(noType.getBody().get("message").asText()).isEqualTo("documentType is mandatory");

        assertError(upload(applicationId, "PASSPORT", "a.pdf", content, apiKey), HttpStatus.BAD_REQUEST,
                "BAD_REQUEST");
        ResponseEntity<JsonNode> empty = upload(applicationId, "ID_PROOF", "a.pdf", new byte[0], apiKey);
        assertError(empty, HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        assertThat(empty.getBody().get("message").asText()).isEqualTo("file is mandatory");
    }

    @Test
    void jsonBodyOnTheUploadEndpointIsRejectedWithTheErrorShape() {
        String applicationId = createDraft();

        ResponseEntity<JsonNode> response = call(HttpMethod.POST,
                "/loan-applications/" + applicationId + "/documents", Map.of("documentType", "ID_PROOF"));

        assertError(response, HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE");
    }

    @Test
    void theConfiguredUploadLimitsAreTenAndTwelveMegabytes() {
        assertThat(multipartProperties.getMaxFileSize()).isEqualTo(DataSize.ofMegabytes(10));
        assertThat(multipartProperties.getMaxRequestSize()).isEqualTo(DataSize.ofMegabytes(12));
    }
}

package com.bankpilot.profile;

import static org.assertj.core.api.Assertions.assertThat;

import com.bankpilot.profile.service.ProfileService;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ExtendWith(OutputCaptureExtension.class)
class ProfileApiIntegrationTest {

    private static final String PASSWORD = "Integ@Pass-9876";

    @Autowired
    private TestRestTemplate rest;
    @Autowired
    private ProfileService profileService;

    private String apiKey;
    private String signUpProfileId;

    @BeforeEach
    void signUpCustomer() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userType", "CUSTOMER");
        body.put("name", "Journey Customer");
        body.put("email", "signup-" + UUID.randomUUID() + "@example.com");
        body.put("phone", "+910000000000");
        body.put("username", "cust-" + UUID.randomUUID());
        body.put("password", PASSWORD);
        ResponseEntity<JsonNode> signUp = exchange(HttpMethod.POST, "/auth/signup", body, null);
        assertThat(signUp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        apiKey = signUp.getBody().get("apiKey").asText();
        signUpProfileId = signUp.getBody().get("profileId").asText();
    }

    private ResponseEntity<JsonNode> exchange(HttpMethod method, String path, Object body, String key) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (key != null) {
            headers.set("x-api-key", key);
        }
        return rest.exchange(path, method, new HttpEntity<>(body, headers), JsonNode.class);
    }

    private ResponseEntity<JsonNode> call(HttpMethod method, String path, Object body) {
        return exchange(method, path, body, apiKey);
    }

    private static Map<String, Object> profileBody(String email, String phone) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("profileType", "JOINT");
        body.put("name", "Priya and Rahul");
        body.put("email", email);
        body.put("phone", phone);
        return body;
    }

    private static Map<String, Object> linkBody(String type, String number) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("productType", type);
        body.put("productNumber", number);
        return body;
    }

    private String createProfile() {
        ResponseEntity<JsonNode> created = call(HttpMethod.POST, "/profiles",
                profileBody("p-" + UUID.randomUUID() + "@example.com", "+911111111111"));
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return created.getBody().get("profileId").asText();
    }

    private static void assertError(ResponseEntity<JsonNode> response, HttpStatus status, String code) {
        assertThat(response.getStatusCode()).isEqualTo(status);
        assertThat(response.getBody().get("code").asText()).isEqualTo(code);
    }

    // ---- happy path ----

    @Test
    void fullProfileJourneyCreateGetLinkListFilterAndEmptyList(CapturedOutput output) {
        String email = "journey-" + UUID.randomUUID() + "@example.com";
        String phone = "+91" + (long) (Math.random() * 9_000_000_000L + 1_000_000_000L);

        ResponseEntity<JsonNode> created = call(HttpMethod.POST, "/profiles", profileBody(email, phone));

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode profile = created.getBody();
        String profileId = profile.get("profileId").asText();
        assertThat(UUID.fromString(profileId)).isNotNull();
        assertThat(profile.get("profileType").asText()).isEqualTo("JOINT");
        assertThat(profile.get("name").asText()).isEqualTo("Priya and Rahul");
        assertThat(profile.get("email").asText()).isEqualTo(email);
        assertThat(profile.get("phone").asText()).isEqualTo(phone);
        assertThat(profile.get("tier").asText()).isEqualTo("STANDARD");
        assertThat(Instant.parse(profile.get("createdAt").asText())).isBeforeOrEqualTo(Instant.now());

        ResponseEntity<JsonNode> fetched = call(HttpMethod.GET, "/profiles/" + profileId, null);
        assertThat(fetched.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(fetched.getBody()).isEqualTo(profile);

        ResponseEntity<JsonNode> account = call(HttpMethod.POST, "/profiles/" + profileId + "/linked-products",
                linkBody("ACCOUNT", "AC-0001"));
        ResponseEntity<JsonNode> duplicate = call(HttpMethod.POST, "/profiles/" + profileId + "/linked-products",
                linkBody("ACCOUNT", "AC-0001"));
        ResponseEntity<JsonNode> card = call(HttpMethod.POST, "/profiles/" + profileId + "/linked-products",
                linkBody("CARD", "CD-0001"));
        for (ResponseEntity<JsonNode> link : List.of(account, duplicate, card)) {
            assertThat(link.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            JsonNode body = link.getBody();
            assertThat(body.get("profileId").asText()).isEqualTo(profileId);
            assertThat(body.get("status").asText()).isEqualTo("ACTIVE");
            assertThat(body.get("balance").asDouble()).isZero();
            assertThat(body.get("currency").asText()).isEqualTo("INR");
            assertThat(body.get("applicationId").isNull()).isTrue();
            assertThat(UUID.fromString(body.get("linkId").asText())).isNotNull();
        }
        assertThat(duplicate.getBody().get("linkId").asText()).isNotEqualTo(account.getBody().get("linkId").asText());

        JsonNode all = call(HttpMethod.GET, "/profiles/" + profileId + "/linked-products", null).getBody();
        assertThat(all.isArray()).isTrue();
        assertThat(all).hasSize(3);
        assertThat(all.get(0).get("linkId").asText()).isEqualTo(account.getBody().get("linkId").asText());
        assertThat(all.get(2).get("productNumber").asText()).isEqualTo("CD-0001");

        JsonNode accountsOnly = call(HttpMethod.GET,
                "/profiles/" + profileId + "/linked-products?productType=ACCOUNT", null).getBody();
        assertThat(accountsOnly).hasSize(2);
        accountsOnly.forEach(item -> assertThat(item.get("productType").asText()).isEqualTo("ACCOUNT"));
        JsonNode loansOnly = call(HttpMethod.GET, "/profiles/" + profileId + "/linked-products?productType=LOAN",
                null).getBody();
        assertThat(loansOnly.isArray()).isTrue();
        assertThat(loansOnly).isEmpty();

        String emptyProfileId = createProfile();
        ResponseEntity<JsonNode> empty = call(HttpMethod.GET, "/profiles/" + emptyProfileId + "/linked-products",
                null);
        assertThat(empty.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(empty.getBody().isArray()).isTrue();
        assertThat(empty.getBody()).isEmpty();

        assertThat(output.getAll()).doesNotContain(email, phone);
    }

    @Test
    void disbursedLoanHookLinkIsVisibleInListAndFilterWithApplicationId() {
        String profileId = createProfile();
        UUID applicationId = UUID.randomUUID();
        call(HttpMethod.POST, "/profiles/" + profileId + "/linked-products", linkBody("ACCOUNT", "AC-9"));

        profileService.linkDisbursedLoan(UUID.fromString(profileId), applicationId, "LN-2024-000456");

        JsonNode all = call(HttpMethod.GET, "/profiles/" + profileId + "/linked-products", null).getBody();
        assertThat(all).hasSize(2);
        JsonNode loan = all.get(1);
        assertThat(loan.get("productType").asText()).isEqualTo("LOAN");
        assertThat(loan.get("applicationId").asText()).isEqualTo(applicationId.toString());
        assertThat(loan.get("productNumber").asText()).isEqualTo("LN-2024-000456");
        assertThat(loan.get("status").asText()).isEqualTo("ACTIVE");
        assertThat(loan.get("currency").asText()).isEqualTo("INR");
        assertThat(all.get(0).get("applicationId").isNull()).isTrue();

        JsonNode loans = call(HttpMethod.GET, "/profiles/" + profileId + "/linked-products?productType=LOAN", null)
                .getBody();
        assertThat(loans).hasSize(1);
        assertThat(loans.get(0).get("applicationId").asText()).isEqualTo(applicationId.toString());
    }

    @Test
    void customerSignUpProfileIsRetrievableThroughTheProfileApi() {
        ResponseEntity<JsonNode> response = call(HttpMethod.GET, "/profiles/" + signUpProfileId, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("profileId").asText()).isEqualTo(signUpProfileId);
        assertThat(response.getBody().get("profileType").asText()).isEqualTo("INDIVIDUAL");
        assertThat(response.getBody().get("tier").asText()).isEqualTo("STANDARD");
        assertThat(response.getBody().get("name").asText()).isEqualTo("Journey Customer");
    }

    // ---- negative paths ----

    @Test
    void allFourEndpointsRejectMissingAndInvalidKeysWith401() {
        String id = UUID.randomUUID().toString();
        Map<String, Object> profile = profileBody("a@example.com", "1");
        Map<String, Object> link = linkBody("ACCOUNT", "AC-1");

        for (String key : new String[] {null, "bp_00000000000000000000000000000000"}) {
            assertUnauthorized(exchange(HttpMethod.POST, "/profiles", profile, key));
            assertUnauthorized(exchange(HttpMethod.GET, "/profiles/" + id, null, key));
            assertUnauthorized(exchange(HttpMethod.GET, "/profiles/" + id + "/linked-products", null, key));
            assertUnauthorized(exchange(HttpMethod.POST, "/profiles/" + id + "/linked-products", link, key));
        }
    }

    private static void assertUnauthorized(ResponseEntity<JsonNode> response) {
        assertError(response, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
        assertThat(response.getBody().get("message").asText()).isEqualTo("Missing or invalid API key");
    }

    @Test
    void unknownProfileReturns404ForGetListAndLink() {
        String unknown = UUID.randomUUID().toString();

        ResponseEntity<JsonNode> get = call(HttpMethod.GET, "/profiles/" + unknown, null);
        ResponseEntity<JsonNode> list = call(HttpMethod.GET, "/profiles/" + unknown + "/linked-products", null);
        ResponseEntity<JsonNode> link = call(HttpMethod.POST, "/profiles/" + unknown + "/linked-products",
                linkBody("ACCOUNT", "AC-1"));

        for (ResponseEntity<JsonNode> response : List.of(get, list, link)) {
            assertError(response, HttpStatus.NOT_FOUND, "NOT_FOUND");
            assertThat(response.getBody().get("message").asText()).isEqualTo("Profile not found");
        }
    }

    @Test
    void nonUuidProfileIdReturns400() {
        assertError(call(HttpMethod.GET, "/profiles/not-a-uuid", null), HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        assertError(call(HttpMethod.GET, "/profiles/not-a-uuid/linked-products", null), HttpStatus.BAD_REQUEST,
                "BAD_REQUEST");
        assertError(call(HttpMethod.POST, "/profiles/not-a-uuid/linked-products", linkBody("ACCOUNT", "AC-1")),
                HttpStatus.BAD_REQUEST, "BAD_REQUEST");
    }

    @Test
    void invalidEnumsInBodyAndQueryReturn400() {
        String profileId = createProfile();
        Map<String, Object> badProfileType = profileBody("a@example.com", "1");
        badProfileType.put("profileType", "CORPORATE");

        assertError(call(HttpMethod.POST, "/profiles", badProfileType), HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        assertError(call(HttpMethod.POST, "/profiles/" + profileId + "/linked-products",
                linkBody("MORTGAGE", "X-1")), HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        ResponseEntity<JsonNode> badQuery = call(HttpMethod.GET,
                "/profiles/" + profileId + "/linked-products?productType=FOO", null);
        assertError(badQuery, HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        assertThat(badQuery.getBody().get("message").asText()).isEqualTo("productType is invalid");
    }

    @Test
    void missingFieldsInvalidEmailAndOversizeValuesReturn400() {
        String profileId = createProfile();
        Map<String, Object> noName = profileBody("a@example.com", "1");
        noName.remove("name");
        Map<String, Object> badEmail = profileBody("nope", "1");
        Map<String, Object> longPhone = profileBody("a@example.com", "9".repeat(256));
        Map<String, Object> noNumber = linkBody("ACCOUNT", "AC-1");
        noNumber.remove("productNumber");

        ResponseEntity<JsonNode> missingName = call(HttpMethod.POST, "/profiles", noName);
        assertError(missingName, HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        assertThat(missingName.getBody().get("message").asText()).isEqualTo("name is mandatory");
        assertError(call(HttpMethod.POST, "/profiles", badEmail), HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        assertError(call(HttpMethod.POST, "/profiles", longPhone), HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        assertError(call(HttpMethod.POST, "/profiles/" + profileId + "/linked-products", noNumber),
                HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        assertError(call(HttpMethod.POST, "/profiles/" + profileId + "/linked-products",
                linkBody("ACCOUNT", "x".repeat(256))), HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        assertThat(call(HttpMethod.POST, "/profiles/" + profileId + "/linked-products",
                linkBody("ACCOUNT", "x".repeat(255))).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void invalidLinkBodyForUnknownProfileReturns400BeforeLookup() {
        Map<String, Object> noType = linkBody("ACCOUNT", "AC-1");
        noType.remove("productType");

        assertError(call(HttpMethod.POST, "/profiles/" + UUID.randomUUID() + "/linked-products", noType),
                HttpStatus.BAD_REQUEST, "BAD_REQUEST");
    }

    @Test
    void malformedJsonReturns400OnBothPostEndpoints() {
        String profileId = createProfile();

        ResponseEntity<JsonNode> createProfile = call(HttpMethod.POST, "/profiles", "{not json");
        ResponseEntity<JsonNode> link = call(HttpMethod.POST, "/profiles/" + profileId + "/linked-products", "[");

        for (ResponseEntity<JsonNode> response : List.of(createProfile, link)) {
            assertError(response, HttpStatus.BAD_REQUEST, "BAD_REQUEST");
            assertThat(response.getBody().get("message").asText()).isEqualTo("Malformed request body");
        }
    }
}

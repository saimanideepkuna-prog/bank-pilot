package com.bankpilot.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.bankpilot.auth.entity.User;
import com.bankpilot.auth.repository.UserRepository;
import com.bankpilot.auth.security.ApiKeyHasher;
import com.bankpilot.profile.repository.ProfileRepository;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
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
class AuthApiIntegrationTest {

    private static final String PASSWORD = "Integ@Pass-9876";

    @Autowired
    private TestRestTemplate rest;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ProfileRepository profileRepository;
    @Autowired
    private ApiKeyHasher apiKeyHasher;

    private static String uniqueUsername(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    private static Map<String, Object> signUpBody(String userType, String username, String employeeId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userType", userType);
        body.put("name", "Integration User");
        body.put("email", "integration@example.com");
        body.put("phone", "+919876543210");
        body.put("username", username);
        body.put("password", PASSWORD);
        if (employeeId != null) {
            body.put("employeeId", employeeId);
        }
        return body;
    }

    private ResponseEntity<JsonNode> exchange(HttpMethod method, String path, Object body, String apiKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (apiKey != null) {
            headers.set("x-api-key", apiKey);
        }
        return rest.exchange(path, method, new HttpEntity<>(body, headers), JsonNode.class);
    }

    private ResponseEntity<JsonNode> signUp(Map<String, Object> body) {
        return exchange(HttpMethod.POST, "/auth/signup", body, null);
    }

    private ResponseEntity<JsonNode> login(String username, String password) {
        return exchange(HttpMethod.POST, "/auth/login", Map.of("username", username, "password", password), null);
    }

    private ResponseEntity<JsonNode> me(String apiKey) {
        return exchange(HttpMethod.GET, "/auth/me", null, apiKey);
    }

    @Test
    void customerJourneySignUpThenMeCreatesProfileAndStoresOnlyHashes() {
        String username = uniqueUsername("cust");

        ResponseEntity<JsonNode> signUp = signUp(signUpBody("CUSTOMER", username, null));

        assertThat(signUp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode body = signUp.getBody();
        assertThat(body.get("userType").asText()).isEqualTo("CUSTOMER");
        assertThat(body.get("username").asText()).isEqualTo(username);
        String apiKey = body.get("apiKey").asText();
        assertThat(apiKey).matches("^bp_[0-9a-f]{32}$");
        assertThat(body.get("profileId").isNull()).isFalse();
        assertThat(body.has("password")).isFalse();

        ResponseEntity<JsonNode> me = me(apiKey);
        assertThat(me.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(me.getBody().get("userType").asText()).isEqualTo("CUSTOMER");
        assertThat(me.getBody().get("profileId").asText()).isEqualTo(body.get("profileId").asText());
        assertThat(me.getBody().get("employeeId").isNull()).isTrue();

        User stored = userRepository.findByUsername(username).orElseThrow();
        assertThat(profileRepository.findById(stored.getProfileId())).isPresent();
        assertThat(stored.getApiKeyHash()).isEqualTo(apiKeyHasher.hash(apiKey)).isNotEqualTo(apiKey);
        assertThat(stored.getPasswordHash()).startsWith("$2").isNotEqualTo(PASSWORD);
    }

    @Test
    void employeeSignUpHasNullProfileIdAndEmployeeIdIsReturnedByMe() {
        ResponseEntity<JsonNode> signUp = signUp(signUpBody("BANK_EMPLOYEE", uniqueUsername("emp"), "EMP-1001"));

        assertThat(signUp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(signUp.getBody().get("profileId").isNull()).isTrue();

        JsonNode me = me(signUp.getBody().get("apiKey").asText()).getBody();
        assertThat(me.get("userType").asText()).isEqualTo("BANK_EMPLOYEE");
        assertThat(me.get("employeeId").asText()).isEqualTo("EMP-1001");
        assertThat(me.get("profileId").isNull()).isTrue();
    }

    @Test
    void employeeSignUpWithoutEmployeeIdReturns400() {
        ResponseEntity<JsonNode> response = signUp(signUpBody("BANK_EMPLOYEE", uniqueUsername("emp"), null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("code").asText()).isEqualTo("BAD_REQUEST");
        assertThat(response.getBody().get("message").asText()).isEqualTo("employeeId is required for BANK_EMPLOYEE");
    }

    @Test
    void loginIssuesNewKeyAndInvalidatesThePreviousOne() {
        String username = uniqueUsername("cust");
        String oldKey = signUp(signUpBody("CUSTOMER", username, null)).getBody().get("apiKey").asText();

        ResponseEntity<JsonNode> login = login(username, PASSWORD);

        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        String newKey = login.getBody().get("apiKey").asText();
        assertThat(newKey).isNotEqualTo(oldKey);
        ResponseEntity<JsonNode> oldKeyResponse = me(oldKey);
        assertThat(oldKeyResponse.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(oldKeyResponse.getBody().get("code").asText()).isEqualTo("UNAUTHORIZED");
        assertThat(me(newKey).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void duplicateUsernameReturns409ButDifferentCaseIsAccepted() {
        String username = uniqueUsername("dup");
        assertThat(signUp(signUpBody("CUSTOMER", username, null)).getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<JsonNode> duplicate = signUp(signUpBody("CUSTOMER", username, null));
        ResponseEntity<JsonNode> otherCase = signUp(signUpBody("CUSTOMER", username.toUpperCase(), null));

        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(duplicate.getBody().get("code").asText()).isEqualTo("USERNAME_TAKEN");
        assertThat(otherCase.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void wrongPasswordAndUnknownUserBothReturnInvalidCredentials() {
        String username = uniqueUsername("cust");
        signUp(signUpBody("CUSTOMER", username, null));

        ResponseEntity<JsonNode> wrongPassword = login(username, "definitely-wrong");
        ResponseEntity<JsonNode> unknownUser = login(uniqueUsername("ghost"), PASSWORD);

        for (ResponseEntity<JsonNode> response : java.util.List.of(wrongPassword, unknownUser)) {
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(response.getBody().get("code").asText()).isEqualTo("INVALID_CREDENTIALS");
            assertThat(response.getBody().get("message").asText()).isEqualTo("Invalid username or password");
        }
    }

    @Test
    void invalidSignUpPayloadsReturn400() {
        Map<String, Object> shortUsername = signUpBody("CUSTOMER", "abc", null);
        Map<String, Object> shortPassword = signUpBody("CUSTOMER", uniqueUsername("cust"), null);
        shortPassword.put("password", "1234567");
        Map<String, Object> badEmail = signUpBody("CUSTOMER", uniqueUsername("cust"), null);
        badEmail.put("email", "nope");
        Map<String, Object> missingName = signUpBody("CUSTOMER", uniqueUsername("cust"), null);
        missingName.remove("name");

        for (Map<String, Object> body : java.util.List.of(shortUsername, shortPassword, badEmail, missingName)) {
            assertThat(signUp(body).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }
    }

    @Test
    void maxLengthFieldsArePersistedAndOverlongPasswordsAreRejected() {
        Map<String, Object> body = signUpBody("BANK_EMPLOYEE", "u".repeat(255), "e".repeat(255));
        body.put("name", "n".repeat(255));
        body.put("phone", "9".repeat(255));

        ResponseEntity<JsonNode> created = signUp(body);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody().get("username").asText()).hasSize(255);

        Map<String, Object> overlong = signUpBody("CUSTOMER", uniqueUsername("cust"), null);
        overlong.put("password", "a".repeat(73));
        ResponseEntity<JsonNode> rejected = signUp(overlong);
        assertThat(rejected.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(rejected.getBody().get("message").asText()).isEqualTo("password must be at most 72 bytes");
        assertThat(login("someone", "a".repeat(73)).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void malformedJsonReturns400WithErrorShape() {
        ResponseEntity<JsonNode> response = exchange(HttpMethod.POST, "/auth/signup", "{not json", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("code").asText()).isEqualTo("BAD_REQUEST");
    }

    @Test
    void protectedPathsRejectMissingAndInvalidKeysButSwaggerIsPublic() {
        assertThat(exchange(HttpMethod.GET, "/profiles/anything", null, null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange(HttpMethod.GET, "/loan-products", null, "bp_bad").getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(me(null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange(HttpMethod.GET, "/v3/api-docs", null, null).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void passwordsAndKeysNeverAppearInResponsesOrLogs(CapturedOutput output) {
        String username = uniqueUsername("cust");
        ResponseEntity<JsonNode> signUp = signUp(signUpBody("CUSTOMER", username, null));
        String apiKey = signUp.getBody().get("apiKey").asText();
        ResponseEntity<JsonNode> login = login(username, PASSWORD);
        String newKey = login.getBody().get("apiKey").asText();
        ResponseEntity<JsonNode> me = me(newKey);
        login(username, "wrong-password-attempt");
        me("bp_invalidkeyvalue");
        exchange(HttpMethod.POST, "/auth/signup", "{broken", null);
        String storedHash = userRepository.findByUsername(username).orElseThrow().getApiKeyHash();

        for (ResponseEntity<JsonNode> response : java.util.List.of(signUp, login, me)) {
            assertThat(response.getBody().toString()).doesNotContainIgnoringCase("password").doesNotContain(storedHash);
        }
        assertThat(output.getAll()).doesNotContain(PASSWORD, "wrong-password-attempt", apiKey, newKey,
                "bp_invalidkeyvalue", storedHash);
    }
}

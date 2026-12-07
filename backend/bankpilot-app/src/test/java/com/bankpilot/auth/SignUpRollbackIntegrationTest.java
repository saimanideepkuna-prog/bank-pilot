package com.bankpilot.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;

import com.bankpilot.auth.repository.UserRepository;
import com.bankpilot.profile.repository.ProfileRepository;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SignUpRollbackIntegrationTest {

    @Autowired
    private TestRestTemplate rest;
    @Autowired
    private ProfileRepository profileRepository;
    @MockitoSpyBean
    private UserRepository userRepository;

    private static Map<String, Object> customerBody(String username) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userType", "CUSTOMER");
        body.put("name", "Rollback User");
        body.put("email", "rollback@example.com");
        body.put("phone", "+919876543210");
        body.put("username", username);
        body.put("password", "Rollback@Pass-1");
        return body;
    }

    private ResponseEntity<JsonNode> signUp(String username) {
        return rest.postForEntity("/auth/signup", customerBody(username), JsonNode.class);
    }

    @Test
    void failedUserSaveRollsBackTheCustomerProfile() {
        String username = "rollback-" + UUID.randomUUID();
        doThrow(new DataIntegrityViolationException("unrelated constraint"))
                .when(userRepository).saveAndFlush(any());
        long profilesBefore = profileRepository.count();

        ResponseEntity<JsonNode> response = signUp(username);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().get("code").asText()).isEqualTo("INTERNAL_ERROR");
        assertThat(profileRepository.count()).isEqualTo(profilesBefore);
        assertThat(userRepository.findByUsername(username)).isEmpty();
    }

    @Test
    void realUsernameUniqueViolationIsReportedAs409AndLeavesNoProfile() {
        String username = "race-" + UUID.randomUUID();
        assertThat(signUp(username).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        // Simulates the race: the pre-check misses the existing user, so the DB constraint fires on save.
        doReturn(false).when(userRepository).existsByUsername(eq(username));
        long profilesBefore = profileRepository.count();

        ResponseEntity<JsonNode> response = signUp(username);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().get("code").asText()).isEqualTo("USERNAME_TAKEN");
        assertThat(profileRepository.count()).isEqualTo(profilesBefore);
    }
}

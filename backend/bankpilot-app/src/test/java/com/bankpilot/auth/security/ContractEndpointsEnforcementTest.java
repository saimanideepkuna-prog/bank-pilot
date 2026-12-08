package com.bankpilot.auth.security;

import static org.hamcrest.Matchers.not;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

@SpringBootTest
@AutoConfigureMockMvc
@Import(ContractStubController.class)
class ContractEndpointsEnforcementTest {

    private static final String ID = "3fa85f64-5717-4562-b3fc-2c963f66afa6";
    private static final String PASSWORD = "Pass@1234";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;

    private String customerUsername;
    private String customerKey;
    private String employeeKey;

    /** Contract 01 is served by the real ProfileController; only key enforcement is asserted here. */
    static Stream<Arguments> realProfileEndpoints() {
        return Stream.of(
                Arguments.of(POST, "/profiles"),
                Arguments.of(GET, "/profiles/" + ID),
                Arguments.of(GET, "/profiles/" + ID + "/linked-products"),
                Arguments.of(POST, "/profiles/" + ID + "/linked-products"));
    }

    /** Contract 02 is served by the real loan controllers; only key enforcement is asserted here. */
    static Stream<Arguments> realLoanEndpoints() {
        return Stream.of(
                Arguments.of(GET, "/loan-products"),
                Arguments.of(POST, "/loan-needs/analyze"),
                Arguments.of(POST, "/loan-applications"),
                Arguments.of(POST, "/loan-applications/" + ID + "/submit"),
                Arguments.of(POST, "/loan-applications/" + ID + "/documents"));
    }

    /** Contract 03 is served by the real notification controllers; only key enforcement is asserted here. */
    static Stream<Arguments> realNotificationEndpoints() {
        return Stream.of(
                Arguments.of(GET, "/loan-applications/" + ID + "/status"),
                Arguments.of(PUT, "/loan-applications/" + ID + "/priority"),
                Arguments.of(GET, "/profiles/" + ID + "/notifications"),
                Arguments.of(PUT, "/notifications/" + ID + "/read"));
    }

    static Stream<Arguments> realEndpoints() {
        return Stream.concat(Stream.concat(realProfileEndpoints(), realLoanEndpoints()),
                realNotificationEndpoints());
    }

    /** Contract 04 is still served by the test-only ContractStubController. */
    static Stream<Arguments> stubbedEndpoints() {
        return Stream.of(
                Arguments.of(GET, "/branches"),
                Arguments.of(GET, "/officers"),
                Arguments.of(POST, "/bookings"),
                Arguments.of(POST, "/feedback"));
    }

    @BeforeEach
    void registerUsers() throws Exception {
        customerUsername = "cust-" + UUID.randomUUID();
        customerKey = signUp("CUSTOMER", customerUsername, null);
        employeeKey = signUp("BANK_EMPLOYEE", "emp-" + UUID.randomUUID(), "EMP-1001");
    }

    private String signUp(String userType, String username, String employeeId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userType", userType);
        body.put("name", "Test User");
        body.put("email", "test@example.com");
        body.put("phone", "+919876543210");
        body.put("username", username);
        body.put("password", PASSWORD);
        if (employeeId != null) {
            body.put("employeeId", employeeId);
        }
        return apiKeyFrom("/auth/signup", body, 201);
    }

    private String apiKeyFrom(String path, Map<String, Object> body, int expectedStatus) throws Exception {
        String json = mockMvc.perform(MockMvcRequestBuilders.post(path).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().is(expectedStatus))
                .andReturn().getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(json);
        return node.get("apiKey").asText();
    }

    private org.springframework.test.web.servlet.ResultActions call(HttpMethod method, String path, String key)
            throws Exception {
        var builder = request(method, URI.create(path));
        if (key != null) {
            builder.header("x-api-key", key);
        }
        return mockMvc.perform(builder);
    }

    static Stream<Arguments> contractEndpoints() {
        return Stream.concat(realEndpoints(), stubbedEndpoints());
    }

    @ParameterizedTest(name = "{0} {1} without key -> 401")
    @MethodSource("contractEndpoints")
    void missingKeyReturns401(HttpMethod method, String path) throws Exception {
        call(method, path, null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Missing or invalid API key"));
    }

    @ParameterizedTest(name = "{0} {1} with invalid key -> 401")
    @MethodSource("contractEndpoints")
    void invalidKeyReturns401(HttpMethod method, String path) throws Exception {
        call(method, path, "bp_00000000000000000000000000000000")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @ParameterizedTest(name = "{0} {1} with valid customer key -> 2xx")
    @MethodSource("stubbedEndpoints")
    void validCustomerKeyIsAccepted(HttpMethod method, String path) throws Exception {
        call(method, path, customerKey).andExpect(status().is2xxSuccessful());
    }

    @ParameterizedTest(name = "{0} {1} with valid employee key -> 2xx")
    @MethodSource("stubbedEndpoints")
    void validEmployeeKeyHasSameAccess(HttpMethod method, String path) throws Exception {
        call(method, path, employeeKey).andExpect(status().is2xxSuccessful());
    }

    @ParameterizedTest(name = "{0} {1} with replaced key -> 401")
    @MethodSource("stubbedEndpoints")
    void replacedKeyReturns401(HttpMethod method, String path) throws Exception {
        String newKey = replaceCustomerKey();

        call(method, path, customerKey).andExpect(status().isUnauthorized());
        call(method, path, newKey).andExpect(status().is2xxSuccessful());
    }

    @ParameterizedTest(name = "{0} {1} (real endpoint) with valid customer key -> not 401")
    @MethodSource("realEndpoints")
    void realEndpointAcceptsCustomerKey(HttpMethod method, String path) throws Exception {
        // The body is absent or the id is unknown, so 400/404/415 is expected; only the key check matters.
        call(method, path, customerKey).andExpect(status().is(not(401)));
    }

    @ParameterizedTest(name = "{0} {1} (real endpoint) with valid employee key -> not 401")
    @MethodSource("realEndpoints")
    void realEndpointGivesEmployeeSameAccess(HttpMethod method, String path) throws Exception {
        call(method, path, employeeKey).andExpect(status().is(not(401)));
    }

    @ParameterizedTest(name = "{0} {1} (real endpoint) with replaced key -> 401")
    @MethodSource("realEndpoints")
    void realEndpointRejectsReplacedKey(HttpMethod method, String path) throws Exception {
        String newKey = replaceCustomerKey();

        call(method, path, customerKey).andExpect(status().isUnauthorized());
        call(method, path, newKey).andExpect(status().is(not(401)));
    }

    private String replaceCustomerKey() throws Exception {
        Map<String, Object> login = Map.of("username", customerUsername, "password", PASSWORD);
        return apiKeyFrom("/auth/login", new LinkedHashMap<>(login), 200);
    }

    @Test
    void signUpAndLoginRequireNoKey() throws Exception {
        // registerUsers() already signed up without a key; login must be public as well.
        mockMvc.perform(MockMvcRequestBuilders.post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("username", customerUsername,
                        "password", PASSWORD))))
                .andExpect(status().isOk());
    }
}

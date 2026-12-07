package com.bankpilot.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bankpilot.auth.dto.AuthResponse;
import com.bankpilot.auth.dto.UserResponse;
import com.bankpilot.auth.entity.UserType;
import com.bankpilot.auth.exception.InvalidCredentialsException;
import com.bankpilot.auth.exception.UnauthorizedException;
import com.bankpilot.auth.exception.UsernameTakenException;
import com.bankpilot.auth.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(AuthController.class)
class AuthControllerTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID PROFILE_ID = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockBean
    private AuthService authService;

    private static Map<String, Object> signUpBody() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userType", "CUSTOMER");
        body.put("name", "Priya Sharma");
        body.put("email", "priya.sharma@example.com");
        body.put("phone", "+919876543210");
        body.put("username", "priya.sharma");
        body.put("password", "Pass@1234");
        return body;
    }

    private static Map<String, Object> loginBody() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", "priya.sharma");
        body.put("password", "Pass@1234");
        return body;
    }

    private ResultActions postJson(String path, Object body) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private void stubSignUp() {
        when(authService.signUp(any())).thenReturn(
                new AuthResponse(USER_ID, UserType.CUSTOMER, "priya.sharma", "bp_key", PROFILE_ID));
    }

    // ---- POST /auth/signup ----

    @Test
    void customerSignUpReturns201WithKeyAndProfileId() throws Exception {
        stubSignUp();

        postJson("/auth/signup", signUpBody())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.userType").value("CUSTOMER"))
                .andExpect(jsonPath("$.username").value("priya.sharma"))
                .andExpect(jsonPath("$.apiKey").value("bp_key"))
                .andExpect(jsonPath("$.profileId").value(PROFILE_ID.toString()))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void employeeSignUpWithEmployeeIdReturns201WithNullProfileId() throws Exception {
        when(authService.signUp(any())).thenReturn(
                new AuthResponse(USER_ID, UserType.BANK_EMPLOYEE, "rahul.mehta", "bp_key", null));
        Map<String, Object> body = signUpBody();
        body.put("userType", "BANK_EMPLOYEE");
        body.put("employeeId", "EMP-1001");

        postJson("/auth/signup", body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userType").value("BANK_EMPLOYEE"))
                .andExpect(jsonPath("$.profileId").value((Object) null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"userType", "name", "email", "phone", "username", "password"})
    void signUpMissingMandatoryFieldReturns400(String field) throws Exception {
        Map<String, Object> body = signUpBody();
        body.remove(field);

        postJson("/auth/signup", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value(field + " is mandatory"));

        verify(authService, never()).signUp(any());
    }

    @Test
    void signUpEmployeeWithoutEmployeeIdReturns400() throws Exception {
        Map<String, Object> body = signUpBody();
        body.put("userType", "BANK_EMPLOYEE");

        postJson("/auth/signup", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("employeeId is required for BANK_EMPLOYEE"));
    }

    @Test
    void signUpEmployeeWithBlankEmployeeIdReturns400() throws Exception {
        Map<String, Object> body = signUpBody();
        body.put("userType", "BANK_EMPLOYEE");
        body.put("employeeId", " ");

        postJson("/auth/signup", body).andExpect(status().isBadRequest());
    }

    @Test
    void signUpInvalidEmailReturns400() throws Exception {
        Map<String, Object> body = signUpBody();
        body.put("email", "not-an-email");

        postJson("/auth/signup", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("email must be a valid email address"));
    }

    @Test
    void signUpUnknownUserTypeReturns400() throws Exception {
        Map<String, Object> body = signUpBody();
        body.put("userType", "ADMIN");

        postJson("/auth/signup", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void signUpUsernameOfThreeCharactersReturns400() throws Exception {
        Map<String, Object> body = signUpBody();
        body.put("username", "abc");

        postJson("/auth/signup", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("username must be between 4 and 255 characters"));
    }

    @Test
    void signUpUsernameOfFourCharactersIsAccepted() throws Exception {
        stubSignUp();
        Map<String, Object> body = signUpBody();
        body.put("username", "abcd");

        postJson("/auth/signup", body).andExpect(status().isCreated());
    }

    @Test
    void signUpPasswordOfSevenCharactersReturns400() throws Exception {
        Map<String, Object> body = signUpBody();
        body.put("password", "1234567");

        postJson("/auth/signup", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("password must be at least 8 characters"));
    }

    @Test
    void signUpPasswordOf72BytesIsAcceptedAnd73BytesReturns400() throws Exception {
        stubSignUp();
        Map<String, Object> body = signUpBody();
        body.put("password", "a".repeat(72));
        postJson("/auth/signup", body).andExpect(status().isCreated());

        body.put("password", "a".repeat(73));
        postJson("/auth/signup", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("password must be at most 72 bytes"));
    }

    @Test
    void signUpMultiByteSeventyThreeBytePasswordReturns400() throws Exception {
        Map<String, Object> body = signUpBody();
        body.put("password", "\u00e9".repeat(37));

        postJson("/auth/signup", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("password must be at most 72 bytes"));
    }

    @Test
    void signUpFieldsOf256CharactersReturn400() throws Exception {
        for (String field : new String[] {"name", "phone", "username"}) {
            Map<String, Object> body = signUpBody();
            body.put(field, "x".repeat(256));

            postJson("/auth/signup", body).andExpect(status().isBadRequest());
        }
        verify(authService, never()).signUp(any());
    }

    @Test
    void signUpFieldsOf255CharactersAreAccepted() throws Exception {
        stubSignUp();
        Map<String, Object> body = signUpBody();
        body.put("name", "x".repeat(255));
        body.put("phone", "9".repeat(255));
        body.put("username", "u".repeat(255));

        postJson("/auth/signup", body).andExpect(status().isCreated());
    }

    @Test
    void signUpPasswordOfEightCharactersIsAccepted() throws Exception {
        stubSignUp();
        Map<String, Object> body = signUpBody();
        body.put("password", "12345678");

        postJson("/auth/signup", body).andExpect(status().isCreated());
    }

    @Test
    void signUpMalformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/auth/signup").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void signUpDuplicateUsernameReturns409() throws Exception {
        when(authService.signUp(any())).thenThrow(new UsernameTakenException());

        postJson("/auth/signup", signUpBody())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USERNAME_TAKEN"))
                .andExpect(jsonPath("$.message").value("Username already exists"));
    }

    // ---- POST /auth/login ----

    @Test
    void loginReturns200WithApiKey() throws Exception {
        when(authService.logIn(any())).thenReturn(
                new AuthResponse(USER_ID, UserType.CUSTOMER, "priya.sharma", "bp_newkey", PROFILE_ID));

        postJson("/auth/login", loginBody())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apiKey").value("bp_newkey"))
                .andExpect(jsonPath("$.username").value("priya.sharma"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(strings = {"username", "password"})
    void loginMissingFieldReturns400(String field) throws Exception {
        Map<String, Object> body = loginBody();
        body.remove(field);

        postJson("/auth/login", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(field + " is mandatory"));
    }

    @Test
    void loginPasswordOver72BytesReturns400() throws Exception {
        Map<String, Object> body = loginBody();
        body.put("password", "a".repeat(73));

        postJson("/auth/login", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("password must be at most 72 bytes"));

        verify(authService, never()).logIn(any());
    }

    @Test
    void loginMalformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("["))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void loginWithWrongCredentialsReturns401() throws Exception {
        when(authService.logIn(any())).thenThrow(new InvalidCredentialsException());

        postJson("/auth/login", loginBody())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }

    // ---- GET /auth/me ----

    @Test
    void meReturnsCustomerDetailsForValidKey() throws Exception {
        when(authService.resolveApiKey("bp_valid")).thenReturn(new UserResponse(USER_ID, UserType.CUSTOMER,
                "priya.sharma", "Priya Sharma", "priya.sharma@example.com", "+919876543210", null, PROFILE_ID));

        mockMvc.perform(get("/auth/me").header("x-api-key", "bp_valid"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.userType").value("CUSTOMER"))
                .andExpect(jsonPath("$.username").value("priya.sharma"))
                .andExpect(jsonPath("$.name").value("Priya Sharma"))
                .andExpect(jsonPath("$.email").value("priya.sharma@example.com"))
                .andExpect(jsonPath("$.phone").value("+919876543210"))
                .andExpect(jsonPath("$.employeeId").value((Object) null))
                .andExpect(jsonPath("$.profileId").value(PROFILE_ID.toString()))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void meReturnsEmployeeDetailsWithNullProfileId() throws Exception {
        when(authService.resolveApiKey("bp_emp")).thenReturn(new UserResponse(USER_ID, UserType.BANK_EMPLOYEE,
                "rahul.mehta", "Rahul", "rahul@bankpilot.example.com", "+918012345678", "EMP-1001", null));

        mockMvc.perform(get("/auth/me").header("x-api-key", "bp_emp"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userType").value("BANK_EMPLOYEE"))
                .andExpect(jsonPath("$.employeeId").value("EMP-1001"))
                .andExpect(jsonPath("$.profileId").value((Object) null));
    }

    @Test
    void meWithoutKeyReturns401() throws Exception {
        when(authService.resolveApiKey(isNull())).thenThrow(new UnauthorizedException());

        mockMvc.perform(get("/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Missing or invalid API key"));
    }

    @Test
    void meWithInvalidKeyReturns401() throws Exception {
        when(authService.resolveApiKey("bp_invalid")).thenThrow(new UnauthorizedException());

        mockMvc.perform(get("/auth/me").header("x-api-key", "bp_invalid"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}

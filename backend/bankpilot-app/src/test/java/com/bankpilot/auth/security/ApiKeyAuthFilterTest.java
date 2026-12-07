package com.bankpilot.auth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bankpilot.auth.controller.AuthController;
import com.bankpilot.auth.dto.UserResponse;
import com.bankpilot.auth.entity.UserType;
import com.bankpilot.auth.exception.UnauthorizedException;
import com.bankpilot.auth.service.AuthService;
import java.net.URI;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@ExtendWith(OutputCaptureExtension.class)
class ApiKeyAuthFilterTest {

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private AuthService authService;

    private void rejectEveryKey() {
        when(authService.resolveApiKey(any())).thenThrow(new UnauthorizedException());
    }

    @Test
    void signUpAndLoginArePublicForPost() throws Exception {
        mockMvc.perform(post("/auth/signup").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        verify(authService, never()).resolveApiKey(any());
    }

    @Test
    void publicPathsAreNotPublicForOtherMethods() throws Exception {
        rejectEveryKey();

        mockMvc.perform(get("/auth/signup")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/auth/login")).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/swagger-ui.html", "/swagger-ui/index.html", "/v3/api-docs",
            "/v3/api-docs/swagger-config"})
    void swaggerPathsAreReachableWithoutKey(String path) throws Exception {
        int status = mockMvc.perform(get(path)).andReturn().getResponse().getStatus();

        assertThat(status).isNotEqualTo(401);
        verify(authService, never()).resolveApiKey(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/profiles/1", "/loan-products", "/auth/me", "/unknown/path", "/"})
    void protectedPathsWithoutKeyReturn401(String path) throws Exception {
        rejectEveryKey();

        mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Missing or invalid API key"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/swagger-ui/../profiles/1", "/v3/api-docs/../auth/me", "/swagger-ui/%2e%2e/profiles",
            "/swagger-ui//x", "/swagger-ui/./x", "/swagger-ui/x;y=1", "/swagger-ui/a\\b", "/v3/api-docs;x=1",
            "/auth/login/", "/auth//login", "/auth/login;x=1", "/AUTH/login", "/swagger-ui"})
    void pathTricksDoNotBypassEnforcement(String path) throws Exception {
        rejectEveryKey();

        mockMvc.perform(post(URI.create(path.replace("\\", "%5C"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void blankKeyIsRejected() throws Exception {
        rejectEveryKey();

        mockMvc.perform(get("/profiles/1").header("x-api-key", "  ")).andExpect(status().isUnauthorized());
        verify(authService).resolveApiKey("  ");
    }

    @Test
    void validKeyPassesTheFilter() throws Exception {
        when(authService.resolveApiKey("bp_valid")).thenReturn(new UserResponse(UUID.randomUUID(),
                UserType.CUSTOMER, "u", "n", "e@example.com", "1", null, null));

        int status = mockMvc.perform(get("/profiles/1").header("x-api-key", "bp_valid"))
                .andReturn().getResponse().getStatus();

        assertThat(status).isEqualTo(404);
        verify(authService).resolveApiKey("bp_valid");
    }

    @Test
    void contextPathIsStrippedBeforeMatching() throws Exception {
        rejectEveryKey();

        mockMvc.perform(post("/api/v1/auth/login").contextPath("/api/v1")
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/profiles/1").contextPath("/api/v1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectedKeyIsNeverLogged(CapturedOutput output) throws Exception {
        rejectEveryKey();

        mockMvc.perform(get("/auth/me").header("x-api-key", "bp_supersecretkeyvalue"))
                .andExpect(status().isUnauthorized());

        assertThat(output.getAll()).doesNotContain("bp_supersecretkeyvalue");
    }
}

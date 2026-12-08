package com.bankpilot.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bankpilot.auth.exception.InvalidCredentialsException;
import com.bankpilot.auth.exception.UnauthorizedException;
import com.bankpilot.auth.exception.UsernameTakenException;
import com.bankpilot.auth.service.AuthService;
import com.bankpilot.profile.entity.LinkedProductType;
import com.bankpilot.profile.exception.ProfileNotFoundException;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(GlobalExceptionHandlerTest.ThrowingController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandlerTest.ThrowingController.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @Test
    void validationFailureReturnsBadRequestWithFieldMessage() throws Exception {
        mockMvc.perform(post("/test/validate").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("field is mandatory"));
    }

    @Test
    void malformedJsonReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/test/validate").contentType(MediaType.APPLICATION_JSON).content("{bad"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Malformed request body"));
    }

    @Test
    void usernameTakenMapsTo409() throws Exception {
        mockMvc.perform(get("/test/username-taken"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USERNAME_TAKEN"))
                .andExpect(jsonPath("$.message").value("Username already exists"));
    }

    @Test
    void invalidCredentialsMapsTo401() throws Exception {
        mockMvc.perform(get("/test/invalid-credentials"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }

    @Test
    void unauthorizedMapsTo401() throws Exception {
        mockMvc.perform(get("/test/unauthorized"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Missing or invalid API key"));
    }

    @Test
    void unsupportedMethodReturnsErrorShape() throws Exception {
        mockMvc.perform(get("/test/validate"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void unknownPathReturnsErrorShape() throws Exception {
        mockMvc.perform(get("/test/none"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void profileNotFoundMapsTo404() throws Exception {
        mockMvc.perform(get("/test/profile-not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Profile not found"));
    }

    @Test
    void nonUuidPathVariableReturns400() throws Exception {
        String body = mockMvc.perform(get("/test/uuid/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("id is invalid"))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("MethodArgumentTypeMismatchException", "java.util.UUID");
    }

    @Test
    void validUuidPathVariableIsAccepted() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(get("/test/uuid/" + id)).andExpect(status().isOk());
    }

    @Test
    void invalidEnumRequestParameterReturns400() throws Exception {
        mockMvc.perform(get("/test/enum").param("productType", "FOO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("productType is invalid"));
    }

    @Test
    void validEnumRequestParameterIsAccepted() throws Exception {
        mockMvc.perform(get("/test/enum").param("productType", "LOAN"))
                .andExpect(status().isOk());
    }

    @Test
    void unexpectedExceptionReturnsGeneric500WithoutInternalDetail() throws Exception {
        String body = mockMvc.perform(get("/test/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("secret internal detail", "IllegalStateException", "trace");
    }

    @RestController
    static class ThrowingController {

        record Body(@NotBlank(message = "field is mandatory") String field) {
        }

        @PostMapping("/test/validate")
        String validate(@Valid @RequestBody Body body) {
            return body.field();
        }

        @GetMapping("/test/username-taken")
        String usernameTaken() {
            throw new UsernameTakenException();
        }

        @GetMapping("/test/invalid-credentials")
        String invalidCredentials() {
            throw new InvalidCredentialsException();
        }

        @GetMapping("/test/unauthorized")
        String unauthorized() {
            throw new UnauthorizedException();
        }

        @GetMapping("/test/profile-not-found")
        String profileNotFound() {
            throw new ProfileNotFoundException();
        }

        @GetMapping("/test/uuid/{id}")
        String uuid(@PathVariable UUID id) {
            return id.toString();
        }

        @GetMapping("/test/enum")
        String enumParam(@RequestParam LinkedProductType productType) {
            return productType.name();
        }

        @GetMapping("/test/boom")
        String boom() {
            throw new IllegalStateException("secret internal detail");
        }
    }
}

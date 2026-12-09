package com.bankpilot.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bankpilot.auth.exception.InvalidCredentialsException;
import com.bankpilot.auth.exception.UnauthorizedException;
import com.bankpilot.auth.exception.UsernameTakenException;
import com.bankpilot.auth.service.AuthService;
import com.bankpilot.assistant.exception.AssistantUnavailableException;
import com.bankpilot.booking.exception.InvalidBookingRequestException;
import com.bankpilot.booking.exception.OfficerNotFoundException;
import com.bankpilot.booking.exception.SlotUnavailableException;
import com.bankpilot.loan.exception.ApplicationNotDraftException;
import com.bankpilot.loan.exception.ApplicationNotFoundException;
import com.bankpilot.loan.exception.DocumentsMissingException;
import com.bankpilot.loan.exception.InvalidLoanRequestException;
import com.bankpilot.loan.exception.InvalidStatusTransitionException;
import com.bankpilot.loan.exception.LoanProductNotFoundException;
import com.bankpilot.profile.entity.LinkedProductType;
import com.bankpilot.profile.exception.ProfileNotFoundException;
import java.util.List;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestPart;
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
    void assistantUnavailableMapsTo503WithoutProviderDetails() throws Exception {
        String body = mockMvc.perform(get("/test/assistant-unavailable"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AI_ASSISTANT_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value("AI assistant is temporarily unavailable"))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("Groq", "api.groq.com", "api-key");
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

    @Test
    void applicationNotFoundMapsTo404() throws Exception {
        mockMvc.perform(get("/test/application-not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Application not found"));
    }

    @Test
    void loanProductNotFoundMapsTo404() throws Exception {
        mockMvc.perform(get("/test/product-not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Product not found"));
    }

    @Test
    void documentsMissingMapsTo409ListingTheTypes() throws Exception {
        mockMvc.perform(get("/test/documents-missing"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DOCUMENTS_MISSING"))
                .andExpect(jsonPath("$.message").value("Missing documents - ADDRESS_PROOF, SALARY_SLIP"));
    }

    @Test
    void applicationNotDraftMapsTo409() throws Exception {
        mockMvc.perform(get("/test/not-draft"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("APPLICATION_NOT_DRAFT"))
                .andExpect(jsonPath("$.message").value("Application is not in DRAFT"));
    }

    @Test
    void invalidStatusTransitionMapsTo409() throws Exception {
        mockMvc.perform(get("/test/bad-transition"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"))
                .andExpect(jsonPath("$.message").value("Cannot move application from DRAFT to DISBURSED"));
    }

    @Test
    void invalidLoanRequestMapsTo400() throws Exception {
        mockMvc.perform(get("/test/invalid-loan-request"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("requestedAmount must be between 1 and 2"));
    }

    @Test
    void slotUnavailableMapsTo409() throws Exception {
        mockMvc.perform(get("/test/slot-unavailable"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLOT_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value("Selected slot is already booked"));
    }

    @Test
    void officerNotFoundMapsTo404() throws Exception {
        mockMvc.perform(get("/test/officer-not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Officer not found"));
    }

    @Test
    void invalidBookingRequestMapsTo400() throws Exception {
        mockMvc.perform(get("/test/invalid-booking"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Provide pinCode or latitude and longitude"));
    }

    @Test
    void missingMultipartPartReturns400WithPartName() throws Exception {
        mockMvc.perform(multipart("/test/upload").param("kind", "x"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("file is mandatory"));
    }

    @Test
    void missingRequiredFormFieldReturns400WithFieldName() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[] {1});

        mockMvc.perform(multipart("/test/upload").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("kind is mandatory"));
    }

    @Test
    void completeMultipartRequestIsAccepted() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[] {1});

        mockMvc.perform(multipart("/test/upload").file(file).param("kind", "x"))
                .andExpect(status().isOk());
    }

    @Test
    void unparsableMultipartRequestReturns400WithoutInternalDetail() throws Exception {
        String body = mockMvc.perform(get("/test/bad-multipart"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Request must be valid multipart/form-data"))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("boundary");
    }

    @Test
    void concurrentModificationMapsTo409WithoutInternalDetail() throws Exception {
        String body = mockMvc.perform(get("/test/optimistic-lock"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("The resource was modified concurrently, please retry"))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("loan_applications", "Row was updated");
    }

    @Test
    void oversizedUploadReturns413WithErrorShapeAndNoInternalDetail() throws Exception {
        String body = mockMvc.perform(get("/test/too-large"))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"))
                .andExpect(jsonPath("$.message").value("Uploaded file is too large"))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("MaxUploadSizeExceededException", "internal limit detail");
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

        @GetMapping("/test/assistant-unavailable")
        String assistantUnavailable() {
            throw new AssistantUnavailableException();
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

        @GetMapping("/test/application-not-found")
        String applicationNotFound() {
            throw new ApplicationNotFoundException();
        }

        @GetMapping("/test/product-not-found")
        String productNotFound() {
            throw new LoanProductNotFoundException();
        }

        @GetMapping("/test/documents-missing")
        String documentsMissing() {
            throw new DocumentsMissingException(List.of("ADDRESS_PROOF", "SALARY_SLIP"));
        }

        @GetMapping("/test/not-draft")
        String notDraft() {
            throw new ApplicationNotDraftException();
        }

        @GetMapping("/test/bad-transition")
        String badTransition() {
            throw new InvalidStatusTransitionException("DRAFT", "DISBURSED");
        }

        @GetMapping("/test/invalid-loan-request")
        String invalidLoanRequest() {
            throw new InvalidLoanRequestException("requestedAmount must be between 1 and 2");
        }

        @GetMapping("/test/slot-unavailable")
        String slotUnavailable() {
            throw new SlotUnavailableException();
        }

        @GetMapping("/test/officer-not-found")
        String officerNotFound() {
            throw new OfficerNotFoundException();
        }

        @GetMapping("/test/invalid-booking")
        String invalidBooking() {
            throw new InvalidBookingRequestException("Provide pinCode or latitude and longitude");
        }

        @PostMapping(value = "/test/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
        String upload(@RequestPart MultipartFile file, @RequestParam String kind) {
            return kind;
        }

        @GetMapping("/test/bad-multipart")
        String badMultipart() {
            throw new MultipartException("missing boundary");
        }

        @GetMapping("/test/optimistic-lock")
        String optimisticLock() {
            throw new org.springframework.orm.ObjectOptimisticLockingFailureException("loan_applications",
                    "Row was updated by another transaction");
        }

        @GetMapping("/test/too-large")
        String tooLarge() {
            throw new MaxUploadSizeExceededException(1L, new IllegalStateException("internal limit detail"));
        }

        @GetMapping("/test/boom")
        String boom() {
            throw new IllegalStateException("secret internal detail");
        }
    }
}

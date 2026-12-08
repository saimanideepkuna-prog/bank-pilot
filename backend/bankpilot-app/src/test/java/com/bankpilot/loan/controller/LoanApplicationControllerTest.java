package com.bankpilot.loan.controller;

import static com.bankpilot.loan.controller.LoanControllerTestSupport.INVALID_KEY;
import static com.bankpilot.loan.controller.LoanControllerTestSupport.KEY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bankpilot.auth.service.AuthService;
import com.bankpilot.loan.LoanTestData;
import com.bankpilot.loan.dto.CreateLoanApplicationRequest;
import com.bankpilot.loan.dto.DocumentResponse;
import com.bankpilot.loan.entity.ApplicationStatus;
import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.ValidationStatus;
import com.bankpilot.loan.exception.ApplicationNotDraftException;
import com.bankpilot.loan.exception.ApplicationNotFoundException;
import com.bankpilot.loan.exception.DocumentsMissingException;
import com.bankpilot.loan.exception.InvalidLoanRequestException;
import com.bankpilot.loan.exception.LoanProductNotFoundException;
import com.bankpilot.loan.service.LoanApplicationService;
import com.bankpilot.loan.service.LoanDocumentService;
import com.bankpilot.profile.exception.ProfileNotFoundException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@WebMvcTest(LoanApplicationController.class)
class LoanApplicationControllerTest {

    private static final UUID APPLICATION_ID = LoanTestData.APPLICATION_ID;
    private static final String CREATE = "/loan-applications";
    private static final String SUBMIT = "/loan-applications/" + APPLICATION_ID + "/submit";
    private static final String UPLOAD = "/loan-applications/" + APPLICATION_ID + "/documents";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockBean
    private LoanApplicationService applicationService;
    @MockBean
    private LoanDocumentService documentService;
    @MockBean
    private AuthService authService;

    @BeforeEach
    void stubApiKeys() {
        LoanControllerTestSupport.stubApiKeys(authService);
    }

    // ---- helpers ----

    private static Map<String, Object> createBody() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("profileId", LoanTestData.PROFILE_ID.toString());
        body.put("productId", "PL-001");
        body.put("requestedAmount", 800000);
        body.put("tenureMonths", 36);
        body.put("purpose", "Home renovation");
        return body;
    }

    private ResultActions create(String key, Object content) throws Exception {
        MockHttpServletRequestBuilder request = post(CREATE).contentType(MediaType.APPLICATION_JSON)
                .content(content instanceof String raw ? raw : objectMapper.writeValueAsString(content));
        if (key != null) {
            request.header("x-api-key", key);
        }
        return mockMvc.perform(request);
    }

    private ResultActions submit(String path, String key) throws Exception {
        MockHttpServletRequestBuilder request = post(path);
        if (key != null) {
            request.header("x-api-key", key);
        }
        return mockMvc.perform(request);
    }

    private ResultActions upload(String key, MockMultipartFile file, String documentType) throws Exception {
        return upload(UPLOAD, key, file, documentType);
    }

    private ResultActions upload(String path, String key, MockMultipartFile file, String documentType)
            throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart(path);
        if (file != null) {
            request.file(file);
        }
        if (documentType != null) {
            request.param("documentType", documentType);
        }
        if (key != null) {
            request.header("x-api-key", key);
        }
        return mockMvc.perform(request);
    }

    private static MockMultipartFile pdf() {
        return new MockMultipartFile("file", "salary-nov-2026.pdf", "application/pdf", "content".getBytes());
    }

    private static DocumentResponse documentResponse() {
        return new DocumentResponse(LoanTestData.DOCUMENT_ID, APPLICATION_ID, DocumentType.SALARY_SLIP,
                "salary-nov-2026.pdf", ValidationStatus.PENDING, Instant.parse("2026-12-07T10:25:00Z"));
    }

    // ---- POST /loan-applications ----

    @Test
    void createReturns201WithTheFullDraftApplication() throws Exception {
        when(applicationService.createApplication(any()))
                .thenReturn(LoanTestData.applicationResponse(ApplicationStatus.DRAFT, null));

        create(KEY, createBody())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.applicationId").value(APPLICATION_ID.toString()))
                .andExpect(jsonPath("$.profileId").value(LoanTestData.PROFILE_ID.toString()))
                .andExpect(jsonPath("$.productId").value("PL-001"))
                .andExpect(jsonPath("$.requestedAmount").value(800000))
                .andExpect(jsonPath("$.tenureMonths").value(36))
                .andExpect(jsonPath("$.purpose").value("Home renovation"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.loanAccountNumber").value((Object) null))
                .andExpect(jsonPath("$.requiredDocuments.length()").value(4))
                .andExpect(jsonPath("$.createdAt").value("2026-12-07T10:20:00Z"));

        ArgumentCaptor<CreateLoanApplicationRequest> captor = ArgumentCaptor
                .forClass(CreateLoanApplicationRequest.class);
        verify(applicationService).createApplication(captor.capture());
        assertThat(captor.getValue().profileId()).isEqualTo(LoanTestData.PROFILE_ID);
        assertThat(captor.getValue().productId()).isEqualTo("PL-001");
        assertThat(captor.getValue().requestedAmount()).isEqualByComparingTo("800000");
        assertThat(captor.getValue().tenureMonths()).isEqualTo(36);
        assertThat(captor.getValue().purpose()).isEqualTo("Home renovation");
    }

    @Test
    void purposeIsOptional() throws Exception {
        when(applicationService.createApplication(any()))
                .thenReturn(LoanTestData.applicationResponse(ApplicationStatus.DRAFT, null));
        Map<String, Object> body = createBody();
        body.remove("purpose");

        create(KEY, body).andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"profileId", "productId", "requestedAmount", "tenureMonths"})
    void missingMandatoryFieldReturns400(String field) throws Exception {
        Map<String, Object> body = createBody();
        body.remove(field);

        create(KEY, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value(field + " is mandatory"));

        verifyNoInteractions(applicationService);
    }

    @Test
    void blankProductIdReturns400() throws Exception {
        Map<String, Object> body = createBody();
        body.put("productId", "  ");

        create(KEY, body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("productId is mandatory"));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void nonPositiveAmountReturns400(int amount) throws Exception {
        Map<String, Object> body = createBody();
        body.put("requestedAmount", amount);

        create(KEY, body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("requestedAmount must be positive"));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void nonPositiveTenureReturns400(int tenure) throws Exception {
        Map<String, Object> body = createBody();
        body.put("tenureMonths", tenure);

        create(KEY, body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("tenureMonths must be positive"));
    }

    @Test
    void smallestPositiveAmountAndTenureOfOneAreAcceptedByValidation() throws Exception {
        when(applicationService.createApplication(any()))
                .thenReturn(LoanTestData.applicationResponse(ApplicationStatus.DRAFT, null));
        Map<String, Object> body = createBody();
        body.put("requestedAmount", 0.01);
        body.put("tenureMonths", 1);

        create(KEY, body).andExpect(status().isCreated());
    }

    @Test
    void nonUuidProfileIdReturns400() throws Exception {
        Map<String, Object> body = createBody();
        body.put("profileId", "nope");

        create(KEY, body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed request body"));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        create(KEY, "{\"profileId\":")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Malformed request body"));

        verifyNoInteractions(applicationService);
    }

    @Test
    void unknownProfileReturns404() throws Exception {
        when(applicationService.createApplication(any())).thenThrow(new ProfileNotFoundException());

        create(KEY, createBody())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Profile not found"));
    }

    @Test
    void unknownProductReturns404() throws Exception {
        when(applicationService.createApplication(any())).thenThrow(new LoanProductNotFoundException());

        create(KEY, createBody())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Product not found"));
    }

    @Test
    void amountOutsideTheProductRangeReturns400() throws Exception {
        when(applicationService.createApplication(any())).thenThrow(
                new InvalidLoanRequestException("requestedAmount must be between 50000 and 2000000"));

        create(KEY, createBody())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("requestedAmount must be between 50000 and 2000000"));
    }

    @Test
    void createWithoutKeyOrWithInvalidKeyReturns401() throws Exception {
        create(null, createBody()).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Missing or invalid API key"));
        create(INVALID_KEY, createBody()).andExpect(status().isUnauthorized());

        verifyNoInteractions(applicationService);
    }

    // ---- POST /loan-applications/{id}/submit ----

    @Test
    void submitReturns200WithSubmittedStatus() throws Exception {
        when(applicationService.submit(APPLICATION_ID))
                .thenReturn(LoanTestData.applicationResponse(ApplicationStatus.SUBMITTED, null));

        submit(SUBMIT, KEY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationId").value(APPLICATION_ID.toString()))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.loanAccountNumber").value((Object) null));
    }

    @Test
    void submitIgnoresAnyRequestBody() throws Exception {
        when(applicationService.submit(APPLICATION_ID))
                .thenReturn(LoanTestData.applicationResponse(ApplicationStatus.SUBMITTED, null));

        mockMvc.perform(post(SUBMIT).header("x-api-key", KEY).contentType(MediaType.APPLICATION_JSON)
                .content("{\"anything\":true}"))
                .andExpect(status().isOk());
    }

    @Test
    void submitOfAnUnknownApplicationReturns404() throws Exception {
        when(applicationService.submit(APPLICATION_ID)).thenThrow(new ApplicationNotFoundException());

        submit(SUBMIT, KEY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Application not found"));
    }

    @Test
    void submitWithMissingDocumentsReturns409() throws Exception {
        when(applicationService.submit(APPLICATION_ID))
                .thenThrow(new DocumentsMissingException(List.of("ADDRESS_PROOF")));

        submit(SUBMIT, KEY)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DOCUMENTS_MISSING"))
                .andExpect(jsonPath("$.message").value("Missing documents - ADDRESS_PROOF"));
    }

    @Test
    void submitOfANonDraftApplicationReturns409() throws Exception {
        when(applicationService.submit(APPLICATION_ID)).thenThrow(new ApplicationNotDraftException());

        submit(SUBMIT, KEY)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("APPLICATION_NOT_DRAFT"))
                .andExpect(jsonPath("$.message").value("Application is not in DRAFT"));
    }

    @Test
    void submitWithANonUuidIdReturns400() throws Exception {
        submit("/loan-applications/not-a-uuid/submit", KEY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("applicationId is invalid"));

        verifyNoInteractions(applicationService);
    }

    @Test
    void submitWithoutKeyOrWithInvalidKeyReturns401() throws Exception {
        submit(SUBMIT, null).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        submit(SUBMIT, INVALID_KEY).andExpect(status().isUnauthorized());

        verifyNoInteractions(applicationService);
    }

    // ---- POST /loan-applications/{id}/documents ----

    @Test
    void uploadReturns201WithThePendingDocument() throws Exception {
        when(documentService.upload(any(), any(), any())).thenReturn(documentResponse());

        upload(KEY, pdf(), "SALARY_SLIP")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentId").value(LoanTestData.DOCUMENT_ID.toString()))
                .andExpect(jsonPath("$.applicationId").value(APPLICATION_ID.toString()))
                .andExpect(jsonPath("$.documentType").value("SALARY_SLIP"))
                .andExpect(jsonPath("$.fileName").value("salary-nov-2026.pdf"))
                .andExpect(jsonPath("$.validationStatus").value("PENDING"))
                .andExpect(jsonPath("$.uploadedAt").value("2026-12-07T10:25:00Z"));

        verify(documentService).upload(org.mockito.ArgumentMatchers.eq(APPLICATION_ID),
                org.mockito.ArgumentMatchers.eq(DocumentType.SALARY_SLIP), any());
    }

    @ParameterizedTest
    @EnumSource(DocumentType.class)
    void everyDocumentTypeIsAccepted(DocumentType type) throws Exception {
        when(documentService.upload(any(), any(), any())).thenReturn(documentResponse());

        upload(KEY, pdf(), type.name()).andExpect(status().isCreated());
    }

    @Test
    void missingFilePartReturns400() throws Exception {
        upload(KEY, null, "SALARY_SLIP")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("file is mandatory"));

        verifyNoInteractions(documentService);
    }

    @Test
    void missingDocumentTypeReturns400() throws Exception {
        upload(KEY, pdf(), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("documentType is mandatory"));

        verifyNoInteractions(documentService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"PASSPORT", "salary_slip", ""})
    void invalidDocumentTypeReturns400(String type) throws Exception {
        upload(KEY, pdf(), type)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        verifyNoInteractions(documentService);
    }

    @Test
    void anEmptyFileReturns400() throws Exception {
        when(documentService.upload(any(), any(), any()))
                .thenThrow(new InvalidLoanRequestException("file is mandatory"));

        upload(KEY, new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]), "ID_PROOF")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("file is mandatory"));
    }

    @Test
    void aJsonBodyInsteadOfMultipartIsRejectedWithTheErrorShape() throws Exception {
        mockMvc.perform(post(UPLOAD).header("x-api-key", KEY).contentType(MediaType.APPLICATION_JSON)
                .content("{\"documentType\":\"ID_PROOF\"}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));

        verifyNoInteractions(documentService);
    }

    @Test
    void uploadToAnUnknownApplicationReturns404() throws Exception {
        when(documentService.upload(any(), any(), any())).thenThrow(new ApplicationNotFoundException());

        upload(KEY, pdf(), "ID_PROOF")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Application not found"));
    }

    @Test
    void uploadWithANonUuidApplicationIdReturns400() throws Exception {
        upload("/loan-applications/not-a-uuid/documents", KEY, pdf(), "ID_PROOF")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("applicationId is invalid"));

        verifyNoInteractions(documentService);
    }

    @Test
    void anOversizedUploadReturns413WithTheErrorShape() throws Exception {
        when(documentService.upload(any(), any(), any())).thenThrow(new MaxUploadSizeExceededException(10));

        upload(KEY, pdf(), "ID_PROOF")
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"))
                .andExpect(jsonPath("$.message").value("Uploaded file is too large"));
    }

    @Test
    void uploadWithoutKeyOrWithInvalidKeyReturns401() throws Exception {
        upload(null, pdf(), "ID_PROOF").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        upload(INVALID_KEY, pdf(), "ID_PROOF").andExpect(status().isUnauthorized());

        verifyNoInteractions(documentService);
    }
}

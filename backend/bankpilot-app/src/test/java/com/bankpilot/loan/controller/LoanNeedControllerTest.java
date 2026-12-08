package com.bankpilot.loan.controller;

import static com.bankpilot.loan.controller.LoanControllerTestSupport.INVALID_KEY;
import static com.bankpilot.loan.controller.LoanControllerTestSupport.KEY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bankpilot.auth.service.AuthService;
import com.bankpilot.loan.LoanTestData;
import com.bankpilot.loan.dto.AnalyzeNeedRequest;
import com.bankpilot.loan.dto.EligibilityLevel;
import com.bankpilot.loan.dto.EstimatedOffer;
import com.bankpilot.loan.dto.NeedAnalysisResponse;
import com.bankpilot.loan.entity.LoanCategory;
import com.bankpilot.loan.service.LoanNeedAnalysisService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(LoanNeedController.class)
class LoanNeedControllerTest {

    private static final String PATH = "/loan-needs/analyze";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockBean
    private LoanNeedAnalysisService analysisService;
    @MockBean
    private AuthService authService;

    @BeforeEach
    void stubApiKeys() {
        LoanControllerTestSupport.stubApiKeys(authService);
    }

    private static Map<String, Object> body() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("profileId", LoanTestData.PROFILE_ID.toString());
        body.put("description", "I need funds for a home renovation");
        body.put("monthlyIncome", 85000);
        body.put("requestedAmount", 800000);
        return body;
    }

    private static NeedAnalysisResponse analysis() {
        return new NeedAnalysisResponse(LoanCategory.PERSONAL, LoanTestData.productResponse(),
                LoanTestData.PERSONAL_DOCUMENTS, EligibilityLevel.LIKELY_ELIGIBLE,
                new EstimatedOffer(new BigDecimal("800000.00"), new BigDecimal("10.50"), 36,
                        new BigDecimal("26000.50")),
                List.of("Need described as renovation maps to a personal loan.",
                        "Monthly income of 85000 exceeds product minimum of 25000."));
    }

    private ResultActions send(String key, Object content) throws Exception {
        MockHttpServletRequestBuilder request = post(PATH).contentType(MediaType.APPLICATION_JSON)
                .content(content instanceof String raw ? raw : objectMapper.writeValueAsString(content));
        if (key != null) {
            request.header("x-api-key", key);
        }
        return mockMvc.perform(request);
    }

    @Test
    void analyzeReturns200WithEveryContractField() throws Exception {
        when(analysisService.analyze(any())).thenReturn(analysis());

        send(KEY, body())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestedCategory").value("PERSONAL"))
                .andExpect(jsonPath("$.suggestedProduct.productId").value("PL-001"))
                .andExpect(jsonPath("$.suggestedProduct.name").value("BankPilot Personal Loan"))
                .andExpect(jsonPath("$.requiredDocuments.length()").value(4))
                .andExpect(jsonPath("$.requiredDocuments[2]").value("SALARY_SLIP"))
                .andExpect(jsonPath("$.eligibility").value("LIKELY_ELIGIBLE"))
                .andExpect(jsonPath("$.estimatedOffer.amount").value(800000.0))
                .andExpect(jsonPath("$.estimatedOffer.interestRate").value(10.5))
                .andExpect(jsonPath("$.estimatedOffer.tenureMonths").value(36))
                .andExpect(jsonPath("$.estimatedOffer.emi").value(26000.5))
                .andExpect(jsonPath("$.reasons.length()").value(2));

        ArgumentCaptor<AnalyzeNeedRequest> captor = ArgumentCaptor.forClass(AnalyzeNeedRequest.class);
        verify(analysisService).analyze(captor.capture());
        assertThat(captor.getValue().profileId()).isEqualTo(LoanTestData.PROFILE_ID);
        assertThat(captor.getValue().description()).isEqualTo("I need funds for a home renovation");
        assertThat(captor.getValue().monthlyIncome()).isEqualByComparingTo("85000");
        assertThat(captor.getValue().requestedAmount()).isEqualByComparingTo("800000");
    }

    @Test
    void onlyMandatoryFieldsAreAccepted() throws Exception {
        when(analysisService.analyze(any())).thenReturn(analysis());
        Map<String, Object> body = body();
        body.remove("monthlyIncome");
        body.remove("requestedAmount");

        send(KEY, body).andExpect(status().isOk());

        ArgumentCaptor<AnalyzeNeedRequest> captor = ArgumentCaptor.forClass(AnalyzeNeedRequest.class);
        verify(analysisService).analyze(captor.capture());
        assertThat(captor.getValue().monthlyIncome()).isNull();
        assertThat(captor.getValue().requestedAmount()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"profileId", "description"})
    void missingMandatoryFieldReturns400(String field) throws Exception {
        Map<String, Object> body = body();
        body.remove(field);

        send(KEY, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value(field + " is mandatory"));

        verifyNoInteractions(analysisService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void blankDescriptionReturns400(String description) throws Exception {
        Map<String, Object> body = body();
        body.put("description", description);

        send(KEY, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("description is mandatory"));
    }

    @Test
    void descriptionBoundaryIs2000Characters() throws Exception {
        when(analysisService.analyze(any())).thenReturn(analysis());
        Map<String, Object> body = body();

        body.put("description", "a".repeat(2000));
        send(KEY, body).andExpect(status().isOk());

        body.put("description", "a".repeat(2001));
        send(KEY, body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("description must be at most 2000 characters"));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void nonPositiveIncomeOrAmountReturns400(int value) throws Exception {
        Map<String, Object> income = body();
        income.put("monthlyIncome", value);
        send(KEY, income).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("monthlyIncome must be positive"));

        Map<String, Object> amount = body();
        amount.put("requestedAmount", value);
        send(KEY, amount).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("requestedAmount must be positive"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"monthlyIncome", "requestedAmount"})
    void absurdlyLargeExponentReturns400WithoutCallingTheService(String field) throws Exception {
        String json = "{\"profileId\":\"" + LoanTestData.PROFILE_ID
                + "\",\"description\":\"home renovation\",\"" + field + "\":1e999999999}";

        send(KEY, json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message")
                        .value(field + " must have at most 13 integer digits and 2 decimals"));

        verifyNoInteractions(analysisService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"monthlyIncome", "requestedAmount"})
    void precisionBoundariesAreEnforced(String field) throws Exception {
        when(analysisService.analyze(any())).thenReturn(analysis());
        Map<String, Object> body = body();

        body.put(field, new BigDecimal("9999999999999.99"));
        send(KEY, body).andExpect(status().isOk());

        body.put(field, new BigDecimal("10000000000000"));
        send(KEY, body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value(field + " must have at most 13 integer digits and 2 decimals"));

        body.put(field, new BigDecimal("1.001"));
        send(KEY, body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value(field + " must have at most 13 integer digits and 2 decimals"));
    }

    @Test
    void nonUuidProfileIdReturns400AsAMalformedBody() throws Exception {
        Map<String, Object> body = body();
        body.put("profileId", "not-a-uuid");

        send(KEY, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Malformed request body"));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        send(KEY, "{\"profileId\": ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Malformed request body"));

        verifyNoInteractions(analysisService);
    }

    @Test
    void emptyBodyReturns400() throws Exception {
        send(KEY, "").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void missingApiKeyReturns401() throws Exception {
        send(null, body())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Missing or invalid API key"));

        verifyNoInteractions(analysisService);
    }

    @Test
    void invalidApiKeyReturns401() throws Exception {
        send(INVALID_KEY, body()).andExpect(status().isUnauthorized());

        verifyNoInteractions(analysisService);
    }
}

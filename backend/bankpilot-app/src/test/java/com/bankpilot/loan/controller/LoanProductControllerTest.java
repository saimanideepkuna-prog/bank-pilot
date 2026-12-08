package com.bankpilot.loan.controller;

import static com.bankpilot.loan.controller.LoanControllerTestSupport.INVALID_KEY;
import static com.bankpilot.loan.controller.LoanControllerTestSupport.KEY;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bankpilot.auth.service.AuthService;
import com.bankpilot.loan.LoanTestData;
import com.bankpilot.loan.entity.LoanCategory;
import com.bankpilot.loan.service.LoanProductService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LoanProductController.class)
class LoanProductControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private LoanProductService loanProductService;
    @MockBean
    private AuthService authService;

    @BeforeEach
    void stubApiKeys() {
        LoanControllerTestSupport.stubApiKeys(authService);
    }

    @Test
    void listReturns200WithEveryContractField() throws Exception {
        when(loanProductService.listProducts(null)).thenReturn(List.of(LoanTestData.productResponse()));

        mockMvc.perform(get("/loan-products").header("x-api-key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].productId").value("PL-001"))
                .andExpect(jsonPath("$[0].name").value("BankPilot Personal Loan"))
                .andExpect(jsonPath("$[0].category").value("PERSONAL"))
                .andExpect(jsonPath("$[0].minAmount").value(50000))
                .andExpect(jsonPath("$[0].maxAmount").value(2000000))
                .andExpect(jsonPath("$[0].interestRateFrom").value(10.5))
                .andExpect(jsonPath("$[0].interestRateTo").value(14.5))
                .andExpect(jsonPath("$[0].processingFeePercent").value(1.5))
                .andExpect(jsonPath("$[0].prepaymentTerms").value("No charges after 6 months"))
                .andExpect(jsonPath("$[0].collateralRequired").value(false))
                .andExpect(jsonPath("$[0].minMonthlyIncome").value(25000))
                .andExpect(jsonPath("$[0].requiredDocuments[0]").value("ID_PROOF"))
                .andExpect(jsonPath("$[0].requiredDocuments.length()").value(4));
    }

    @Test
    void categoryQueryParameterIsPassedAsAFilter() throws Exception {
        when(loanProductService.listProducts(LoanCategory.PERSONAL))
                .thenReturn(List.of(LoanTestData.productResponse()));

        mockMvc.perform(get("/loan-products").param("category", "PERSONAL").header("x-api-key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].category").value("PERSONAL"));

        verify(loanProductService).listProducts(LoanCategory.PERSONAL);
    }

    @ParameterizedTest
    @EnumSource(LoanCategory.class)
    void everyContractCategoryIsAccepted(LoanCategory category) throws Exception {
        when(loanProductService.listProducts(category)).thenReturn(List.of());

        mockMvc.perform(get("/loan-products").param("category", category.name()).header("x-api-key", KEY))
                .andExpect(status().isOk());

        verify(loanProductService).listProducts(category);
    }

    @Test
    void noMatchingProductsGivesAnEmptyArray() throws Exception {
        when(loanProductService.listProducts(LoanCategory.EDUCATION)).thenReturn(List.of());

        mockMvc.perform(get("/loan-products").param("category", "EDUCATION").header("x-api-key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"FOO", "personal", "Personal", "ALL"})
    void anInvalidCategoryReturns400(String category) throws Exception {
        mockMvc.perform(get("/loan-products").param("category", category).header("x-api-key", KEY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("category is invalid"));

        verifyNoInteractions(loanProductService);
    }

    @Test
    void anEmptyCategoryIsTreatedAsNoFilter() throws Exception {
        when(loanProductService.listProducts(null)).thenReturn(List.of(LoanTestData.productResponse()));

        mockMvc.perform(get("/loan-products").param("category", "").header("x-api-key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void missingApiKeyReturns401WithoutCallingTheService() throws Exception {
        mockMvc.perform(get("/loan-products"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Missing or invalid API key"));

        verifyNoInteractions(loanProductService);
    }

    @Test
    void invalidApiKeyReturns401WithoutCallingTheService() throws Exception {
        mockMvc.perform(get("/loan-products").header("x-api-key", INVALID_KEY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        verifyNoInteractions(loanProductService);
    }
}

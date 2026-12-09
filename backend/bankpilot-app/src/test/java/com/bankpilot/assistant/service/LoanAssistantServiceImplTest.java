package com.bankpilot.assistant.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bankpilot.assistant.dto.AssistantChatMessage;
import com.bankpilot.assistant.dto.AssistantChatRequest;
import com.bankpilot.assistant.dto.AssistantChatResponse;
import com.bankpilot.assistant.dto.AssistantLoanProduct;
import com.bankpilot.assistant.dto.AssistantRole;
import com.bankpilot.assistant.dto.PythonAssistantRequest;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LoanAssistantServiceImplTest {

    @Mock
    private LoanCatalogue loanCatalogue;
    @Mock
    private PythonAssistantClient pythonAssistantClient;

    private LoanAssistantServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new LoanAssistantServiceImpl(loanCatalogue, pythonAssistantClient);
    }

    @Test
    void forwardsConsentHistoryAndCurrentProductCatalogueToPython() {
        List<AssistantLoanProduct> products = List.of(personalLoan());
        when(loanCatalogue.currentProducts()).thenReturn(products);
        AssistantChatResponse expected = new AssistantChatResponse("A personal loan may fit.", "llama-test-model");
        when(pythonAssistantClient.chat(any(PythonAssistantRequest.class))).thenReturn(expected);
        AssistantChatRequest request = new AssistantChatRequest(
                "I need a 5 lakh renovation loan.",
                List.of(new AssistantChatMessage(AssistantRole.USER, "Can I apply?")),
                true);

        AssistantChatResponse response = service.chat(request);

        assertThat(response).isEqualTo(expected);
        ArgumentCaptor<PythonAssistantRequest> requestCaptor =
                ArgumentCaptor.forClass(PythonAssistantRequest.class);
        verify(pythonAssistantClient).chat(requestCaptor.capture());
        PythonAssistantRequest forwarded = requestCaptor.getValue();
        assertThat(forwarded.message()).isEqualTo(request.message());
        assertThat(forwarded.history()).isEqualTo(request.history());
        assertThat(forwarded.groqConsent()).isTrue();
        assertThat(forwarded.products()).containsExactlyElementsOf(products);
    }

    @Test
    void forwardsAnEmptyCatalogueWithoutInventingProducts() {
        when(loanCatalogue.currentProducts()).thenReturn(List.of());
        when(pythonAssistantClient.chat(any(PythonAssistantRequest.class)))
                .thenReturn(new AssistantChatResponse("No current products are available.", "llama-test-model"));

        service.chat(new AssistantChatRequest("What loans are available?", List.of(), true));

        ArgumentCaptor<PythonAssistantRequest> requestCaptor =
                ArgumentCaptor.forClass(PythonAssistantRequest.class);
        verify(pythonAssistantClient).chat(requestCaptor.capture());
        assertThat(requestCaptor.getValue().products()).isEmpty();
    }

    private static AssistantLoanProduct personalLoan() {
        return new AssistantLoanProduct(
                "BankPilot Personal Loan",
                "PERSONAL",
                new BigDecimal("50000"),
                new BigDecimal("2000000"),
                new BigDecimal("10.5"),
                new BigDecimal("14.5"),
                new BigDecimal("1.5"),
                "No charges after 6 months",
                false,
                new BigDecimal("25000"),
                List.of("ID_PROOF", "ADDRESS_PROOF", "SALARY_SLIP", "BANK_STATEMENT"));
    }
}

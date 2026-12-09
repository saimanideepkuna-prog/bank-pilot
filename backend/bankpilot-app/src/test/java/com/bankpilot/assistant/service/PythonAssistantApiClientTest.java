package com.bankpilot.assistant.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.bankpilot.assistant.dto.AssistantChatMessage;
import com.bankpilot.assistant.dto.AssistantLoanProduct;
import com.bankpilot.assistant.dto.AssistantRole;
import com.bankpilot.assistant.dto.PythonAssistantRequest;
import com.bankpilot.assistant.dto.AssistantChatResponse;
import com.bankpilot.assistant.exception.AssistantUnavailableException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class PythonAssistantApiClientTest {

    private static final String PYTHON_CHAT_URL = "http://assistant.test/internal/chat";

    private MockRestServiceServer server;
    private PythonAssistantApiClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new PythonAssistantApiClient(builder, "http://assistant.test", "test-service-token");
    }

    @Test
    void forwardsTheValidatedRequestToPythonAndReturnsItsReply() {
        server.expect(requestTo(PYTHON_CHAT_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Assistant-Service-Token", "test-service-token"))
                .andExpect(jsonPath("$.message").value("I need a 5 lakh personal loan."))
                .andExpect(jsonPath("$.groqConsent").value(true))
                .andExpect(jsonPath("$.history[0].role").value("USER"))
                .andExpect(jsonPath("$.products[0].name").value("BankPilot Personal Loan"))
                .andRespond(withSuccess(
                        """
                        {"reply":"A personal loan may fit.","model":"llama-test-model"}
                        """,
                        MediaType.APPLICATION_JSON));

        AssistantChatResponse response = client.chat(request());

        assertThat(response.reply()).isEqualTo("A personal loan may fit.");
        assertThat(response.model()).isEqualTo("llama-test-model");
        server.verify();
    }

    @Test
    void refusesToCallPythonWithoutAnInternalServiceToken() {
        PythonAssistantApiClient unconfigured =
                new PythonAssistantApiClient(RestClient.builder(), "http://assistant.test", " ");

        assertThatThrownBy(() -> unconfigured.chat(request()))
                .isInstanceOf(AssistantUnavailableException.class);
        server.verify();
    }

    @Test
    void mapsPythonServiceErrorsToSafeUnavailableException() {
        server.expect(requestTo(PYTHON_CHAT_URL))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE)
                        .body("internal service details")
                        .contentType(MediaType.TEXT_PLAIN));

        assertThatThrownBy(() -> client.chat(request()))
                .isInstanceOf(AssistantUnavailableException.class)
                .hasMessage("AI assistant is temporarily unavailable")
                .hasNoCause();
        server.verify();
    }

    @Test
    void rejectsAnIncompletePythonResponse() {
        server.expect(requestTo(PYTHON_CHAT_URL))
                .andRespond(withSuccess(
                        """
                        {"reply":" ","model":"llama-test-model"}
                        """,
                        MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.chat(request()))
                .isInstanceOf(AssistantUnavailableException.class);
        server.verify();
    }

    @Test
    void mapsPythonServiceNetworkErrorsToUnavailableException() {
        server.expect(requestTo(PYTHON_CHAT_URL))
                .andRespond(request -> {
                    throw new ResourceAccessException("assistant service offline");
                });

        assertThatThrownBy(() -> client.chat(request()))
                .isInstanceOf(AssistantUnavailableException.class)
                .hasNoCause();
        server.verify();
    }

    private static PythonAssistantRequest request() {
        return new PythonAssistantRequest(
                "I need a 5 lakh personal loan.",
                List.of(new AssistantChatMessage(AssistantRole.USER, "Can I apply?")),
                true,
                List.of(new AssistantLoanProduct(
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
                        List.of("ID_PROOF", "SALARY_SLIP"))));
    }
}

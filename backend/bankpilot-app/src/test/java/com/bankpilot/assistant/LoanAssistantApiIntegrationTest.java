package com.bankpilot.assistant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bankpilot.assistant.dto.AssistantChatResponse;
import com.bankpilot.assistant.dto.PythonAssistantRequest;
import com.bankpilot.assistant.service.PythonAssistantClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class LoanAssistantApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockBean
    private PythonAssistantClient pythonAssistantClient;

    private String apiKey;

    @BeforeEach
    void registerCustomer() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String body = objectMapper.writeValueAsString(Map.of(
                "userType", "CUSTOMER",
                "name", "Assistant Test Customer",
                "email", "assistant-" + suffix + "@example.com",
                "phone", "+919876543210",
                "username", "assistant-" + suffix,
                "password", "Integ@Pass-9876"));
        String response = mockMvc.perform(post("/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode registered = objectMapper.readTree(response);
        apiKey = registered.get("apiKey").asText();
    }

    @Test
    void authenticatedCustomerCanChatWithTheAssistant() throws Exception {
        when(pythonAssistantClient.chat(any(PythonAssistantRequest.class)))
                .thenReturn(new AssistantChatResponse("A personal loan may fit this need.", "llama-test-model"));

        mockMvc.perform(post("/loan-assistant/chat")
                        .header("x-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(chatRequest(true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("A personal loan may fit this need."))
                .andExpect(jsonPath("$.model").value("llama-test-model"));

        verify(pythonAssistantClient).chat(any(PythonAssistantRequest.class));
    }

    @Test
    void requestWithoutExplicitGroqConsentIsRejected() throws Exception {
        mockMvc.perform(post("/loan-assistant/chat")
                        .header("x-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(chatRequest(false)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void missingMessageIsRejectedBeforeForwardingToPython() throws Exception {
        mockMvc.perform(post("/loan-assistant/chat")
                        .header("x-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "history", new Object[0],
                                "groqConsent", true))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        verify(pythonAssistantClient, never()).chat(any(PythonAssistantRequest.class));
    }

    @Test
    void malformedJsonIsRejectedBeforeForwardingToPython() throws Exception {
        mockMvc.perform(post("/loan-assistant/chat")
                        .header("x-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{broken"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed request body"));

        verify(pythonAssistantClient, never()).chat(any(PythonAssistantRequest.class));
    }

    @Test
    void rejectsMessagesBeyondTheDocumentedMaximumLength() throws Exception {
        String request = objectMapper.writeValueAsString(Map.of(
                "message", "a".repeat(2001),
                "history", new Object[0],
                "groqConsent", true));

        mockMvc.perform(post("/loan-assistant/chat")
                        .header("x-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        verify(pythonAssistantClient, never()).chat(any(PythonAssistantRequest.class));
    }

    @Test
    void rejectsConversationHistoryBeyondTheDocumentedMaximum() throws Exception {
        Map<String, Object> requestBody = Map.of(
                "message", "Can I apply?",
                "history", java.util.Collections.nCopies(13, Map.of("role", "USER", "content", "Earlier question")),
                "groqConsent", true);

        mockMvc.perform(post("/loan-assistant/chat")
                        .header("x-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestBody)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        verify(pythonAssistantClient, never()).chat(any(PythonAssistantRequest.class));
    }

    @Test
    void endpointRequiresTheExistingApiKeyAuthentication() throws Exception {
        mockMvc.perform(post("/loan-assistant/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(chatRequest(true)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    private String chatRequest(boolean consent) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "message", "I want a 5 lakh personal loan for a kitchen renovation.",
                "history", new Object[0],
                "groqConsent", consent));
    }
}

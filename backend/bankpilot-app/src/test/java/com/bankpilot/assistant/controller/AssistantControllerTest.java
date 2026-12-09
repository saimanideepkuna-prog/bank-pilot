package com.bankpilot.assistant.controller;

import com.bankpilot.assistant.dto.ChatRequest;
import com.bankpilot.assistant.dto.ChatResponse;
import com.bankpilot.assistant.service.GroqChatService;
import com.bankpilot.auth.dto.UserResponse;
import com.bankpilot.auth.entity.UserType;
import com.bankpilot.auth.exception.UnauthorizedException;
import com.bankpilot.auth.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AssistantController.class)
class AssistantControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private GroqChatService groqChatService;

    @MockBean
    private AuthService authService;

    private static final String VALID_API_KEY = "test-key-12345";

    @BeforeEach
    void stubApiKeys() {
        when(authService.resolveApiKey(VALID_API_KEY)).thenReturn(
                new UserResponse(UUID.randomUUID(), UserType.CUSTOMER, "test.user",
                        "Test User", "test@example.com", "+919876543210", null, UUID.randomUUID())
        );
        when(authService.resolveApiKey(isNull())).thenThrow(new UnauthorizedException());
    }

    @Test
    void chat_shouldReturnResponse_whenRequestIsValid() throws Exception {
        ChatRequest request = new ChatRequest("What is a home loan?", List.of());
        ChatResponse response = new ChatResponse("A home loan is a financial product...", "openai/gpt-oss-20b");

        when(groqChatService.getChatCompletion(any(ChatRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/assistant/chat")
                        .header("x-api-key", VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("A home loan is a financial product..."))
                .andExpect(jsonPath("$.model").value("openai/gpt-oss-20b"));
    }

    @Test
    void chat_shouldReturnBadRequest_whenMessageIsBlank() throws Exception {
        ChatRequest request = new ChatRequest("   ", List.of());

        mockMvc.perform(post("/api/v1/assistant/chat")
                        .header("x-api-key", VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void chat_shouldReturnBadRequest_whenMessageIsTooLong() throws Exception {
        String longMessage = "a".repeat(2001);
        ChatRequest request = new ChatRequest(longMessage, List.of());

        mockMvc.perform(post("/api/v1/assistant/chat")
                        .header("x-api-key", VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void chat_shouldReturnBadRequest_whenMessageIsNull() throws Exception {
        String json = "{\"history\": []}";

        mockMvc.perform(post("/api/v1/assistant/chat")
                        .header("x-api-key", VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    void chat_shouldAcceptEmptyHistory() throws Exception {
        ChatRequest request = new ChatRequest("Hello", List.of());
        ChatResponse response = new ChatResponse("Hi there!", "openai/gpt-oss-20b");

        when(groqChatService.getChatCompletion(any(ChatRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/assistant/chat")
                        .header("x-api-key", VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    @Test
    void chat_shouldAcceptNullHistory() throws Exception {
        String json = "{\"message\": \"Hello\"}";
        ChatResponse response = new ChatResponse("Hi there!", "openai/gpt-oss-20b");

        when(groqChatService.getChatCompletion(any(ChatRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/assistant/chat")
                        .header("x-api-key", VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());
    }
}

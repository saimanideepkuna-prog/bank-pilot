package com.bankpilot.assistant.service;

import com.bankpilot.assistant.dto.*;
import com.bankpilot.assistant.exception.GroqApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class GroqChatServiceTest {

    @Mock
    private RestTemplate restTemplate;

    @Mock
    private TextRedactionService redactionService;

    private GroqChatService service;

    private static final String API_KEY = "test-api-key";
    private static final String MODEL = "openai/gpt-oss-20b";

    @BeforeEach
    void setUp() {
        service = new GroqChatService(restTemplate, redactionService, API_KEY, MODEL);
        lenient().when(redactionService.redact(anyString())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void getChatCompletion_shouldReturnResponse_whenApiCallSucceeds() {
        ChatRequest request = new ChatRequest("What is a home loan?", List.of());

        GroqMessage responseMessage = new GroqMessage("assistant", "A home loan is...");
        GroqChoice choice = new GroqChoice(responseMessage);
        GroqChatCompletionResponse groqResponse = new GroqChatCompletionResponse(List.of(choice), MODEL);

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(GroqChatCompletionResponse.class)
        )).thenReturn(ResponseEntity.ok(groqResponse));

        ChatResponse result = service.getChatCompletion(request);

        assertThat(result.reply()).isEqualTo("A home loan is...");
        assertThat(result.model()).isEqualTo(MODEL);
    }

    @Test
    void getChatCompletion_shouldIncludeSystemPrompt() {
        ChatRequest request = new ChatRequest("Hello", List.of());

        GroqMessage responseMessage = new GroqMessage("assistant", "Hi there!");
        GroqChoice choice = new GroqChoice(responseMessage);
        GroqChatCompletionResponse groqResponse = new GroqChatCompletionResponse(List.of(choice), MODEL);

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(GroqChatCompletionResponse.class)
        )).thenReturn(ResponseEntity.ok(groqResponse));

        service.getChatCompletion(request);

        @SuppressWarnings("rawtypes")
        ArgumentCaptor<HttpEntity> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(anyString(), eq(HttpMethod.POST), entityCaptor.capture(), eq(GroqChatCompletionResponse.class));

        @SuppressWarnings("unchecked")
        HttpEntity<GroqChatCompletionRequest> capturedEntity = (HttpEntity<GroqChatCompletionRequest>) entityCaptor.getValue();
        GroqChatCompletionRequest capturedRequest = capturedEntity.getBody();

        assertThat(capturedRequest).isNotNull();
        assertThat(capturedRequest.messages()).isNotEmpty();
        assertThat(capturedRequest.messages().get(0).role()).isEqualTo("system");
        assertThat(capturedRequest.messages().get(0).content()).contains("Loan360 AI");
    }

    @Test
    void getChatCompletion_shouldIncludeHistory() {
        List<ChatHistoryEntry> history = List.of(
                new ChatHistoryEntry("user", "Hi"),
                new ChatHistoryEntry("assistant", "Hello!")
        );
        ChatRequest request = new ChatRequest("What documents?", history);

        GroqMessage responseMessage = new GroqMessage("assistant", "You need...");
        GroqChoice choice = new GroqChoice(responseMessage);
        GroqChatCompletionResponse groqResponse = new GroqChatCompletionResponse(List.of(choice), MODEL);

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(GroqChatCompletionResponse.class)
        )).thenReturn(ResponseEntity.ok(groqResponse));

        service.getChatCompletion(request);

        @SuppressWarnings("rawtypes")
        ArgumentCaptor<HttpEntity> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(anyString(), eq(HttpMethod.POST), entityCaptor.capture(), eq(GroqChatCompletionResponse.class));

        @SuppressWarnings("unchecked")
        HttpEntity<GroqChatCompletionRequest> capturedEntity = (HttpEntity<GroqChatCompletionRequest>) entityCaptor.getValue();
        GroqChatCompletionRequest capturedRequest = capturedEntity.getBody();

        assertThat(capturedRequest).isNotNull();
        assertThat(capturedRequest.messages()).hasSizeGreaterThanOrEqualTo(4); // system + 2 history + user message
    }

    @Test
    void getChatCompletion_shouldRedactMessages() {
        ChatRequest request = new ChatRequest("My email is test@test.com", List.of());

        when(redactionService.redact("My email is test@test.com")).thenReturn("My email is [REDACTED]");

        GroqMessage responseMessage = new GroqMessage("assistant", "Response");
        GroqChoice choice = new GroqChoice(responseMessage);
        GroqChatCompletionResponse groqResponse = new GroqChatCompletionResponse(List.of(choice), MODEL);

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(GroqChatCompletionResponse.class)
        )).thenReturn(ResponseEntity.ok(groqResponse));

        service.getChatCompletion(request);

        verify(redactionService).redact("My email is test@test.com");
    }

    @Test
    void getChatCompletion_shouldThrowException_whenApiKeyIsMissing() {
        GroqChatService serviceWithoutKey = new GroqChatService(restTemplate, redactionService, "", MODEL);
        ChatRequest request = new ChatRequest("Hello", List.of());

        assertThatThrownBy(() -> serviceWithoutKey.getChatCompletion(request))
                .isInstanceOf(GroqApiException.class)
                .hasMessageContaining("GROQ API key is not configured");
    }

    @Test
    void getChatCompletion_shouldThrowException_whenResponseIsEmpty() {
        ChatRequest request = new ChatRequest("Hello", List.of());

        GroqChatCompletionResponse groqResponse = new GroqChatCompletionResponse(List.of(), MODEL);

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(GroqChatCompletionResponse.class)
        )).thenReturn(ResponseEntity.ok(groqResponse));

        assertThatThrownBy(() -> service.getChatCompletion(request))
                .isInstanceOf(GroqApiException.class)
                .hasMessageContaining("no assistant response");
    }

    @Test
    void getChatCompletion_shouldThrowException_whenRestTemplateThrows() {
        ChatRequest request = new ChatRequest("Hello", List.of());

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(GroqChatCompletionResponse.class)
        )).thenThrow(new RestClientException("Network error"));

        assertThatThrownBy(() -> service.getChatCompletion(request))
                .isInstanceOf(GroqApiException.class)
                .hasMessageContaining("Failed to call GROQ API");
    }

    @Test
    void getChatCompletion_shouldLimitHistoryTo12Messages() {
        List<ChatHistoryEntry> largeHistory = List.of(
                new ChatHistoryEntry("user", "1"),
                new ChatHistoryEntry("assistant", "2"),
                new ChatHistoryEntry("user", "3"),
                new ChatHistoryEntry("assistant", "4"),
                new ChatHistoryEntry("user", "5"),
                new ChatHistoryEntry("assistant", "6"),
                new ChatHistoryEntry("user", "7"),
                new ChatHistoryEntry("assistant", "8"),
                new ChatHistoryEntry("user", "9"),
                new ChatHistoryEntry("assistant", "10"),
                new ChatHistoryEntry("user", "11"),
                new ChatHistoryEntry("assistant", "12"),
                new ChatHistoryEntry("user", "13"),
                new ChatHistoryEntry("assistant", "14")
        );
        ChatRequest request = new ChatRequest("Latest message", largeHistory);

        GroqMessage responseMessage = new GroqMessage("assistant", "Response");
        GroqChoice choice = new GroqChoice(responseMessage);
        GroqChatCompletionResponse groqResponse = new GroqChatCompletionResponse(List.of(choice), MODEL);

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(GroqChatCompletionResponse.class)
        )).thenReturn(ResponseEntity.ok(groqResponse));

        service.getChatCompletion(request);

        @SuppressWarnings("rawtypes")
        ArgumentCaptor<HttpEntity> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(anyString(), eq(HttpMethod.POST), entityCaptor.capture(), eq(GroqChatCompletionResponse.class));

        @SuppressWarnings("unchecked")
        HttpEntity<GroqChatCompletionRequest> capturedEntity = (HttpEntity<GroqChatCompletionRequest>) entityCaptor.getValue();
        GroqChatCompletionRequest capturedRequest = capturedEntity.getBody();

        assertThat(capturedRequest).isNotNull();
        // system + 12 history + current = 14 messages
        assertThat(capturedRequest.messages()).hasSize(14);
    }
}

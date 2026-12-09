package com.bankpilot.assistant.service;

import com.bankpilot.assistant.dto.AssistantChatResponse;
import com.bankpilot.assistant.dto.PythonAssistantRequest;
import com.bankpilot.assistant.exception.AssistantUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class PythonAssistantApiClient implements PythonAssistantClient {

    private static final Logger log = LoggerFactory.getLogger(PythonAssistantApiClient.class);
    private static final String SERVICE_TOKEN_HEADER = "X-Assistant-Service-Token";

    private final RestClient restClient;
    private final String serviceToken;

    public PythonAssistantApiClient(
            RestClient.Builder restClientBuilder,
            @Value("${bankpilot.ai.python-assistant.base-url:http://localhost:8001}") String baseUrl,
            @Value("${bankpilot.ai.python-assistant.service-token:}") String serviceToken) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
        this.serviceToken = serviceToken;
    }

    @Override
    public AssistantChatResponse chat(PythonAssistantRequest request) {
        if (serviceToken.isBlank()) {
            log.error("Python assistant service token is not configured");
            throw new AssistantUnavailableException();
        }

        AssistantChatResponse response;
        try {
            response = restClient.post()
                    .uri("/internal/chat")
                    .header(SERVICE_TOKEN_HEADER, serviceToken)
                    .body(request)
                    .retrieve()
                    .body(AssistantChatResponse.class);
        } catch (RestClientResponseException ex) {
            log.warn("Python assistant request failed with HTTP status {}", ex.getStatusCode().value());
            throw new AssistantUnavailableException();
        } catch (RestClientException ex) {
            log.warn("Python assistant service could not be reached");
            throw new AssistantUnavailableException();
        }

        if (response == null || response.reply() == null || response.reply().isBlank()
                || response.model() == null || response.model().isBlank()) {
            log.warn("Python assistant service returned an incomplete response");
            throw new AssistantUnavailableException();
        }
        return response;
    }
}

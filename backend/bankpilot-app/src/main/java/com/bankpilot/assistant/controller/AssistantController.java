package com.bankpilot.assistant.controller;

import com.bankpilot.assistant.dto.ChatRequest;
import com.bankpilot.assistant.dto.ChatResponse;
import com.bankpilot.assistant.service.GroqChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for AI assistant chat interactions.
 */
@RestController
@RequestMapping("/api/v1/assistant")
@Tag(name = "Assistant", description = "AI-powered chat assistant endpoints")
public class AssistantController {

    private final GroqChatService groqChatService;

    public AssistantController(GroqChatService groqChatService) {
        this.groqChatService = groqChatService;
    }

    /**
     * Get a chat completion from the AI assistant.
     *
     * @param request the chat request containing message and optional history
     * @return chat response with AI reply
     */
    @PostMapping("/chat")
    @Operation(summary = "Chat with AI assistant",
               description = "Send a message to the Loan360 AI assistant and receive a response")
    public ResponseEntity<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        ChatResponse response = groqChatService.getChatCompletion(request);
        return ResponseEntity.ok(response);
    }
}

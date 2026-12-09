package com.bankpilot.assistant.controller;

import com.bankpilot.assistant.dto.AssistantChatRequest;
import com.bankpilot.assistant.dto.AssistantChatResponse;
import com.bankpilot.assistant.service.LoanAssistantService;
import com.bankpilot.config.OpenApiConfig;
import com.bankpilot.exception.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/loan-assistant")
@Tag(name = "Loan Assistant")
public class LoanAssistantController {

    private final LoanAssistantService loanAssistantService;

    public LoanAssistantController(LoanAssistantService loanAssistantService) {
        this.loanAssistantService = loanAssistantService;
    }

    @PostMapping("/chat")
    @Operation(operationId = "chatWithLoanAssistant", summary = "Ask the BankPilot loan assistant",
            description = "Requires explicit consent to send chat text to Groq Cloud. "
                    + "Sensitive identifiers are redacted before the provider request.",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME))
    @ApiResponse(responseCode = "200", description = "Assistant response",
            content = @Content(schema = @Schema(implementation = AssistantChatResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "503", description = "Python assistant or Groq Cloud is unavailable",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AssistantChatResponse chat(@Valid @RequestBody AssistantChatRequest request) {
        return loanAssistantService.chat(request);
    }
}

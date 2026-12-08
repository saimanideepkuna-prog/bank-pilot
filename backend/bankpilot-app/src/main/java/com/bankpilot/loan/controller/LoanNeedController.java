package com.bankpilot.loan.controller;

import com.bankpilot.config.OpenApiConfig;
import com.bankpilot.exception.ApiError;
import com.bankpilot.loan.dto.AnalyzeNeedRequest;
import com.bankpilot.loan.dto.NeedAnalysisResponse;
import com.bankpilot.loan.service.LoanNeedAnalysisService;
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
@RequestMapping("/loan-needs")
public class LoanNeedController {

    private final LoanNeedAnalysisService analysisService;

    public LoanNeedController(LoanNeedAnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    @PostMapping("/analyze")
    @Tag(name = "Need Analysis")
    @Operation(operationId = "analyzeLoanNeed", summary = "Analyze a customer's financial need",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME),
            description = "Returns suggested loan category/product, required documents and likely eligibility, "
                    + "with reasons. The result is a deterministic mock of an AI analysis.")
    @ApiResponse(responseCode = "200", description = "Analysis result",
            content = @Content(schema = @Schema(implementation = NeedAnalysisResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public NeedAnalysisResponse analyzeLoanNeed(@Valid @RequestBody AnalyzeNeedRequest request) {
        return analysisService.analyze(request);
    }
}

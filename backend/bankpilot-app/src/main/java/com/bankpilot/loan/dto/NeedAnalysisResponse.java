package com.bankpilot.loan.dto;

import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(name = "NeedAnalysis")
public record NeedAnalysisResponse(
        LoanCategory suggestedCategory,
        LoanProductResponse suggestedProduct,
        List<DocumentType> requiredDocuments,
        EligibilityLevel eligibility,
        EstimatedOffer estimatedOffer,
        @Schema(description = "Explanation for the suggestion or decline.") List<String> reasons) {
}

package com.bankpilot.loan.dto;

import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

@Schema(name = "LoanProduct")
public record LoanProductResponse(
        String productId,
        String name,
        LoanCategory category,
        BigDecimal minAmount,
        BigDecimal maxAmount,
        @Schema(description = "Annual interest rate (%) lower bound of slab.") BigDecimal interestRateFrom,
        BigDecimal interestRateTo,
        BigDecimal processingFeePercent,
        String prepaymentTerms,
        boolean collateralRequired,
        BigDecimal minMonthlyIncome,
        List<DocumentType> requiredDocuments) {
}

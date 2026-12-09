package com.bankpilot.assistant.dto;

import java.math.BigDecimal;
import java.util.List;

public record AssistantLoanProduct(
        String name,
        String category,
        BigDecimal minAmount,
        BigDecimal maxAmount,
        BigDecimal interestRateFrom,
        BigDecimal interestRateTo,
        BigDecimal processingFeePercent,
        String prepaymentTerms,
        boolean collateralRequired,
        BigDecimal minMonthlyIncome,
        List<String> requiredDocuments) {
}

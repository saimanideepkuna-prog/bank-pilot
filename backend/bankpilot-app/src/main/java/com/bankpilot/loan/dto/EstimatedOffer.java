package com.bankpilot.loan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

@Schema(name = "EstimatedOffer")
public record EstimatedOffer(BigDecimal amount, BigDecimal interestRate, int tenureMonths, BigDecimal emi) {
}

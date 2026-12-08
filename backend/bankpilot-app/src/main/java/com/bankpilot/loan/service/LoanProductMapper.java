package com.bankpilot.loan.service;

import com.bankpilot.loan.dto.LoanProductResponse;
import com.bankpilot.loan.entity.LoanProduct;
import java.util.List;

/** Maps product entities to response DTOs so no entity leaves the service layer. */
final class LoanProductMapper {

    private LoanProductMapper() {
    }

    static LoanProductResponse toResponse(LoanProduct product) {
        return new LoanProductResponse(product.getProductId(), product.getName(), product.getCategory(),
                product.getMinAmount(), product.getMaxAmount(), product.getInterestRateFrom(),
                product.getInterestRateTo(), product.getProcessingFeePercent(), product.getPrepaymentTerms(),
                product.isCollateralRequired(), product.getMinMonthlyIncome(),
                List.copyOf(product.getRequiredDocuments()));
    }
}

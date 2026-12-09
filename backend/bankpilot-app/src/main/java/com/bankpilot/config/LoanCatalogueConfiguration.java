package com.bankpilot.config;

import com.bankpilot.assistant.dto.AssistantLoanProduct;
import com.bankpilot.assistant.service.LoanCatalogue;
import com.bankpilot.loan.dto.LoanProductResponse;
import com.bankpilot.loan.service.LoanProductService;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LoanCatalogueConfiguration {

    @Bean
    LoanCatalogue loanCatalogue(LoanProductService loanProductService) {
        return () -> loanProductService.listProducts(null).stream()
                .map(LoanCatalogueConfiguration::toAssistantProduct)
                .toList();
    }

    private static AssistantLoanProduct toAssistantProduct(LoanProductResponse product) {
        return new AssistantLoanProduct(
                product.name(),
                product.category().name(),
                product.minAmount(),
                product.maxAmount(),
                product.interestRateFrom(),
                product.interestRateTo(),
                product.processingFeePercent(),
                product.prepaymentTerms(),
                product.collateralRequired(),
                product.minMonthlyIncome(),
                product.requiredDocuments().stream().map(Enum::name).toList());
    }
}

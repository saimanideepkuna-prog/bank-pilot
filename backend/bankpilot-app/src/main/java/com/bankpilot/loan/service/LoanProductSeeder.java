package com.bankpilot.loan.service;

import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanCategory;
import com.bankpilot.loan.entity.LoanProduct;
import com.bankpilot.loan.repository.LoanProductRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Seeds the demo loan product catalogue at start-up; does nothing when products already exist. */
@Component
public class LoanProductSeeder implements ApplicationRunner {

    private final LoanProductRepository loanProductRepository;

    public LoanProductSeeder(LoanProductRepository loanProductRepository) {
        this.loanProductRepository = loanProductRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (loanProductRepository.count() > 0) {
            return;
        }
        loanProductRepository.saveAll(List.of(
                product("PL-001", "BankPilot Personal Loan", LoanCategory.PERSONAL, "50000", "2000000", "10.5",
                        "14.5", "1.5", "No charges after 6 months", false, "25000",
                        DocumentType.ID_PROOF, DocumentType.ADDRESS_PROOF, DocumentType.SALARY_SLIP,
                        DocumentType.BANK_STATEMENT),
                product("HL-001", "BankPilot Home Loan", LoanCategory.HOME, "500000", "50000000", "8.5", "10.5",
                        "0.5", "No prepayment charges on floating rate", true, "40000",
                        DocumentType.ID_PROOF, DocumentType.ADDRESS_PROOF, DocumentType.SALARY_SLIP,
                        DocumentType.BANK_STATEMENT, DocumentType.OTHER),
                product("BL-001", "BankPilot Business Loan", LoanCategory.BUSINESS, "200000", "10000000", "11",
                        "16", "2", "2% of the prepaid amount in the first year", false, "50000",
                        DocumentType.ID_PROOF, DocumentType.ADDRESS_PROOF, DocumentType.BANK_STATEMENT,
                        DocumentType.OTHER),
                product("VL-001", "BankPilot Vehicle Loan", LoanCategory.VEHICLE, "100000", "3000000", "9",
                        "12.5", "1", "No charges after 12 months", false, "30000",
                        DocumentType.ID_PROOF, DocumentType.ADDRESS_PROOF, DocumentType.SALARY_SLIP),
                product("EL-001", "BankPilot Education Loan", LoanCategory.EDUCATION, "100000", "5000000", "9.5",
                        "13", "0.75", "No prepayment charges", false, "20000",
                        DocumentType.ID_PROOF, DocumentType.ADDRESS_PROOF, DocumentType.OTHER)));
    }

    private static LoanProduct product(String id, String name, LoanCategory category, String minAmount,
            String maxAmount, String rateFrom, String rateTo, String feePercent, String prepaymentTerms,
            boolean collateralRequired, String minMonthlyIncome, DocumentType... requiredDocuments) {
        LoanProduct product = new LoanProduct();
        product.setProductId(id);
        product.setName(name);
        product.setCategory(category);
        product.setMinAmount(new BigDecimal(minAmount));
        product.setMaxAmount(new BigDecimal(maxAmount));
        product.setInterestRateFrom(new BigDecimal(rateFrom));
        product.setInterestRateTo(new BigDecimal(rateTo));
        product.setProcessingFeePercent(new BigDecimal(feePercent));
        product.setPrepaymentTerms(prepaymentTerms);
        product.setCollateralRequired(collateralRequired);
        product.setMinMonthlyIncome(new BigDecimal(minMonthlyIncome));
        product.setRequiredDocuments(new ArrayList<>(List.of(requiredDocuments)));
        return product;
    }
}

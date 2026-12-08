package com.bankpilot.loan;

import com.bankpilot.loan.dto.LoanApplicationResponse;
import com.bankpilot.loan.dto.LoanProductResponse;
import com.bankpilot.loan.entity.ApplicationStatus;
import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanCategory;
import com.bankpilot.loan.entity.LoanProduct;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Shared fixtures for the loan tests. */
public final class LoanTestData {

    public static final UUID PROFILE_ID = UUID.fromString("3fa85f64-5717-4562-b3fc-2c963f66afa6");
    public static final UUID APPLICATION_ID = UUID.fromString("7c9e6679-7425-40de-944b-e07fc1f90ae7");
    public static final UUID DOCUMENT_ID = UUID.fromString("1b4e28ba-2fa1-11d2-883f-0016d3cca427");
    public static final Instant CREATED_AT = Instant.parse("2026-12-07T10:20:00Z");
    public static final List<DocumentType> PERSONAL_DOCUMENTS = List.of(DocumentType.ID_PROOF,
            DocumentType.ADDRESS_PROOF, DocumentType.SALARY_SLIP, DocumentType.BANK_STATEMENT);

    private LoanTestData() {
    }

    /** The PL-001 values of the contract example. */
    public static LoanProduct personalLoan() {
        return product("PL-001", LoanCategory.PERSONAL, "50000", "2000000", "10.5", "14.5", "25000",
                PERSONAL_DOCUMENTS);
    }

    public static LoanProduct product(String id, LoanCategory category, String minAmount, String maxAmount,
            String rateFrom, String rateTo, String minIncome, List<DocumentType> documents) {
        LoanProduct product = new LoanProduct();
        product.setProductId(id);
        product.setName("BankPilot " + category.name() + " Loan");
        product.setCategory(category);
        product.setMinAmount(new BigDecimal(minAmount));
        product.setMaxAmount(new BigDecimal(maxAmount));
        product.setInterestRateFrom(new BigDecimal(rateFrom));
        product.setInterestRateTo(new BigDecimal(rateTo));
        product.setProcessingFeePercent(new BigDecimal("1.5"));
        product.setPrepaymentTerms("No charges after 6 months");
        product.setCollateralRequired(category == LoanCategory.HOME);
        product.setMinMonthlyIncome(new BigDecimal(minIncome));
        product.setRequiredDocuments(new ArrayList<>(documents));
        return product;
    }

    public static LoanProductResponse productResponse() {
        return new LoanProductResponse("PL-001", "BankPilot Personal Loan", LoanCategory.PERSONAL,
                new BigDecimal("50000"), new BigDecimal("2000000"), new BigDecimal("10.5"), new BigDecimal("14.5"),
                new BigDecimal("1.5"), "No charges after 6 months", false, new BigDecimal("25000"),
                PERSONAL_DOCUMENTS);
    }

    public static LoanApplicationResponse applicationResponse(ApplicationStatus status, String loanAccountNumber) {
        return new LoanApplicationResponse(APPLICATION_ID, PROFILE_ID, "PL-001", new BigDecimal("800000"), 36,
                "Home renovation", status, loanAccountNumber, PERSONAL_DOCUMENTS, CREATED_AT);
    }
}

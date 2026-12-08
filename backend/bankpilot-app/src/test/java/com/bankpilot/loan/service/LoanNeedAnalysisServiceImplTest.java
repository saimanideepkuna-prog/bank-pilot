package com.bankpilot.loan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;

import com.bankpilot.loan.LoanTestData;
import com.bankpilot.loan.dto.AnalyzeNeedRequest;
import com.bankpilot.loan.dto.EligibilityLevel;
import com.bankpilot.loan.dto.NeedAnalysisResponse;
import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanCategory;
import com.bankpilot.loan.entity.LoanProduct;
import com.bankpilot.loan.repository.LoanProductRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LoanNeedAnalysisServiceImplTest {

    @Mock
    private LoanProductRepository repository;
    @InjectMocks
    private LoanNeedAnalysisServiceImpl service;

    @BeforeEach
    void seedProducts() {
        for (LoanCategory category : LoanCategory.values()) {
            lenient().when(repository.findByCategoryOrderByProductIdAsc(category)).thenReturn(List.of());
        }
        stubProduct(LoanTestData.personalLoan());
        stubProduct(LoanTestData.product("HL-001", LoanCategory.HOME, "500000", "50000000", "8.5", "10.5",
                "40000", List.of(DocumentType.ID_PROOF, DocumentType.OTHER)));
        stubProduct(LoanTestData.product("BL-001", LoanCategory.BUSINESS, "200000", "10000000", "11", "16",
                "50000", List.of(DocumentType.ID_PROOF)));
        stubProduct(LoanTestData.product("VL-001", LoanCategory.VEHICLE, "100000", "3000000", "9", "12.5",
                "30000", List.of(DocumentType.ID_PROOF)));
        stubProduct(LoanTestData.product("EL-001", LoanCategory.EDUCATION, "100000", "5000000", "9.5", "13",
                "20000", List.of(DocumentType.ID_PROOF)));
    }

    private void stubProduct(LoanProduct product) {
        lenient().when(repository.findByCategoryOrderByProductIdAsc(product.getCategory()))
                .thenReturn(List.of(product));
    }

    private static AnalyzeNeedRequest request(String description, String income, String amount) {
        return new AnalyzeNeedRequest(LoanTestData.PROFILE_ID, description,
                income == null ? null : new BigDecimal(income), amount == null ? null : new BigDecimal(amount));
    }

    private NeedAnalysisResponse analyze(String income, String amount) {
        return service.analyze(request("I need funds for a home renovation", income, amount));
    }

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource({
            "I want to buy a car,VEHICLE",
            "Need a bike loan,VEHICLE",
            "Fund my college tuition,EDUCATION",
            "I want to study abroad,EDUCATION",
            "Expand my business,BUSINESS",
            "Open a shop,BUSINESS",
            "Startup working capital,BUSINESS",
            "I want to buy a house,HOME",
            "Home purchase in the city,HOME",
            "Looking at a flat,HOME",
            "I need funds for a home renovation,PERSONAL",
            "House repair work,PERSONAL",
            "Wedding expenses,PERSONAL",
            "Medical treatment,PERSONAL",
            "Holiday plans,PERSONAL",
            "CAR REPAIR,VEHICLE",
            "scarf shopping spree,PERSONAL"})
    void mapsDescriptionKeywordsToACategoryAndFirstProductOfThatCategory(String description,
            LoanCategory expected) {
        NeedAnalysisResponse response = service.analyze(request(description, "85000", "800000"));

        assertThat(response.suggestedCategory()).isEqualTo(expected);
        assertThat(response.suggestedProduct().category()).isEqualTo(expected);
        assertThat(response.requiredDocuments()).isEqualTo(response.suggestedProduct().requiredDocuments());
        assertThat(response.reasons()).isNotEmpty();
    }

    @Test
    void likelyEligibleCaseMatchesTheContractExample() {
        NeedAnalysisResponse response = analyze("85000", "800000");

        assertThat(response.suggestedCategory()).isEqualTo(LoanCategory.PERSONAL);
        assertThat(response.suggestedProduct().productId()).isEqualTo("PL-001");
        assertThat(response.requiredDocuments()).containsExactlyElementsOf(LoanTestData.PERSONAL_DOCUMENTS);
        assertThat(response.eligibility()).isEqualTo(EligibilityLevel.LIKELY_ELIGIBLE);
        assertThat(response.estimatedOffer().amount()).isEqualByComparingTo("800000");
        assertThat(response.estimatedOffer().interestRate()).isEqualByComparingTo("10.5");
        assertThat(response.estimatedOffer().tenureMonths()).isEqualTo(36);
        assertThat(response.reasons()).contains("Monthly income of 85000 exceeds product minimum of 25000.");
        assertThat(response.reasons().get(0)).contains("personal loan");
    }

    @Test
    void emiFollowsTheReducingBalanceFormula() {
        NeedAnalysisResponse response = analyze("85000", "800000");

        double monthly = 10.5 / 1200;
        double growth = Math.pow(1 + monthly, 36);
        double expected = 800000 * monthly * growth / (growth - 1);
        assertThat(response.estimatedOffer().emi().doubleValue()).isEqualTo(expected, org.assertj.core.data.Offset.offset(0.01));
        assertThat(response.estimatedOffer().emi().scale()).isEqualTo(2);
    }

    @Test
    void emiMatchesAKnownValue() {
        assertThat(LoanNeedAnalysisServiceImpl.emi(new BigDecimal("100000"), new BigDecimal("12"), 12))
                .isEqualByComparingTo("8884.88");
    }

    @Test
    void emiWithZeroRateSplitsPrincipalEvenly() {
        assertThat(LoanNeedAnalysisServiceImpl.emi(new BigDecimal("120000"), BigDecimal.ZERO, 12))
                .isEqualByComparingTo("10000.00");
    }

    @Test
    void incomeEqualToTheMinimumIsNotNotEligible() {
        NeedAnalysisResponse response = analyze("25000", "800000");

        assertThat(response.eligibility()).isEqualTo(EligibilityLevel.MAYBE_ELIGIBLE);
        assertThat(response.reasons()).contains("Monthly income of 25000 equals product minimum of 25000.");
        assertThat(response.estimatedOffer().interestRate()).isEqualByComparingTo("12.5");
    }

    @Test
    void incomeBelowTheMinimumByOneIsNotEligibleWithTheUpperRate() {
        NeedAnalysisResponse response = analyze("24999", "800000");

        assertThat(response.eligibility()).isEqualTo(EligibilityLevel.NOT_ELIGIBLE);
        assertThat(response.estimatedOffer().interestRate()).isEqualByComparingTo("14.5");
        assertThat(response.reasons()).contains("Monthly income of 24999 is below product minimum of 25000.");
    }

    @ParameterizedTest(name = "income {0} -> {1}")
    @CsvSource({"37499.99,MAYBE_ELIGIBLE", "37500,LIKELY_ELIGIBLE"})
    void incomeBorderlineBoundaryIsOneAndAHalfTimesTheMinimum(String income, EligibilityLevel expected) {
        assertThat(analyze(income, "800000").eligibility()).isEqualTo(expected);
    }

    @Test
    void borderlineIncomeAddsAReviewReason() {
        assertThat(analyze("30000", "800000").reasons())
                .contains("Income is close to the product minimum, so a bank review is recommended.");
    }

    @Test
    void amountAtTheProductMaximumIsAccepted() {
        NeedAnalysisResponse response = analyze("85000", "2000000");

        assertThat(response.eligibility()).isEqualTo(EligibilityLevel.LIKELY_ELIGIBLE);
        assertThat(response.estimatedOffer().amount()).isEqualByComparingTo("2000000");
        assertThat(response.reasons()).anyMatch(reason -> reason.contains("within the product range"));
    }

    @Test
    void amountAboveTheMaximumIsNotEligibleAndTheOfferIsCapped() {
        NeedAnalysisResponse response = analyze("85000", "2000000.01");

        assertThat(response.eligibility()).isEqualTo(EligibilityLevel.NOT_ELIGIBLE);
        assertThat(response.estimatedOffer().amount()).isEqualByComparingTo("2000000");
        assertThat(response.reasons()).anyMatch(reason -> reason.contains("above the product maximum of 2000000"));
    }

    @Test
    void amountAtTheProductMinimumIsAccepted() {
        NeedAnalysisResponse response = analyze("85000", "50000");

        assertThat(response.eligibility()).isEqualTo(EligibilityLevel.LIKELY_ELIGIBLE);
        assertThat(response.estimatedOffer().amount()).isEqualByComparingTo("50000");
    }

    @Test
    void amountBelowTheMinimumIsMaybeAndTheOfferStartsAtTheMinimum() {
        NeedAnalysisResponse response = analyze("85000", "49999.99");

        assertThat(response.eligibility()).isEqualTo(EligibilityLevel.MAYBE_ELIGIBLE);
        assertThat(response.estimatedOffer().amount()).isEqualByComparingTo("50000");
        assertThat(response.reasons()).anyMatch(reason -> reason.contains("below the product minimum of 50000"));
    }

    @Test
    void missingIncomeIsMaybeEligibleWithAnExplanation() {
        NeedAnalysisResponse response = analyze(null, "800000");

        assertThat(response.eligibility()).isEqualTo(EligibilityLevel.MAYBE_ELIGIBLE);
        assertThat(response.reasons()).anyMatch(reason -> reason.contains("income was not provided"));
        assertThat(response.estimatedOffer().interestRate()).isEqualByComparingTo("12.5");
    }

    @Test
    void missingAmountIsMaybeEligibleAndTheOfferUsesTheProductMinimum() {
        NeedAnalysisResponse response = analyze("85000", null);

        assertThat(response.eligibility()).isEqualTo(EligibilityLevel.MAYBE_ELIGIBLE);
        assertThat(response.estimatedOffer().amount()).isEqualByComparingTo("50000");
        assertThat(response.reasons()).anyMatch(reason -> reason.contains("No requested amount was provided"));
    }

    @Test
    void onlyMandatoryFieldsStillProduceAFullAnalysis() {
        NeedAnalysisResponse response = analyze(null, null);

        assertThat(response.eligibility()).isEqualTo(EligibilityLevel.MAYBE_ELIGIBLE);
        assertThat(response.suggestedProduct()).isNotNull();
        assertThat(response.estimatedOffer().emi()).isPositive();
        assertThat(response.reasons()).hasSizeGreaterThanOrEqualTo(3);
    }

    @Test
    void sameInputGivesIdenticalOutput() {
        assertThat(analyze("85000", "800000")).isEqualTo(analyze("85000", "800000"));
    }

    @Test
    void categoryWithoutAProductFallsBackToPersonalWithAReason() {
        lenient().when(repository.findByCategoryOrderByProductIdAsc(LoanCategory.VEHICLE)).thenReturn(List.of());

        NeedAnalysisResponse response = service.analyze(request("I want to buy a car", "85000", "800000"));

        assertThat(response.suggestedCategory()).isEqualTo(LoanCategory.PERSONAL);
        assertThat(response.suggestedProduct().productId()).isEqualTo("PL-001");
        assertThat(response.reasons()).anyMatch(reason -> reason.contains("No vehicle product is available"));
    }

    @Test
    void noProductsAtAllIsAnInternalConfigurationError() {
        lenient().when(repository.findByCategoryOrderByProductIdAsc(LoanCategory.PERSONAL)).thenReturn(List.of());

        assertThatThrownBy(() -> analyze("85000", "800000")).isInstanceOf(IllegalStateException.class);
    }
}

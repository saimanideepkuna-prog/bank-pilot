package com.bankpilot.loan.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class LoanDtoTest {

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();
    private static final UUID ID = UUID.fromString("3fa85f64-5717-4562-b3fc-2c963f66afa6");

    private static Set<String> violations(Object dto) {
        return VALIDATOR.validate(dto).stream().map(ConstraintViolation::getMessage).collect(Collectors.toSet());
    }

    private static AnalyzeNeedRequest analyze(UUID profileId, String description, String income, String amount) {
        return new AnalyzeNeedRequest(profileId, description, income == null ? null : new BigDecimal(income),
                amount == null ? null : new BigDecimal(amount));
    }

    private static CreateLoanApplicationRequest create(UUID profileId, String productId, String amount,
            Integer tenure, String purpose) {
        return new CreateLoanApplicationRequest(profileId, productId, amount == null ? null : new BigDecimal(amount),
                tenure, purpose);
    }

    // ---- AnalyzeNeedRequest ----

    @Test
    void validAnalyzeRequestHasNoViolations() {
        assertThat(violations(analyze(ID, "home renovation", "85000", "800000"))).isEmpty();
    }

    @Test
    void optionalIncomeAndAmountMayBeOmitted() {
        assertThat(violations(analyze(ID, "home renovation", null, null))).isEmpty();
    }

    @Test
    void missingProfileIdIsRejected() {
        assertThat(violations(analyze(null, "need", null, null))).containsExactly("profileId is mandatory");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void missingOrBlankDescriptionIsRejected(String description) {
        assertThat(violations(analyze(ID, description, null, null))).containsExactly("description is mandatory");
    }

    @Test
    void descriptionLengthBoundaryIs2000() {
        assertThat(violations(analyze(ID, "a".repeat(2000), null, null))).isEmpty();
        assertThat(violations(analyze(ID, "a".repeat(2001), null, null)))
                .containsExactly("description must be at most 2000 characters");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "-0.01"})
    void nonPositiveIncomeIsRejected(String income) {
        assertThat(violations(analyze(ID, "need", income, null))).containsExactly("monthlyIncome must be positive");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-5000"})
    void nonPositiveAmountIsRejected(String amount) {
        assertThat(violations(analyze(ID, "need", null, amount))).containsExactly("requestedAmount must be positive");
    }

    @Test
    void smallestPositiveIncomeAndAmountAreAccepted() {
        assertThat(violations(analyze(ID, "need", "0.01", "0.01"))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"1e999999999", "1E+400", "10000000000000", "10000000000000.00", "1.001", "0.001",
            "1e-999999999"})
    void analyzeIncomeWithTooManyDigitsOrAnAbsurdExponentIsRejected(String income) {
        assertThat(violations(analyze(ID, "need", income, null)))
                .containsExactly("monthlyIncome must have at most 13 integer digits and 2 decimals");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1e999999999", "1E+400", "10000000000000", "10000000000000.00", "1.001", "0.001",
            "1e-999999999"})
    void analyzeAmountWithTooManyDigitsOrAnAbsurdExponentIsRejected(String amount) {
        assertThat(violations(analyze(ID, "need", null, amount)))
                .containsExactly("requestedAmount must have at most 13 integer digits and 2 decimals");
    }

    @ParameterizedTest
    @ValueSource(strings = {"9999999999999", "9999999999999.99", "1.5", "0.01", "1e3"})
    void analyzeIncomeAndAmountWithinThePrecisionLimitAreAccepted(String value) {
        assertThat(violations(analyze(ID, "need", value, value))).isEmpty();
    }

    @Test
    void analyzeRequestToStringOmitsThePersonalText() {
        assertThat(analyze(ID, "my secret need", "85000", "800000").toString())
                .contains(ID.toString()).doesNotContain("secret", "85000", "800000");
    }

    // ---- CreateLoanApplicationRequest ----

    @Test
    void validCreateRequestHasNoViolations() {
        assertThat(violations(create(ID, "PL-001", "800000", 36, "Home renovation"))).isEmpty();
    }

    @Test
    void eachMandatoryCreateFieldIsReportedWhenMissing() {
        assertThat(violations(create(null, "PL-001", "1", 1, null))).containsExactly("profileId is mandatory");
        assertThat(violations(create(ID, null, "1", 1, null))).containsExactly("productId is mandatory");
        assertThat(violations(create(ID, " ", "1", 1, null))).containsExactly("productId is mandatory");
        assertThat(violations(create(ID, "PL-001", null, 1, null))).containsExactly("requestedAmount is mandatory");
        assertThat(violations(create(ID, "PL-001", "1", null, null))).containsExactly("tenureMonths is mandatory");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "-0.01"})
    void nonPositiveRequestedAmountIsRejected(String amount) {
        assertThat(violations(create(ID, "PL-001", amount, 1, null)))
                .containsExactly("requestedAmount must be positive");
    }

    @Test
    void smallestPositiveRequestedAmountIsAccepted() {
        assertThat(violations(create(ID, "PL-001", "0.01", 1, null))).isEmpty();
    }

    @Test
    void requestedAmountPrecisionIsLimited() {
        assertThat(violations(create(ID, "PL-001", "1.001", 1, null))).hasSize(1);
        assertThat(violations(create(ID, "PL-001", "10000000000000", 1, null))).hasSize(1);
        assertThat(violations(create(ID, "PL-001", "9999999999999.99", 1, null))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void nonPositiveTenureIsRejected(int tenure) {
        assertThat(violations(create(ID, "PL-001", "1", tenure, null))).containsExactly("tenureMonths must be positive");
    }

    @Test
    void tenureOfOneIsAccepted() {
        assertThat(violations(create(ID, "PL-001", "1", 1, null))).isEmpty();
    }

    @Test
    void purposeIsOptionalWithA255CharacterLimit() {
        assertThat(violations(create(ID, "PL-001", "1", 1, null))).isEmpty();
        assertThat(violations(create(ID, "PL-001", "1", 1, "p".repeat(255)))).isEmpty();
        assertThat(violations(create(ID, "PL-001", "1", 1, "p".repeat(256))))
                .containsExactly("purpose must be at most 255 characters");
    }

    @Test
    void productIdLengthIsLimited() {
        assertThat(violations(create(ID, "p".repeat(256), "1", 1, null)))
                .containsExactly("productId must be at most 255 characters");
    }
}

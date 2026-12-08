package com.bankpilot.loan.service;

import com.bankpilot.loan.dto.AnalyzeNeedRequest;
import com.bankpilot.loan.dto.EligibilityLevel;
import com.bankpilot.loan.dto.EstimatedOffer;
import com.bankpilot.loan.dto.NeedAnalysisResponse;
import com.bankpilot.loan.entity.LoanCategory;
import com.bankpilot.loan.entity.LoanProduct;
import com.bankpilot.loan.repository.LoanProductRepository;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deterministic mock of the AI need analysis (demo only). The same request always gives the same answer.
 *
 * <p>Category: the description is lower-cased and the first matching rule wins, in this order: vehicle, education,
 * business, personal spending (renovation, repair, wedding, medical, travel), home purchase. Anything else is
 * PERSONAL. The personal-spending rule precedes the home rule so "home renovation" is a personal loan.
 *
 * <p>Product: the first product (by id) of the category; if the category has none, PERSONAL is used.
 *
 * <p>Eligibility: income or amount missing is MAYBE; income below the product minimum is NOT; amount above the
 * product maximum is NOT; amount below the product minimum is MAYBE; income below 1.5 times the minimum is MAYBE;
 * otherwise LIKELY.
 *
 * <p>Offer: amount is the requested amount clamped to the product range (the minimum when absent); rate is the
 * lower slab bound for LIKELY, the midpoint for MAYBE and the upper bound for NOT; tenure is fixed at 36 months;
 * the EMI uses the reducing balance formula. The analysis never reads the customer profile.
 */
@Service
@Transactional(readOnly = true)
public class LoanNeedAnalysisServiceImpl implements LoanNeedAnalysisService {

    static final int OFFER_TENURE_MONTHS = 36;
    private static final BigDecimal BORDERLINE_FACTOR = new BigDecimal("1.5");
    private static final MathContext MATH = new MathContext(20, RoundingMode.HALF_UP);
    private static final BigDecimal MONTHS_PER_YEAR_IN_PERCENT = new BigDecimal("1200");

    private record CategoryRule(Pattern pattern, LoanCategory category, String reason) {
    }

    private static final List<CategoryRule> RULES = List.of(
            new CategoryRule(Pattern.compile("\\b(vehicle|car|bike|motorcycle|scooter)s?\\b"),
                    LoanCategory.VEHICLE, "Need described as a vehicle purchase maps to a vehicle loan."),
            new CategoryRule(Pattern.compile("\\b(education|study|studies|tuition|college|university)\\b"),
                    LoanCategory.EDUCATION, "Need described as education expenses maps to an education loan."),
            new CategoryRule(Pattern.compile("\\b(business|shop|startup|start-up)\\b"),
                    LoanCategory.BUSINESS, "Need described as a business requirement maps to a business loan."),
            new CategoryRule(Pattern.compile("\\b(renovation|renovate|repair|repairs|wedding|medical|travel)\\b"),
                    LoanCategory.PERSONAL,
                    "Need described as renovation or personal spending maps to a personal loan without collateral."),
            new CategoryRule(Pattern.compile(
                    "\\b(house|flat|apartment|home purchase|buy a home|buying a home|purchase a home)\\b"),
                    LoanCategory.HOME, "Need described as a home purchase maps to a home loan."));
    private static final String DEFAULT_REASON =
            "Need does not match a specific category, so a general-purpose personal loan is suggested.";

    private final LoanProductRepository loanProductRepository;

    public LoanNeedAnalysisServiceImpl(LoanProductRepository loanProductRepository) {
        this.loanProductRepository = loanProductRepository;
    }

    @Override
    public NeedAnalysisResponse analyze(AnalyzeNeedRequest request) {
        List<String> reasons = new ArrayList<>();
        LoanCategory category = categorize(request.description(), reasons);
        LoanProduct product = findProduct(category);
        if (product == null) {
            reasons.add("No " + label(category) + " product is available, so a personal loan is suggested instead.");
            category = LoanCategory.PERSONAL;
            product = findProduct(category);
            if (product == null) {
                throw new IllegalStateException("No loan products are configured");
            }
        }

        BigDecimal income = request.monthlyIncome();
        BigDecimal amount = request.requestedAmount();
        EligibilityLevel eligibility = eligibility(product, income, amount);
        reasons.add(incomeReason(product, income));
        reasons.add(amountReason(product, amount));
        if (eligibility == EligibilityLevel.MAYBE_ELIGIBLE && income != null && amount != null
                && income.compareTo(product.getMinMonthlyIncome()) >= 0
                && amount.compareTo(product.getMinAmount()) >= 0) {
            reasons.add("Income is close to the product minimum, so a bank review is recommended.");
        }

        return new NeedAnalysisResponse(category, LoanProductMapper.toResponse(product),
                List.copyOf(product.getRequiredDocuments()), eligibility, offer(product, amount, eligibility),
                List.copyOf(reasons));
    }

    private static LoanCategory categorize(String description, List<String> reasons) {
        String text = description.toLowerCase(Locale.ROOT);
        for (CategoryRule rule : RULES) {
            if (rule.pattern().matcher(text).find()) {
                reasons.add(rule.reason());
                return rule.category();
            }
        }
        reasons.add(DEFAULT_REASON);
        return LoanCategory.PERSONAL;
    }

    private LoanProduct findProduct(LoanCategory category) {
        return loanProductRepository.findByCategoryOrderByProductIdAsc(category).stream().findFirst().orElse(null);
    }

    private static EligibilityLevel eligibility(LoanProduct product, BigDecimal income, BigDecimal amount) {
        if (income == null || amount == null) {
            return EligibilityLevel.MAYBE_ELIGIBLE;
        }
        if (income.compareTo(product.getMinMonthlyIncome()) < 0 || amount.compareTo(product.getMaxAmount()) > 0) {
            return EligibilityLevel.NOT_ELIGIBLE;
        }
        if (amount.compareTo(product.getMinAmount()) < 0
                || income.compareTo(product.getMinMonthlyIncome().multiply(BORDERLINE_FACTOR)) < 0) {
            return EligibilityLevel.MAYBE_ELIGIBLE;
        }
        return EligibilityLevel.LIKELY_ELIGIBLE;
    }

    private static String incomeReason(LoanProduct product, BigDecimal income) {
        BigDecimal minimum = product.getMinMonthlyIncome();
        if (income == null) {
            return "Monthly income was not provided, so eligibility against the product minimum of "
                    + plain(minimum) + " cannot be confirmed.";
        }
        int comparison = income.compareTo(minimum);
        if (comparison > 0) {
            return "Monthly income of " + plain(income) + " exceeds product minimum of " + plain(minimum) + ".";
        }
        if (comparison == 0) {
            return "Monthly income of " + plain(income) + " equals product minimum of " + plain(minimum) + ".";
        }
        return "Monthly income of " + plain(income) + " is below product minimum of " + plain(minimum) + ".";
    }

    private static String amountReason(LoanProduct product, BigDecimal amount) {
        if (amount == null) {
            return "No requested amount was provided, so the offer starts from the product minimum of "
                    + plain(product.getMinAmount()) + ".";
        }
        if (amount.compareTo(product.getMaxAmount()) > 0) {
            return "Requested amount of " + plain(amount) + " is above the product maximum of "
                    + plain(product.getMaxAmount()) + ", so the offer is capped.";
        }
        if (amount.compareTo(product.getMinAmount()) < 0) {
            return "Requested amount of " + plain(amount) + " is below the product minimum of "
                    + plain(product.getMinAmount()) + ", so the offer starts from the minimum.";
        }
        return "Requested amount of " + plain(amount) + " is within the product range of "
                + plain(product.getMinAmount()) + " to " + plain(product.getMaxAmount()) + ".";
    }

    private static EstimatedOffer offer(LoanProduct product, BigDecimal requested, EligibilityLevel eligibility) {
        BigDecimal amount = requested == null ? product.getMinAmount()
                : requested.max(product.getMinAmount()).min(product.getMaxAmount());
        BigDecimal rate = switch (eligibility) {
            case LIKELY_ELIGIBLE -> product.getInterestRateFrom();
            case MAYBE_ELIGIBLE -> product.getInterestRateFrom().add(product.getInterestRateTo())
                    .divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
            case NOT_ELIGIBLE -> product.getInterestRateTo();
        };
        return new EstimatedOffer(amount.setScale(2, RoundingMode.HALF_UP), rate.setScale(2, RoundingMode.HALF_UP),
                OFFER_TENURE_MONTHS, emi(amount, rate, OFFER_TENURE_MONTHS));
    }

    /** Reducing balance EMI: P * r * (1 + r)^n / ((1 + r)^n - 1) with r the monthly rate. */
    static BigDecimal emi(BigDecimal principal, BigDecimal annualRatePercent, int months) {
        if (annualRatePercent.signum() == 0) {
            return principal.divide(BigDecimal.valueOf(months), 2, RoundingMode.HALF_UP);
        }
        BigDecimal monthlyRate = annualRatePercent.divide(MONTHS_PER_YEAR_IN_PERCENT, MATH);
        BigDecimal growth = BigDecimal.ONE.add(monthlyRate).pow(months, MATH);
        return principal.multiply(monthlyRate).multiply(growth)
                .divide(growth.subtract(BigDecimal.ONE), MATH).setScale(2, RoundingMode.HALF_UP);
    }

    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private static String label(LoanCategory category) {
        return category.name().toLowerCase(Locale.ROOT);
    }
}

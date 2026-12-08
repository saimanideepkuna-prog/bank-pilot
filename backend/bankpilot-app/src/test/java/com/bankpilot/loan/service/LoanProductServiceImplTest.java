package com.bankpilot.loan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bankpilot.loan.LoanTestData;
import com.bankpilot.loan.dto.LoanProductResponse;
import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanCategory;
import com.bankpilot.loan.entity.LoanProduct;
import com.bankpilot.loan.repository.LoanProductRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LoanProductServiceImplTest {

    @Mock
    private LoanProductRepository repository;
    @InjectMocks
    private LoanProductServiceImpl service;

    @Test
    void nullCategoryListsAllProducts() {
        LoanProduct home = LoanTestData.product("HL-001", LoanCategory.HOME, "500000", "5000000", "8.5", "10.5",
                "40000", List.of(DocumentType.ID_PROOF));
        when(repository.findAllByOrderByProductIdAsc()).thenReturn(List.of(home, LoanTestData.personalLoan()));

        List<LoanProductResponse> result = service.listProducts(null);

        assertThat(result).extracting(LoanProductResponse::productId).containsExactly("HL-001", "PL-001");
        verify(repository, never()).findByCategoryOrderByProductIdAsc(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void categoryFiltersThroughTheRepository() {
        when(repository.findByCategoryOrderByProductIdAsc(LoanCategory.PERSONAL))
                .thenReturn(List.of(LoanTestData.personalLoan()));

        List<LoanProductResponse> result = service.listProducts(LoanCategory.PERSONAL);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).category()).isEqualTo(LoanCategory.PERSONAL);
        verify(repository, never()).findAllByOrderByProductIdAsc();
    }

    @Test
    void categoryWithoutProductsGivesEmptyList() {
        when(repository.findByCategoryOrderByProductIdAsc(LoanCategory.EDUCATION)).thenReturn(List.of());

        assertThat(service.listProducts(LoanCategory.EDUCATION)).isEmpty();
    }

    @Test
    void mapsEveryContractFieldIncludingRequiredDocuments() {
        when(repository.findAllByOrderByProductIdAsc()).thenReturn(List.of(LoanTestData.personalLoan()));

        LoanProductResponse response = service.listProducts(null).get(0);

        assertThat(response.productId()).isEqualTo("PL-001");
        assertThat(response.name()).isEqualTo("BankPilot PERSONAL Loan");
        assertThat(response.category()).isEqualTo(LoanCategory.PERSONAL);
        assertThat(response.minAmount()).isEqualByComparingTo("50000");
        assertThat(response.maxAmount()).isEqualByComparingTo("2000000");
        assertThat(response.interestRateFrom()).isEqualByComparingTo("10.5");
        assertThat(response.interestRateTo()).isEqualByComparingTo("14.5");
        assertThat(response.processingFeePercent()).isEqualByComparingTo("1.5");
        assertThat(response.prepaymentTerms()).isEqualTo("No charges after 6 months");
        assertThat(response.collateralRequired()).isFalse();
        assertThat(response.minMonthlyIncome()).isEqualByComparingTo("25000");
        assertThat(response.requiredDocuments()).containsExactlyElementsOf(LoanTestData.PERSONAL_DOCUMENTS);
    }
}

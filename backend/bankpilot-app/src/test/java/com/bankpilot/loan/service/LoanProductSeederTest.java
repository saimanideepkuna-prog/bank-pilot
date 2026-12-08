package com.bankpilot.loan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanCategory;
import com.bankpilot.loan.entity.LoanProduct;
import com.bankpilot.loan.repository.LoanProductRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LoanProductSeederTest {

    @Mock
    private LoanProductRepository repository;
    @InjectMocks
    private LoanProductSeeder seeder;
    @Captor
    private ArgumentCaptor<List<LoanProduct>> productsCaptor;

    @Test
    void seedsFiveProductsCoveringEveryCategoryWhenEmpty() {
        when(repository.count()).thenReturn(0L);

        seeder.run(null);

        verify(repository).saveAll(productsCaptor.capture());
        List<LoanProduct> products = productsCaptor.getValue();
        assertThat(products).extracting(LoanProduct::getProductId)
                .containsExactly("PL-001", "HL-001", "BL-001", "VL-001", "EL-001");
        assertThat(products).extracting(LoanProduct::getCategory)
                .containsExactlyInAnyOrder(LoanCategory.values());
        assertThat(products).allSatisfy(product -> {
            assertThat(product.getRequiredDocuments()).isNotEmpty();
            assertThat(product.getMinAmount()).isLessThan(product.getMaxAmount());
            assertThat(product.getInterestRateFrom()).isLessThan(product.getInterestRateTo());
        });
    }

    @Test
    void personalLoanMatchesTheContractExample() {
        when(repository.count()).thenReturn(0L);

        seeder.run(null);

        verify(repository).saveAll(productsCaptor.capture());
        LoanProduct personal = productsCaptor.getValue().get(0);
        assertThat(personal.getName()).isEqualTo("BankPilot Personal Loan");
        assertThat(personal.getCategory()).isEqualTo(LoanCategory.PERSONAL);
        assertThat(personal.getMinAmount()).isEqualByComparingTo("50000");
        assertThat(personal.getMaxAmount()).isEqualByComparingTo("2000000");
        assertThat(personal.getInterestRateFrom()).isEqualByComparingTo("10.5");
        assertThat(personal.getInterestRateTo()).isEqualByComparingTo("14.5");
        assertThat(personal.getProcessingFeePercent()).isEqualByComparingTo("1.5");
        assertThat(personal.getPrepaymentTerms()).isEqualTo("No charges after 6 months");
        assertThat(personal.isCollateralRequired()).isFalse();
        assertThat(personal.getMinMonthlyIncome()).isEqualByComparingTo("25000");
        assertThat(personal.getRequiredDocuments()).containsExactly(DocumentType.ID_PROOF,
                DocumentType.ADDRESS_PROOF, DocumentType.SALARY_SLIP, DocumentType.BANK_STATEMENT);
    }

    @Test
    void homeLoanRequiresCollateralAndOthersDoNot() {
        when(repository.count()).thenReturn(0L);

        seeder.run(null);

        verify(repository).saveAll(productsCaptor.capture());
        assertThat(productsCaptor.getValue()).filteredOn(LoanProduct::isCollateralRequired)
                .extracting(LoanProduct::getProductId).containsExactly("HL-001");
    }

    @Test
    void doesNothingWhenProductsAlreadyExist() {
        when(repository.count()).thenReturn(5L);

        seeder.run(null);

        verify(repository, never()).saveAll(anyIterable());
        verify(repository, never()).save(any());
    }
}

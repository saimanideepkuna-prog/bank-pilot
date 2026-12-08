package com.bankpilot.loan.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanCategory;
import com.bankpilot.loan.entity.LoanProduct;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

@DataJpaTest
class LoanProductRepositoryTest {

    @Autowired
    private LoanProductRepository repository;
    @Autowired
    private TestEntityManager entityManager;

    private static LoanProduct product(String id, LoanCategory category, DocumentType... documents) {
        LoanProduct product = new LoanProduct();
        product.setProductId(id);
        product.setName("Product " + id);
        product.setCategory(category);
        product.setMinAmount(new BigDecimal("50000.00"));
        product.setMaxAmount(new BigDecimal("2000000.00"));
        product.setInterestRateFrom(new BigDecimal("10.50"));
        product.setInterestRateTo(new BigDecimal("14.50"));
        product.setProcessingFeePercent(new BigDecimal("1.50"));
        product.setPrepaymentTerms("No charges after 6 months");
        product.setCollateralRequired(true);
        product.setMinMonthlyIncome(new BigDecimal("25000.00"));
        product.setRequiredDocuments(new ArrayList<>(List.of(documents)));
        return product;
    }

    @Test
    void savesAndReadsBackByStringIdWithAllFields() {
        repository.saveAndFlush(product("PL-X1", LoanCategory.PERSONAL, DocumentType.ID_PROOF));
        entityManager.clear();

        LoanProduct found = repository.findById("PL-X1").orElseThrow();

        assertThat(found.getName()).isEqualTo("Product PL-X1");
        assertThat(found.getCategory()).isEqualTo(LoanCategory.PERSONAL);
        assertThat(found.getMinAmount()).isEqualByComparingTo("50000");
        assertThat(found.getMaxAmount()).isEqualByComparingTo("2000000");
        assertThat(found.getInterestRateFrom()).isEqualByComparingTo("10.5");
        assertThat(found.getInterestRateTo()).isEqualByComparingTo("14.5");
        assertThat(found.getProcessingFeePercent()).isEqualByComparingTo("1.5");
        assertThat(found.getPrepaymentTerms()).isEqualTo("No charges after 6 months");
        assertThat(found.isCollateralRequired()).isTrue();
        assertThat(found.getMinMonthlyIncome()).isEqualByComparingTo("25000");
    }

    @Test
    void requiredDocumentsRoundTripKeepingOrder() {
        repository.saveAndFlush(product("PL-X2", LoanCategory.PERSONAL, DocumentType.SALARY_SLIP,
                DocumentType.ID_PROOF, DocumentType.OTHER));
        entityManager.clear();

        LoanProduct found = repository.findById("PL-X2").orElseThrow();

        assertThat(found.getRequiredDocuments())
                .containsExactly(DocumentType.SALARY_SLIP, DocumentType.ID_PROOF, DocumentType.OTHER);
    }

    @Test
    void productWithoutRequiredDocumentsIsAllowed() {
        repository.saveAndFlush(product("PL-X3", LoanCategory.PERSONAL));
        entityManager.clear();

        assertThat(repository.findById("PL-X3").orElseThrow().getRequiredDocuments()).isEmpty();
    }

    @Test
    void filtersByCategoryAndOrdersByProductId() {
        repository.saveAll(List.of(product("PL-B", LoanCategory.PERSONAL), product("HL-A", LoanCategory.HOME),
                product("PL-A", LoanCategory.PERSONAL)));
        repository.flush();

        assertThat(repository.findByCategoryOrderByProductIdAsc(LoanCategory.PERSONAL))
                .extracting(LoanProduct::getProductId).containsExactly("PL-A", "PL-B");
        assertThat(repository.findAllByOrderByProductIdAsc())
                .extracting(LoanProduct::getProductId).containsExactly("HL-A", "PL-A", "PL-B");
    }

    @Test
    void categoryWithNoRowsGivesEmptyList() {
        repository.saveAndFlush(product("HL-A", LoanCategory.HOME));

        assertThat(repository.findByCategoryOrderByProductIdAsc(LoanCategory.EDUCATION)).isEmpty();
    }

    @Test
    void unknownIdIsAbsent() {
        assertThat(repository.findById("NOPE")).isEmpty();
    }
}

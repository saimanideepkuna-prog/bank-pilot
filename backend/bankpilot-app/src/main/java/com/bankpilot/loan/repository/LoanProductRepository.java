package com.bankpilot.loan.repository;

import com.bankpilot.loan.entity.LoanCategory;
import com.bankpilot.loan.entity.LoanProduct;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoanProductRepository extends JpaRepository<LoanProduct, String> {

    List<LoanProduct> findByCategoryOrderByProductIdAsc(LoanCategory category);

    List<LoanProduct> findAllByOrderByProductIdAsc();
}

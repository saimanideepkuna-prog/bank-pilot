package com.bankpilot.loan.service;

import com.bankpilot.loan.dto.LoanProductResponse;
import com.bankpilot.loan.entity.LoanCategory;
import com.bankpilot.loan.entity.LoanProduct;
import com.bankpilot.loan.repository.LoanProductRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class LoanProductServiceImpl implements LoanProductService {

    private final LoanProductRepository loanProductRepository;

    public LoanProductServiceImpl(LoanProductRepository loanProductRepository) {
        this.loanProductRepository = loanProductRepository;
    }

    @Override
    public List<LoanProductResponse> listProducts(LoanCategory category) {
        List<LoanProduct> products = category == null
                ? loanProductRepository.findAllByOrderByProductIdAsc()
                : loanProductRepository.findByCategoryOrderByProductIdAsc(category);
        return products.stream().map(LoanProductMapper::toResponse).toList();
    }
}

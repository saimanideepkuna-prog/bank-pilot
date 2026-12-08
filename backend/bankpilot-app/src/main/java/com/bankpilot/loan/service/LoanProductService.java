package com.bankpilot.loan.service;

import com.bankpilot.loan.dto.LoanProductResponse;
import com.bankpilot.loan.entity.LoanCategory;
import java.util.List;

public interface LoanProductService {

    /** Lists the loan products, optionally restricted to one category (a null category means no filter). */
    List<LoanProductResponse> listProducts(LoanCategory category);
}

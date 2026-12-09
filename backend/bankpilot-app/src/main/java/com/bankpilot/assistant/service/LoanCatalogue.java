package com.bankpilot.assistant.service;

import com.bankpilot.assistant.dto.AssistantLoanProduct;
import java.util.List;

public interface LoanCatalogue {

    List<AssistantLoanProduct> currentProducts();
}

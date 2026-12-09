package com.bankpilot.assistant.service;

import com.bankpilot.assistant.dto.AssistantChatRequest;
import com.bankpilot.assistant.dto.AssistantChatResponse;
import com.bankpilot.assistant.dto.AssistantLoanProduct;
import com.bankpilot.assistant.dto.PythonAssistantRequest;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class LoanAssistantServiceImpl implements LoanAssistantService {

    private final LoanCatalogue loanCatalogue;
    private final PythonAssistantClient pythonAssistantClient;

    public LoanAssistantServiceImpl(
            LoanCatalogue loanCatalogue,
            PythonAssistantClient pythonAssistantClient) {
        this.loanCatalogue = loanCatalogue;
        this.pythonAssistantClient = pythonAssistantClient;
    }

    @Override
    public AssistantChatResponse chat(AssistantChatRequest request) {
        List<AssistantLoanProduct> products = loanCatalogue.currentProducts();
        return pythonAssistantClient.chat(new PythonAssistantRequest(
                request.message(),
                request.history(),
                request.groqConsent(),
                products));
    }
}

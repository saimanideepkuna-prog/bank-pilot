package com.bankpilot.loan.service;

import com.bankpilot.loan.dto.AnalyzeNeedRequest;
import com.bankpilot.loan.dto.NeedAnalysisResponse;

public interface LoanNeedAnalysisService {

    /** Suggests a loan category, product, required documents and likely eligibility, with reasons. */
    NeedAnalysisResponse analyze(AnalyzeNeedRequest request);
}

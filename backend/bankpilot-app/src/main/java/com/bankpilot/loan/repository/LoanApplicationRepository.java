package com.bankpilot.loan.repository;

import com.bankpilot.loan.entity.ApplicationStatus;
import com.bankpilot.loan.entity.LoanApplication;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoanApplicationRepository extends JpaRepository<LoanApplication, UUID> {

    boolean existsByLoanAccountNumber(String loanAccountNumber);

    List<LoanApplication> findByStatusIn(Collection<ApplicationStatus> statuses);
}

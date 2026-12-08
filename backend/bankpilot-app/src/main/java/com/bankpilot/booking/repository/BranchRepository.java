package com.bankpilot.booking.repository;

import com.bankpilot.booking.entity.Branch;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchRepository extends JpaRepository<Branch, String> {

    List<Branch> findByPinCode(String pinCode);

    List<Branch> findByPinCodeStartingWith(String prefix);
}

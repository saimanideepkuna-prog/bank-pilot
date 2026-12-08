package com.bankpilot.booking.repository;

import com.bankpilot.booking.entity.Officer;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfficerRepository extends JpaRepository<Officer, String> {

    List<Officer> findAllByOrderByOfficerIdAsc();

    List<Officer> findByBranchIdOrderByOfficerIdAsc(String branchId);
}

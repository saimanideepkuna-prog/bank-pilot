package com.bankpilot.notification.repository;

import com.bankpilot.notification.entity.PriorityDetail;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriorityDetailRepository extends JpaRepository<PriorityDetail, UUID> {
}

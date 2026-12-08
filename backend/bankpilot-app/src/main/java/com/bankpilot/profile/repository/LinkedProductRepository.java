package com.bankpilot.profile.repository;

import com.bankpilot.profile.entity.LinkedProduct;
import com.bankpilot.profile.entity.LinkedProductType;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LinkedProductRepository extends JpaRepository<LinkedProduct, UUID> {

    List<LinkedProduct> findByProfileIdOrderByCreatedAtAsc(UUID profileId);

    List<LinkedProduct> findByProfileIdAndProductTypeOrderByCreatedAtAsc(UUID profileId,
            LinkedProductType productType);
}

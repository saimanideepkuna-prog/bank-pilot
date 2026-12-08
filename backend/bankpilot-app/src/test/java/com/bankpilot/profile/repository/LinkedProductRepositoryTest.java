package com.bankpilot.profile.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.bankpilot.profile.entity.LinkedProduct;
import com.bankpilot.profile.entity.LinkedProductStatus;
import com.bankpilot.profile.entity.LinkedProductType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class LinkedProductRepositoryTest {

    private static final Instant T0 = Instant.parse("2026-12-07T10:00:00Z");

    @Autowired
    private LinkedProductRepository repository;

    private LinkedProduct link(UUID profileId, LinkedProductType type, String number, UUID applicationId,
            Instant createdAt) {
        LinkedProduct link = new LinkedProduct();
        link.setProfileId(profileId);
        link.setProductType(type);
        link.setProductNumber(number);
        link.setApplicationId(applicationId);
        link.setStatus(LinkedProductStatus.ACTIVE);
        link.setBalance(0d);
        link.setCurrency("INR");
        link.setCreatedAt(createdAt);
        return link;
    }

    @Test
    void savesAndReadsBackWithGeneratedUuidAndNullApplicationId() {
        UUID profileId = UUID.randomUUID();

        LinkedProduct saved = repository.saveAndFlush(link(profileId, LinkedProductType.ACCOUNT, "AC-1", null, T0));

        assertThat(saved.getLinkId()).isNotNull();
        LinkedProduct found = repository.findById(saved.getLinkId()).orElseThrow();
        assertThat(found.getProfileId()).isEqualTo(profileId);
        assertThat(found.getProductType()).isEqualTo(LinkedProductType.ACCOUNT);
        assertThat(found.getProductNumber()).isEqualTo("AC-1");
        assertThat(found.getApplicationId()).isNull();
        assertThat(found.getStatus()).isEqualTo(LinkedProductStatus.ACTIVE);
        assertThat(found.getBalance()).isZero();
        assertThat(found.getCurrency()).isEqualTo("INR");
        assertThat(found.getCreatedAt()).isEqualTo(T0);
    }

    @Test
    void persistsApplicationIdForDisbursedLoans() {
        UUID applicationId = UUID.randomUUID();

        LinkedProduct saved = repository.saveAndFlush(
                link(UUID.randomUUID(), LinkedProductType.LOAN, "LN-1", applicationId, T0));

        assertThat(repository.findById(saved.getLinkId()).orElseThrow().getApplicationId()).isEqualTo(applicationId);
    }

    @Test
    void listIsScopedToProfileAndOrderedByCreationTime() {
        UUID profileId = UUID.randomUUID();
        UUID otherProfileId = UUID.randomUUID();
        repository.save(link(profileId, LinkedProductType.CARD, "second", null, T0.plusSeconds(10)));
        repository.save(link(profileId, LinkedProductType.ACCOUNT, "first", null, T0));
        repository.save(link(profileId, LinkedProductType.LOAN, "third", null, T0.plusSeconds(20)));
        repository.save(link(otherProfileId, LinkedProductType.ACCOUNT, "other", null, T0));
        repository.flush();

        List<LinkedProduct> result = repository.findByProfileIdOrderByCreatedAtAsc(profileId);

        assertThat(result).extracting(LinkedProduct::getProductNumber).containsExactly("first", "second", "third");
    }

    @Test
    void productTypeFilterReturnsOnlyMatchingLinksOfTheProfile() {
        UUID profileId = UUID.randomUUID();
        repository.save(link(profileId, LinkedProductType.LOAN, "LN-1", null, T0));
        repository.save(link(profileId, LinkedProductType.ACCOUNT, "AC-1", null, T0.plusSeconds(1)));
        repository.save(link(profileId, LinkedProductType.LOAN, "LN-2", null, T0.plusSeconds(2)));
        repository.save(link(UUID.randomUUID(), LinkedProductType.LOAN, "LN-other", null, T0));
        repository.flush();

        List<LinkedProduct> loans = repository.findByProfileIdAndProductTypeOrderByCreatedAtAsc(profileId,
                LinkedProductType.LOAN);

        assertThat(loans).extracting(LinkedProduct::getProductNumber).containsExactly("LN-1", "LN-2");
        assertThat(repository.findByProfileIdAndProductTypeOrderByCreatedAtAsc(profileId, LinkedProductType.CARD))
                .isEmpty();
    }

    @Test
    void duplicateProductNumbersForOneProfileAreAllowed() {
        UUID profileId = UUID.randomUUID();
        repository.save(link(profileId, LinkedProductType.ACCOUNT, "DUP-1", null, T0));
        repository.save(link(profileId, LinkedProductType.ACCOUNT, "DUP-1", null, T0.plusSeconds(1)));
        repository.flush();

        assertThat(repository.findByProfileIdOrderByCreatedAtAsc(profileId)).hasSize(2);
    }

    @Test
    void profileWithoutLinksYieldsEmptyList() {
        assertThat(repository.findByProfileIdOrderByCreatedAtAsc(UUID.randomUUID())).isEmpty();
    }
}

package com.bankpilot.profile.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.bankpilot.profile.entity.Profile;
import com.bankpilot.profile.entity.ProfileType;
import com.bankpilot.profile.entity.Tier;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class ProfileRepositoryTest {

    @Autowired
    private ProfileRepository profileRepository;

    @Test
    void savesAndReadsBackProfile() {
        Profile profile = new Profile();
        profile.setProfileType(ProfileType.INDIVIDUAL);
        profile.setName("Priya Sharma");
        profile.setEmail("priya@example.com");
        profile.setPhone("+919876543210");
        profile.setTier(Tier.STANDARD);
        profile.setCreatedAt(Instant.now());

        Profile saved = profileRepository.saveAndFlush(profile);

        assertThat(saved.getProfileId()).isNotNull();
        Profile found = profileRepository.findById(saved.getProfileId()).orElseThrow();
        assertThat(found.getProfileType()).isEqualTo(ProfileType.INDIVIDUAL);
        assertThat(found.getTier()).isEqualTo(Tier.STANDARD);
        assertThat(found.getName()).isEqualTo("Priya Sharma");
        assertThat(found.getEmail()).isEqualTo("priya@example.com");
        assertThat(found.getPhone()).isEqualTo("+919876543210");
        assertThat(found.getCreatedAt()).isNotNull();
    }
}

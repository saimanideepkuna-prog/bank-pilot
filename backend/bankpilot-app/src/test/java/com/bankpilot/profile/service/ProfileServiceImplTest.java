package com.bankpilot.profile.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bankpilot.profile.entity.Profile;
import com.bankpilot.profile.entity.ProfileType;
import com.bankpilot.profile.entity.Tier;
import com.bankpilot.profile.repository.ProfileRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProfileServiceImplTest {

    @Mock
    private ProfileRepository profileRepository;

    @InjectMocks
    private ProfileServiceImpl profileService;

    @Test
    void createsIndividualStandardProfileAndReturnsItsId() {
        UUID id = UUID.randomUUID();
        when(profileRepository.save(any(Profile.class))).thenAnswer(invocation -> {
            Profile profile = invocation.getArgument(0);
            profile.setProfileId(id);
            return profile;
        });

        UUID result = profileService.createCustomerProfile("Priya", "priya@example.com", "+91");

        ArgumentCaptor<Profile> captor = ArgumentCaptor.forClass(Profile.class);
        verify(profileRepository).save(captor.capture());
        Profile saved = captor.getValue();
        assertThat(result).isEqualTo(id);
        assertThat(saved.getProfileType()).isEqualTo(ProfileType.INDIVIDUAL);
        assertThat(saved.getTier()).isEqualTo(Tier.STANDARD);
        assertThat(saved.getName()).isEqualTo("Priya");
        assertThat(saved.getEmail()).isEqualTo("priya@example.com");
        assertThat(saved.getPhone()).isEqualTo("+91");
        assertThat(saved.getCreatedAt()).isBeforeOrEqualTo(Instant.now());
    }
}

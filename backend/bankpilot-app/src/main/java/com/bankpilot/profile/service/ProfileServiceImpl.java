package com.bankpilot.profile.service;

import com.bankpilot.profile.entity.Profile;
import com.bankpilot.profile.entity.ProfileType;
import com.bankpilot.profile.entity.Tier;
import com.bankpilot.profile.repository.ProfileRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProfileServiceImpl implements ProfileService {

    private final ProfileRepository profileRepository;

    public ProfileServiceImpl(ProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    @Override
    public UUID createCustomerProfile(String name, String email, String phone) {
        Profile profile = new Profile();
        profile.setProfileType(ProfileType.INDIVIDUAL);
        profile.setName(name);
        profile.setEmail(email);
        profile.setPhone(phone);
        profile.setTier(Tier.STANDARD);
        profile.setCreatedAt(Instant.now());
        return profileRepository.save(profile).getProfileId();
    }
}

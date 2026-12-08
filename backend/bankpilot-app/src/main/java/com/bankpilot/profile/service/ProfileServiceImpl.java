package com.bankpilot.profile.service;

import com.bankpilot.profile.dto.CreateProfileRequest;
import com.bankpilot.profile.dto.LinkProductRequest;
import com.bankpilot.profile.dto.LinkedProductResponse;
import com.bankpilot.profile.dto.ProfileResponse;
import com.bankpilot.profile.entity.LinkedProduct;
import com.bankpilot.profile.entity.LinkedProductStatus;
import com.bankpilot.profile.entity.LinkedProductType;
import com.bankpilot.profile.entity.Profile;
import com.bankpilot.profile.entity.ProfileType;
import com.bankpilot.profile.entity.Tier;
import com.bankpilot.profile.exception.ProfileNotFoundException;
import com.bankpilot.profile.repository.LinkedProductRepository;
import com.bankpilot.profile.repository.ProfileRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProfileServiceImpl implements ProfileService {

    private static final String DEFAULT_CURRENCY = "INR";

    private final ProfileRepository profileRepository;
    private final LinkedProductRepository linkedProductRepository;

    public ProfileServiceImpl(ProfileRepository profileRepository, LinkedProductRepository linkedProductRepository) {
        this.profileRepository = profileRepository;
        this.linkedProductRepository = linkedProductRepository;
    }

    @Override
    public UUID createCustomerProfile(String name, String email, String phone) {
        return save(ProfileType.INDIVIDUAL, name, email, phone).getProfileId();
    }

    @Override
    public ProfileResponse createProfile(CreateProfileRequest request) {
        return toResponse(save(request.profileType(), request.name(), request.email(), request.phone()));
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileResponse getProfile(UUID profileId) {
        return toResponse(profileRepository.findById(profileId).orElseThrow(ProfileNotFoundException::new));
    }

    @Override
    public LinkedProductResponse linkProduct(UUID profileId, LinkProductRequest request) {
        return saveLink(profileId, request.productType(), request.productNumber(), null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LinkedProductResponse> listLinkedProducts(UUID profileId, LinkedProductType productType) {
        requireProfile(profileId);
        List<LinkedProduct> links = productType == null
                ? linkedProductRepository.findByProfileIdOrderByCreatedAtAsc(profileId)
                : linkedProductRepository.findByProfileIdAndProductTypeOrderByCreatedAtAsc(profileId, productType);
        return links.stream().map(this::toResponse).toList();
    }

    @Override
    public LinkedProductResponse linkDisbursedLoan(UUID profileId, UUID applicationId, String loanAccountNumber) {
        return saveLink(profileId, LinkedProductType.LOAN, loanAccountNumber, applicationId);
    }

    private Profile save(ProfileType profileType, String name, String email, String phone) {
        Profile profile = new Profile();
        profile.setProfileType(profileType);
        profile.setName(name);
        profile.setEmail(email);
        profile.setPhone(phone);
        profile.setTier(Tier.STANDARD);
        profile.setCreatedAt(now());
        return profileRepository.save(profile);
    }

    private LinkedProductResponse saveLink(UUID profileId, LinkedProductType productType, String productNumber,
            UUID applicationId) {
        requireProfile(profileId);
        LinkedProduct link = new LinkedProduct();
        link.setProfileId(profileId);
        link.setProductType(productType);
        link.setProductNumber(productNumber);
        link.setApplicationId(applicationId);
        link.setStatus(LinkedProductStatus.ACTIVE);
        link.setBalance(0d);
        link.setCurrency(DEFAULT_CURRENCY);
        link.setCreatedAt(now());
        return toResponse(linkedProductRepository.save(link));
    }

    /** Truncated to the column precision so the value returned on create equals the value read back later. */
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private void requireProfile(UUID profileId) {
        if (!profileRepository.existsById(profileId)) {
            throw new ProfileNotFoundException();
        }
    }

    private ProfileResponse toResponse(Profile profile) {
        return new ProfileResponse(profile.getProfileId(), profile.getProfileType(), profile.getName(),
                profile.getEmail(), profile.getPhone(), profile.getTier(), profile.getCreatedAt());
    }

    private LinkedProductResponse toResponse(LinkedProduct link) {
        return new LinkedProductResponse(link.getLinkId(), link.getProfileId(), link.getProductType(),
                link.getProductNumber(), link.getApplicationId(), link.getStatus(), link.getBalance(),
                link.getCurrency());
    }
}

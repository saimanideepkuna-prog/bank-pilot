package com.bankpilot.profile.service;

import com.bankpilot.profile.dto.CreateProfileRequest;
import com.bankpilot.profile.dto.LinkProductRequest;
import com.bankpilot.profile.dto.LinkedProductResponse;
import com.bankpilot.profile.dto.ProfileResponse;
import com.bankpilot.profile.entity.LinkedProductType;
import java.util.List;
import java.util.UUID;

public interface ProfileService {

    UUID createCustomerProfile(String name, String email, String phone);

    ProfileResponse createProfile(CreateProfileRequest request);

    ProfileResponse getProfile(UUID profileId);

    LinkedProductResponse linkProduct(UUID profileId, LinkProductRequest request);

    /** Lists the links of a profile, optionally filtered by type (a null type means no filter). */
    List<LinkedProductResponse> listLinkedProducts(UUID profileId, LinkedProductType productType);

    /**
     * Service-level hook for the loan application feature: links a disbursed loan to the profile as a LOAN
     * product carrying the originating application id. Not exposed over HTTP.
     */
    LinkedProductResponse linkDisbursedLoan(UUID profileId, UUID applicationId, String loanAccountNumber);
}

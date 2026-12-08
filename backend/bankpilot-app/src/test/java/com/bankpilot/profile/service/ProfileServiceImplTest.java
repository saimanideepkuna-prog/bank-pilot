package com.bankpilot.profile.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
import java.util.List;
import java.util.Optional;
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
    @Mock
    private LinkedProductRepository linkedProductRepository;

    @InjectMocks
    private ProfileServiceImpl profileService;

    private void stubProfileSaveWithId(UUID id) {
        when(profileRepository.save(any(Profile.class))).thenAnswer(invocation -> {
            Profile profile = invocation.getArgument(0);
            profile.setProfileId(id);
            return profile;
        });
    }

    private void stubLinkSave(UUID linkId) {
        when(linkedProductRepository.save(any(LinkedProduct.class))).thenAnswer(invocation -> {
            LinkedProduct link = invocation.getArgument(0);
            link.setLinkId(linkId);
            return link;
        });
    }

    private static Profile profileEntity(UUID id) {
        Profile profile = new Profile();
        profile.setProfileId(id);
        profile.setProfileType(ProfileType.SMALL_BUSINESS);
        profile.setName("Sharma Traders");
        profile.setEmail("traders@example.com");
        profile.setPhone("+911234567890");
        profile.setTier(Tier.PREMIUM);
        profile.setCreatedAt(Instant.parse("2026-12-07T10:15:30Z"));
        return profile;
    }

    private static LinkedProduct linkEntity(UUID profileId, LinkedProductType type, String number) {
        LinkedProduct link = new LinkedProduct();
        link.setLinkId(UUID.randomUUID());
        link.setProfileId(profileId);
        link.setProductType(type);
        link.setProductNumber(number);
        link.setStatus(LinkedProductStatus.CLOSED);
        link.setBalance(250000.5);
        link.setCurrency("USD");
        link.setCreatedAt(Instant.now());
        return link;
    }

    // ---- createCustomerProfile (existing behaviour) ----

    @Test
    void createsIndividualStandardProfileAndReturnsItsId() {
        UUID id = UUID.randomUUID();
        stubProfileSaveWithId(id);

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

    // ---- createProfile ----

    @Test
    void createProfileAppliesStandardTierAndMapsEveryField() {
        UUID id = UUID.randomUUID();
        stubProfileSaveWithId(id);
        Instant before = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);

        ProfileResponse response = profileService.createProfile(
                new CreateProfileRequest(ProfileType.JOINT, "Priya and Rahul", "joint@example.com", "+9100"));

        ArgumentCaptor<Profile> captor = ArgumentCaptor.forClass(Profile.class);
        verify(profileRepository).save(captor.capture());
        assertThat(captor.getValue().getProfileType()).isEqualTo(ProfileType.JOINT);
        assertThat(response.profileId()).isEqualTo(id);
        assertThat(response.profileType()).isEqualTo(ProfileType.JOINT);
        assertThat(response.name()).isEqualTo("Priya and Rahul");
        assertThat(response.email()).isEqualTo("joint@example.com");
        assertThat(response.phone()).isEqualTo("+9100");
        assertThat(response.tier()).isEqualTo(Tier.STANDARD);
        assertThat(response.createdAt()).isNotNull().isBetween(before, Instant.now());
    }

    // ---- getProfile ----

    @Test
    void getProfileReturnsMappedProfile() {
        UUID id = UUID.randomUUID();
        when(profileRepository.findById(id)).thenReturn(Optional.of(profileEntity(id)));

        ProfileResponse response = profileService.getProfile(id);

        assertThat(response.profileId()).isEqualTo(id);
        assertThat(response.profileType()).isEqualTo(ProfileType.SMALL_BUSINESS);
        assertThat(response.name()).isEqualTo("Sharma Traders");
        assertThat(response.email()).isEqualTo("traders@example.com");
        assertThat(response.phone()).isEqualTo("+911234567890");
        assertThat(response.tier()).isEqualTo(Tier.PREMIUM);
        assertThat(response.createdAt()).isEqualTo(Instant.parse("2026-12-07T10:15:30Z"));
    }

    @Test
    void getProfileThrowsNotFoundForUnknownId() {
        UUID id = UUID.randomUUID();
        when(profileRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profileService.getProfile(id))
                .isInstanceOf(ProfileNotFoundException.class)
                .hasMessage("Profile not found");
    }

    // ---- linkProduct ----

    @Test
    void linkProductAppliesManualDefaults() {
        UUID profileId = UUID.randomUUID();
        UUID linkId = UUID.randomUUID();
        when(profileRepository.existsById(profileId)).thenReturn(true);
        stubLinkSave(linkId);

        LinkedProductResponse response = profileService.linkProduct(profileId,
                new LinkProductRequest(LinkedProductType.ACCOUNT, "AC-001"));

        ArgumentCaptor<LinkedProduct> captor = ArgumentCaptor.forClass(LinkedProduct.class);
        verify(linkedProductRepository).save(captor.capture());
        LinkedProduct saved = captor.getValue();
        assertThat(saved.getProfileId()).isEqualTo(profileId);
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(response.linkId()).isEqualTo(linkId);
        assertThat(response.profileId()).isEqualTo(profileId);
        assertThat(response.productType()).isEqualTo(LinkedProductType.ACCOUNT);
        assertThat(response.productNumber()).isEqualTo("AC-001");
        assertThat(response.applicationId()).isNull();
        assertThat(response.status()).isEqualTo(LinkedProductStatus.ACTIVE);
        assertThat(response.balance()).isZero();
        assertThat(response.currency()).isEqualTo("INR");
    }

    @Test
    void linkProductForUnknownProfileThrowsNotFoundAndSavesNothing() {
        UUID profileId = UUID.randomUUID();
        when(profileRepository.existsById(profileId)).thenReturn(false);

        assertThatThrownBy(() -> profileService.linkProduct(profileId,
                new LinkProductRequest(LinkedProductType.CARD, "CD-1")))
                .isInstanceOf(ProfileNotFoundException.class);

        verify(linkedProductRepository, never()).save(any());
    }

    @Test
    void linkingTheSameProductNumberTwiceSucceeds() {
        UUID profileId = UUID.randomUUID();
        when(profileRepository.existsById(profileId)).thenReturn(true);
        stubLinkSave(UUID.randomUUID());
        LinkProductRequest request = new LinkProductRequest(LinkedProductType.ACCOUNT, "DUP-1");

        assertThatCode(() -> {
            profileService.linkProduct(profileId, request);
            profileService.linkProduct(profileId, request);
        }).doesNotThrowAnyException();

        verify(linkedProductRepository, org.mockito.Mockito.times(2)).save(any(LinkedProduct.class));
    }

    // ---- listLinkedProducts ----

    @Test
    void listWithoutFilterReturnsAllMappedLinks() {
        UUID profileId = UUID.randomUUID();
        LinkedProduct account = linkEntity(profileId, LinkedProductType.ACCOUNT, "AC-1");
        LinkedProduct loan = linkEntity(profileId, LinkedProductType.LOAN, "LN-1");
        loan.setApplicationId(UUID.randomUUID());
        when(profileRepository.existsById(profileId)).thenReturn(true);
        when(linkedProductRepository.findByProfileIdOrderByCreatedAtAsc(profileId)).thenReturn(List.of(account, loan));

        List<LinkedProductResponse> result = profileService.listLinkedProducts(profileId, null);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).productNumber()).isEqualTo("AC-1");
        assertThat(result.get(0).status()).isEqualTo(LinkedProductStatus.CLOSED);
        assertThat(result.get(0).balance()).isEqualTo(250000.5);
        assertThat(result.get(0).currency()).isEqualTo("USD");
        assertThat(result.get(1).applicationId()).isEqualTo(loan.getApplicationId());
        verify(linkedProductRepository, never()).findByProfileIdAndProductTypeOrderByCreatedAtAsc(any(), any());
    }

    @Test
    void listWithFilterUsesTheTypedQuery() {
        UUID profileId = UUID.randomUUID();
        LinkedProduct loan = linkEntity(profileId, LinkedProductType.LOAN, "LN-1");
        when(profileRepository.existsById(profileId)).thenReturn(true);
        when(linkedProductRepository.findByProfileIdAndProductTypeOrderByCreatedAtAsc(profileId,
                LinkedProductType.LOAN)).thenReturn(List.of(loan));

        List<LinkedProductResponse> result = profileService.listLinkedProducts(profileId, LinkedProductType.LOAN);

        assertThat(result).extracting(LinkedProductResponse::productNumber).containsExactly("LN-1");
        verify(linkedProductRepository, never()).findByProfileIdOrderByCreatedAtAsc(any());
    }

    @Test
    void listReturnsEmptyListWhenProfileHasNoLinks() {
        UUID profileId = UUID.randomUUID();
        when(profileRepository.existsById(profileId)).thenReturn(true);
        when(linkedProductRepository.findByProfileIdOrderByCreatedAtAsc(profileId)).thenReturn(List.of());

        assertThat(profileService.listLinkedProducts(profileId, null)).isEmpty();
    }

    @Test
    void listForUnknownProfileThrowsNotFoundWithoutQueryingLinks() {
        UUID profileId = UUID.randomUUID();
        when(profileRepository.existsById(profileId)).thenReturn(false);

        assertThatThrownBy(() -> profileService.listLinkedProducts(profileId, LinkedProductType.CARD))
                .isInstanceOf(ProfileNotFoundException.class);

        verifyNoInteractions(linkedProductRepository);
    }

    // ---- linkDisbursedLoan (AC7 hook) ----

    @Test
    void linkDisbursedLoanCreatesActiveLoanLinkCarryingTheApplicationId() {
        UUID profileId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();
        UUID linkId = UUID.randomUUID();
        when(profileRepository.existsById(profileId)).thenReturn(true);
        stubLinkSave(linkId);

        LinkedProductResponse response = profileService.linkDisbursedLoan(profileId, applicationId, "LN-2024-000456");

        ArgumentCaptor<LinkedProduct> captor = ArgumentCaptor.forClass(LinkedProduct.class);
        verify(linkedProductRepository).save(captor.capture());
        LinkedProduct saved = captor.getValue();
        assertThat(saved.getProductType()).isEqualTo(LinkedProductType.LOAN);
        assertThat(saved.getApplicationId()).isEqualTo(applicationId);
        assertThat(saved.getProductNumber()).isEqualTo("LN-2024-000456");
        assertThat(saved.getStatus()).isEqualTo(LinkedProductStatus.ACTIVE);
        assertThat(saved.getBalance()).isZero();
        assertThat(saved.getCurrency()).isEqualTo("INR");
        assertThat(response.linkId()).isEqualTo(linkId);
        assertThat(response.profileId()).isEqualTo(profileId);
        assertThat(response.applicationId()).isEqualTo(applicationId);
        assertThat(response.productType()).isEqualTo(LinkedProductType.LOAN);
    }

    @Test
    void linkDisbursedLoanForUnknownProfileThrowsNotFoundAndSavesNothing() {
        UUID profileId = UUID.randomUUID();
        when(profileRepository.existsById(profileId)).thenReturn(false);

        assertThatThrownBy(() -> profileService.linkDisbursedLoan(profileId, UUID.randomUUID(), "LN-1"))
                .isInstanceOf(ProfileNotFoundException.class);

        verify(linkedProductRepository, never()).save(any());
    }
}

package com.bankpilot.profile.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.bankpilot.profile.entity.LinkedProductStatus;
import com.bankpilot.profile.entity.LinkedProductType;
import com.bankpilot.profile.entity.ProfileType;
import com.bankpilot.profile.entity.Tier;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ProfileDtoTest {

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static Set<String> violations(Object dto) {
        return VALIDATOR.validate(dto).stream().map(ConstraintViolation::getMessage).collect(Collectors.toSet());
    }

    // 64-char local part plus dotted labels of at most 63 chars so only the total length varies.
    private static String emailOfLength(int total) {
        String domain = "b".repeat(63) + "." + "b".repeat(63) + "." + "b".repeat(total - 64 - 1 - 63 - 1 - 63 - 1 - 4)
                + ".com";
        return "a".repeat(64) + "@" + domain;
    }

    private static CreateProfileRequest profile(ProfileType type, String name, String email, String phone) {
        return new CreateProfileRequest(type, name, email, phone);
    }

    private static CreateProfileRequest validProfile() {
        return profile(ProfileType.INDIVIDUAL, "Priya Sharma", "priya.sharma@example.com", "+919876543210");
    }

    // ---- CreateProfileRequest ----

    @Test
    void validProfileRequestHasNoViolations() {
        assertThat(violations(validProfile())).isEmpty();
    }

    @Test
    void missingProfileTypeIsRejected() {
        assertThat(violations(profile(null, "n", "n@example.com", "1"))).containsExactly("profileType is mandatory");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void missingOrBlankNameIsRejected(String name) {
        assertThat(violations(profile(ProfileType.JOINT, name, "n@example.com", "1")))
                .containsExactly("name is mandatory");
    }

    @ParameterizedTest
    @NullAndEmptySource
    void missingOrEmptyEmailIsRejected(String email) {
        assertThat(violations(profile(ProfileType.JOINT, "n", email, "1"))).containsExactly("email is mandatory");
    }

    @Test
    void whitespaceOnlyEmailIsRejectedAsMandatoryAndInvalid() {
        assertThat(violations(profile(ProfileType.JOINT, "n", "  ", "1")))
                .containsExactlyInAnyOrder("email is mandatory", "email is invalid");
    }

    @ParameterizedTest
    @ValueSource(strings = {"no-at-sign", "a@", "@example.com"})
    void malformedEmailIsRejected(String email) {
        assertThat(violations(profile(ProfileType.JOINT, "n", email, "1"))).containsExactly("email is invalid");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void missingOrBlankPhoneIsRejected(String phone) {
        assertThat(violations(profile(ProfileType.SMALL_BUSINESS, "n", "n@example.com", phone)))
                .containsExactly("phone is mandatory");
    }

    @Test
    void nameAndPhoneBoundaryIs255Characters() {
        assertThat(violations(profile(ProfileType.INDIVIDUAL, "n".repeat(255), "n@example.com", "9".repeat(255))))
                .isEmpty();
        assertThat(violations(profile(ProfileType.INDIVIDUAL, "n".repeat(256), "n@example.com", "1")))
                .containsExactly("name must be at most 255 characters");
        assertThat(violations(profile(ProfileType.INDIVIDUAL, "n", "n@example.com", "9".repeat(256))))
                .containsExactly("phone must be at most 255 characters");
    }

    @Test
    void emailBoundaryIs255Characters() {
        assertThat(emailOfLength(255)).hasSize(255);
        assertThat(violations(profile(ProfileType.INDIVIDUAL, "n", emailOfLength(255), "1"))).isEmpty();
        assertThat(violations(profile(ProfileType.INDIVIDUAL, "n", emailOfLength(256), "1")))
                .contains("email must be at most 255 characters");
    }

    @Test
    void phoneHasNoFormatCheck() {
        assertThat(violations(profile(ProfileType.INDIVIDUAL, "n", "n@example.com", "call me maybe #1"))).isEmpty();
    }

    @Test
    void profileToStringsOmitEmailAndPhone() {
        CreateProfileRequest request = validProfile();
        ProfileResponse response = new ProfileResponse(UUID.randomUUID(), ProfileType.INDIVIDUAL, "Priya Sharma",
                "priya.sharma@example.com", "+919876543210", Tier.STANDARD, Instant.now());

        assertThat(request.toString()).contains("INDIVIDUAL").doesNotContain("priya.sharma@example.com",
                "+919876543210");
        assertThat(response.toString()).contains("STANDARD").doesNotContain("priya.sharma@example.com",
                "+919876543210");
    }

    // ---- LinkProductRequest ----

    @Test
    void validLinkRequestHasNoViolations() {
        assertThat(violations(new LinkProductRequest(LinkedProductType.LOAN, "LN-2024-000456"))).isEmpty();
    }

    @Test
    void missingProductTypeIsRejected() {
        assertThat(violations(new LinkProductRequest(null, "AC-1"))).containsExactly("productType is mandatory");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void missingOrBlankProductNumberIsRejected(String number) {
        assertThat(violations(new LinkProductRequest(LinkedProductType.ACCOUNT, number)))
                .containsExactly("productNumber is mandatory");
    }

    @Test
    void productNumberBoundaryIs255CharactersAndHasNoFormatCheck() {
        assertThat(violations(new LinkProductRequest(LinkedProductType.CARD, "x".repeat(255)))).isEmpty();
        assertThat(violations(new LinkProductRequest(LinkedProductType.CARD, "x".repeat(256))))
                .containsExactly("productNumber must be at most 255 characters");
        assertThat(violations(new LinkProductRequest(LinkedProductType.CARD, "!! odd / number ??"))).isEmpty();
    }

    // ---- response DTOs ----

    @Test
    void linkedProductResponseCarriesAllFields() {
        UUID linkId = UUID.randomUUID();
        UUID profileId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();

        LinkedProductResponse response = new LinkedProductResponse(linkId, profileId, LinkedProductType.LOAN,
                "LN-1", applicationId, LinkedProductStatus.CLOSED, 12.5, "INR");

        assertThat(response.linkId()).isEqualTo(linkId);
        assertThat(response.profileId()).isEqualTo(profileId);
        assertThat(response.applicationId()).isEqualTo(applicationId);
        assertThat(response.status()).isEqualTo(LinkedProductStatus.CLOSED);
        assertThat(response.balance()).isEqualTo(12.5);
    }
}

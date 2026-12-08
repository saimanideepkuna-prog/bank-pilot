package com.bankpilot.profile.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bankpilot.auth.dto.UserResponse;
import com.bankpilot.auth.entity.UserType;
import com.bankpilot.auth.exception.UnauthorizedException;
import com.bankpilot.auth.service.AuthService;
import com.bankpilot.profile.dto.CreateProfileRequest;
import com.bankpilot.profile.dto.LinkProductRequest;
import com.bankpilot.profile.dto.LinkedProductResponse;
import com.bankpilot.profile.dto.ProfileResponse;
import com.bankpilot.profile.entity.LinkedProductStatus;
import com.bankpilot.profile.entity.LinkedProductType;
import com.bankpilot.profile.entity.ProfileType;
import com.bankpilot.profile.entity.Tier;
import com.bankpilot.profile.exception.ProfileNotFoundException;
import com.bankpilot.profile.service.ProfileService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(ProfileController.class)
class ProfileControllerTest {

    private static final String KEY = "bp_valid";
    private static final UUID PROFILE_ID = UUID.fromString("3fa85f64-5717-4562-b3fc-2c963f66afa6");
    private static final UUID LINK_ID = UUID.fromString("9b2d7a1e-4c3f-4f55-8a0e-5d1c2b3a4e6f");
    private static final UUID APPLICATION_ID = UUID.fromString("7c9e6679-7425-40de-944b-e07fc1f90ae7");
    private static final Instant CREATED_AT = Instant.parse("2026-12-07T10:15:30Z");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockBean
    private ProfileService profileService;
    @MockBean
    private AuthService authService;

    @BeforeEach
    void stubApiKeys() {
        when(authService.resolveApiKey(KEY)).thenReturn(new UserResponse(UUID.randomUUID(), UserType.CUSTOMER,
                "priya.sharma", "Priya Sharma", "priya.sharma@example.com", "+919876543210", null, PROFILE_ID));
        when(authService.resolveApiKey(isNull())).thenThrow(new UnauthorizedException());
        when(authService.resolveApiKey("bp_invalid")).thenThrow(new UnauthorizedException());
    }

    // ---- helpers ----

    private static Map<String, Object> profileBody() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("profileType", "INDIVIDUAL");
        body.put("name", "Priya Sharma");
        body.put("email", "priya.sharma@example.com");
        body.put("phone", "+919876543210");
        return body;
    }

    private static Map<String, Object> linkBody() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("productType", "LOAN");
        body.put("productNumber", "LN-2024-000456");
        return body;
    }

    private static ProfileResponse profileResponse() {
        return new ProfileResponse(PROFILE_ID, ProfileType.INDIVIDUAL, "Priya Sharma", "priya.sharma@example.com",
                "+919876543210", Tier.STANDARD, CREATED_AT);
    }

    private static LinkedProductResponse linkResponse(LinkedProductType type, UUID applicationId) {
        return new LinkedProductResponse(LINK_ID, PROFILE_ID, type, "LN-2024-000456", applicationId,
                LinkedProductStatus.ACTIVE, 0d, "INR");
    }

    // 64-char local part plus dotted labels of at most 63 chars so only the total length varies.
    private static String emailOfLength(int total) {
        String domain = "b".repeat(63) + "." + "b".repeat(63) + "." + "b".repeat(total - 64 - 1 - 63 - 1 - 63 - 1 - 4)
                + ".com";
        return "a".repeat(64) + "@" + domain;
    }

    private ResultActions postJson(String path, String key, Object body) throws Exception {
        MockHttpServletRequestBuilder request = post(path).contentType(MediaType.APPLICATION_JSON)
                .content(body instanceof String raw ? raw : objectMapper.writeValueAsString(body));
        if (key != null) {
            request.header("x-api-key", key);
        }
        return mockMvc.perform(request);
    }

    private ResultActions getJson(String path, String key) throws Exception {
        MockHttpServletRequestBuilder request = get(path);
        if (key != null) {
            request.header("x-api-key", key);
        }
        return mockMvc.perform(request);
    }

    private static String links(UUID profileId) {
        return "/profiles/" + profileId + "/linked-products";
    }

    // ---- POST /profiles ----

    @Test
    void createProfileReturns201WithFullProfileAndStandardTier() throws Exception {
        when(profileService.createProfile(any())).thenReturn(profileResponse());

        postJson("/profiles", KEY, profileBody())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.profileId").value(PROFILE_ID.toString()))
                .andExpect(jsonPath("$.profileType").value("INDIVIDUAL"))
                .andExpect(jsonPath("$.name").value("Priya Sharma"))
                .andExpect(jsonPath("$.email").value("priya.sharma@example.com"))
                .andExpect(jsonPath("$.phone").value("+919876543210"))
                .andExpect(jsonPath("$.tier").value("STANDARD"))
                .andExpect(jsonPath("$.createdAt").value("2026-12-07T10:15:30Z"));

        ArgumentCaptor<CreateProfileRequest> captor = ArgumentCaptor.forClass(CreateProfileRequest.class);
        verify(profileService).createProfile(captor.capture());
        org.assertj.core.api.Assertions.assertThat(captor.getValue().profileType()).isEqualTo(ProfileType.INDIVIDUAL);
        org.assertj.core.api.Assertions.assertThat(captor.getValue().name()).isEqualTo("Priya Sharma");
    }

    @ParameterizedTest
    @ValueSource(strings = {"INDIVIDUAL", "JOINT", "SMALL_BUSINESS"})
    void createProfileAcceptsEveryProfileType(String type) throws Exception {
        when(profileService.createProfile(any())).thenReturn(profileResponse());
        Map<String, Object> body = profileBody();
        body.put("profileType", type);

        postJson("/profiles", KEY, body).andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"profileType", "name", "email", "phone"})
    void createProfileMissingMandatoryFieldReturns400(String field) throws Exception {
        Map<String, Object> body = profileBody();
        body.remove(field);

        postJson("/profiles", KEY, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value(field + " is mandatory"));

        verifyNoInteractions(profileService);
    }

    @Test
    void createProfileBlankNameReturns400() throws Exception {
        Map<String, Object> body = profileBody();
        body.put("name", "   ");

        postJson("/profiles", KEY, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("name is mandatory"));
    }

    @Test
    void createProfileInvalidEmailReturns400() throws Exception {
        Map<String, Object> body = profileBody();
        body.put("email", "not-an-email");

        postJson("/profiles", KEY, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("email is invalid"));

        verifyNoInteractions(profileService);
    }

    @Test
    void createProfileInvalidProfileTypeReturns400() throws Exception {
        Map<String, Object> body = profileBody();
        body.put("profileType", "CORPORATE");

        postJson("/profiles", KEY, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        verifyNoInteractions(profileService);
    }

    @Test
    void createProfileTextFieldsOf255CharactersAreAccepted() throws Exception {
        when(profileService.createProfile(any())).thenReturn(profileResponse());
        Map<String, Object> body = profileBody();
        body.put("name", "n".repeat(255));
        body.put("phone", "9".repeat(255));
        body.put("email", emailOfLength(255));

        postJson("/profiles", KEY, body).andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"name", "phone", "email"})
    void createProfileTextFieldsOf256CharactersReturn400(String field) throws Exception {
        Map<String, Object> body = profileBody();
        body.put(field, "email".equals(field) ? emailOfLength(256) : "x".repeat(256));

        postJson("/profiles", KEY, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        verifyNoInteractions(profileService);
    }

    @Test
    void createProfileMalformedJsonReturns400() throws Exception {
        postJson("/profiles", KEY, "{not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Malformed request body"));
    }

    @Test
    void createProfileWithoutKeyReturns401() throws Exception {
        postJson("/profiles", null, profileBody())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Missing or invalid API key"));

        verifyNoInteractions(profileService);
    }

    @Test
    void createProfileWithInvalidKeyReturns401() throws Exception {
        postJson("/profiles", "bp_invalid", profileBody())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Missing or invalid API key"));

        verifyNoInteractions(profileService);
    }

    // ---- GET /profiles/{profileId} ----

    @Test
    void getProfileReturns200() throws Exception {
        when(profileService.getProfile(PROFILE_ID)).thenReturn(profileResponse());

        getJson("/profiles/" + PROFILE_ID, KEY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileId").value(PROFILE_ID.toString()))
                .andExpect(jsonPath("$.tier").value("STANDARD"))
                .andExpect(jsonPath("$.email").value("priya.sharma@example.com"));
    }

    @Test
    void getProfileUnknownIdReturns404() throws Exception {
        when(profileService.getProfile(PROFILE_ID)).thenThrow(new ProfileNotFoundException());

        getJson("/profiles/" + PROFILE_ID, KEY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Profile not found"));
    }

    @Test
    void getProfileNonUuidReturns400() throws Exception {
        getJson("/profiles/not-a-uuid", KEY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("profileId is invalid"));

        verifyNoInteractions(profileService);
    }

    @Test
    void getProfileWithoutOrWithInvalidKeyReturns401() throws Exception {
        getJson("/profiles/" + PROFILE_ID, null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        getJson("/profiles/" + PROFILE_ID, "bp_invalid")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Missing or invalid API key"));

        verifyNoInteractions(profileService);
    }

    // ---- POST /profiles/{profileId}/linked-products ----

    @Test
    void linkProductReturns201WithLinkedProduct() throws Exception {
        when(profileService.linkProduct(eq(PROFILE_ID), any())).thenReturn(linkResponse(LinkedProductType.LOAN, null));

        postJson(links(PROFILE_ID), KEY, linkBody())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.linkId").value(LINK_ID.toString()))
                .andExpect(jsonPath("$.profileId").value(PROFILE_ID.toString()))
                .andExpect(jsonPath("$.productType").value("LOAN"))
                .andExpect(jsonPath("$.productNumber").value("LN-2024-000456"))
                .andExpect(jsonPath("$.applicationId").value((Object) null))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.balance").value(0.0))
                .andExpect(jsonPath("$.currency").value("INR"));

        ArgumentCaptor<LinkProductRequest> captor = ArgumentCaptor.forClass(LinkProductRequest.class);
        verify(profileService).linkProduct(eq(PROFILE_ID), captor.capture());
        org.assertj.core.api.Assertions.assertThat(captor.getValue())
                .isEqualTo(new LinkProductRequest(LinkedProductType.LOAN, "LN-2024-000456"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"productType", "productNumber"})
    void linkProductMissingMandatoryFieldReturns400(String field) throws Exception {
        Map<String, Object> body = linkBody();
        body.remove(field);

        postJson(links(PROFILE_ID), KEY, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value(field + " is mandatory"));

        verifyNoInteractions(profileService);
    }

    @Test
    void linkProductInvalidProductTypeReturns400() throws Exception {
        Map<String, Object> body = linkBody();
        body.put("productType", "MORTGAGE");

        postJson(links(PROFILE_ID), KEY, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        verifyNoInteractions(profileService);
    }

    @Test
    void linkProductNumberBoundaryIs255Characters() throws Exception {
        when(profileService.linkProduct(eq(PROFILE_ID), any())).thenReturn(linkResponse(LinkedProductType.CARD, null));
        Map<String, Object> body = linkBody();
        body.put("productNumber", "x".repeat(255));
        postJson(links(PROFILE_ID), KEY, body).andExpect(status().isCreated());

        body.put("productNumber", "x".repeat(256));
        postJson(links(PROFILE_ID), KEY, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("productNumber must be at most 255 characters"));
    }

    @Test
    void linkProductMalformedJsonReturns400() throws Exception {
        postJson(links(PROFILE_ID), KEY, "[")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed request body"));
    }

    @Test
    void linkProductUnknownProfileReturns404() throws Exception {
        when(profileService.linkProduct(eq(PROFILE_ID), any())).thenThrow(new ProfileNotFoundException());

        postJson(links(PROFILE_ID), KEY, linkBody())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Profile not found"));
    }

    @Test
    void linkProductInvalidBodyAndUnknownProfileReturns400BecauseValidationRunsFirst() throws Exception {
        when(profileService.linkProduct(any(), any())).thenThrow(new ProfileNotFoundException());
        Map<String, Object> body = linkBody();
        body.remove("productNumber");

        postJson(links(UUID.randomUUID()), KEY, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        verify(profileService, never()).linkProduct(any(), any());
    }

    @Test
    void linkProductNonUuidProfileReturns400() throws Exception {
        postJson("/profiles/not-a-uuid/linked-products", KEY, linkBody())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void linkProductWithoutOrWithInvalidKeyReturns401() throws Exception {
        postJson(links(PROFILE_ID), null, linkBody())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        postJson(links(PROFILE_ID), "bp_invalid", linkBody())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Missing or invalid API key"));

        verifyNoInteractions(profileService);
    }

    // ---- GET /profiles/{profileId}/linked-products ----

    @Test
    void listLinkedProductsReturnsArrayWithoutFilter() throws Exception {
        when(profileService.listLinkedProducts(PROFILE_ID, null)).thenReturn(List.of(
                linkResponse(LinkedProductType.LOAN, APPLICATION_ID), linkResponse(LinkedProductType.ACCOUNT, null)));

        getJson(links(PROFILE_ID), KEY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].productType").value("LOAN"))
                .andExpect(jsonPath("$[0].applicationId").value(APPLICATION_ID.toString()))
                .andExpect(jsonPath("$[1].productType").value("ACCOUNT"))
                .andExpect(jsonPath("$[1].applicationId").value((Object) null));
    }

    @Test
    void listLinkedProductsReturnsEmptyArrayWhenNone() throws Exception {
        when(profileService.listLinkedProducts(PROFILE_ID, null)).thenReturn(List.of());

        getJson(links(PROFILE_ID), KEY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void listLinkedProductsPassesProductTypeFilterToService() throws Exception {
        when(profileService.listLinkedProducts(PROFILE_ID, LinkedProductType.LOAN))
                .thenReturn(List.of(linkResponse(LinkedProductType.LOAN, APPLICATION_ID)));

        mockMvc.perform(get(links(PROFILE_ID)).param("productType", "LOAN").header("x-api-key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].productType").value("LOAN"));

        verify(profileService).listLinkedProducts(PROFILE_ID, LinkedProductType.LOAN);
    }

    @Test
    void listLinkedProductsInvalidProductTypeReturns400() throws Exception {
        mockMvc.perform(get(links(PROFILE_ID)).param("productType", "FOO").header("x-api-key", KEY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("productType is invalid"));

        verifyNoInteractions(profileService);
    }

    @Test
    void listLinkedProductsUnknownProfileReturns404() throws Exception {
        when(profileService.listLinkedProducts(PROFILE_ID, null)).thenThrow(new ProfileNotFoundException());

        getJson(links(PROFILE_ID), KEY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Profile not found"));
    }

    @Test
    void listLinkedProductsNonUuidProfileReturns400() throws Exception {
        getJson("/profiles/not-a-uuid/linked-products", KEY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void listLinkedProductsWithoutOrWithInvalidKeyReturns401() throws Exception {
        getJson(links(PROFILE_ID), null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        getJson(links(PROFILE_ID), "bp_invalid")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Missing or invalid API key"));

        verifyNoInteractions(profileService);
    }
}

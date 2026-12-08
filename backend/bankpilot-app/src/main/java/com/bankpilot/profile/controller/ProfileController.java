package com.bankpilot.profile.controller;

import com.bankpilot.config.OpenApiConfig;
import com.bankpilot.exception.ApiError;
import com.bankpilot.profile.dto.CreateProfileRequest;
import com.bankpilot.profile.dto.LinkProductRequest;
import com.bankpilot.profile.dto.LinkedProductResponse;
import com.bankpilot.profile.dto.ProfileResponse;
import com.bankpilot.profile.entity.LinkedProductType;
import com.bankpilot.profile.service.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/profiles")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Tag(name = "Profiles")
    @Operation(operationId = "createProfile", summary = "Create a customer profile",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME))
    @ApiResponse(responseCode = "201", description = "Profile created",
            content = @Content(schema = @Schema(implementation = ProfileResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ProfileResponse createProfile(@Valid @RequestBody CreateProfileRequest request) {
        return profileService.createProfile(request);
    }

    @GetMapping("/{profileId}")
    @Tag(name = "Profiles")
    @Operation(operationId = "getProfile", summary = "Get a customer profile",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME))
    @ApiResponse(responseCode = "200", description = "Profile details",
            content = @Content(schema = @Schema(implementation = ProfileResponse.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Resource not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ProfileResponse getProfile(@PathVariable UUID profileId) {
        return profileService.getProfile(profileId);
    }

    @GetMapping("/{profileId}/linked-products")
    @Tag(name = "Linked Products")
    @Operation(operationId = "listLinkedProducts", summary = "List accounts and loans linked to a profile",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME),
            description = "Returns products manually linked via POST, plus loans created automatically when a loan "
                    + "application (see Loan Application API) is DISBURSED. For those loans, productType is LOAN "
                    + "and applicationId is set.")
    @ApiResponse(responseCode = "200", description = "Linked accounts and loans",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = LinkedProductResponse.class))))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Resource not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public List<LinkedProductResponse> listLinkedProducts(@PathVariable UUID profileId,
            @RequestParam(required = false) LinkedProductType productType) {
        return profileService.listLinkedProducts(profileId, productType);
    }

    @PostMapping("/{profileId}/linked-products")
    @ResponseStatus(HttpStatus.CREATED)
    @Tag(name = "Linked Products")
    @Operation(operationId = "linkProduct", summary = "Link an existing account or loan to a profile",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME),
            description = "For products that already exist in the bank's systems. Loans from BankPilot "
                    + "applications are linked automatically on disbursal.")
    @ApiResponse(responseCode = "201", description = "Product linked",
            content = @Content(schema = @Schema(implementation = LinkedProductResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Resource not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public LinkedProductResponse linkProduct(@PathVariable UUID profileId,
            @Valid @RequestBody LinkProductRequest request) {
        return profileService.linkProduct(profileId, request);
    }
}

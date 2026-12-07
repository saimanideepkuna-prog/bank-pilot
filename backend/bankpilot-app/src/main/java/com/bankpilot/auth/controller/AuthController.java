package com.bankpilot.auth.controller;

import com.bankpilot.auth.dto.AuthResponse;
import com.bankpilot.auth.dto.LoginRequest;
import com.bankpilot.auth.dto.SignUpRequest;
import com.bankpilot.auth.dto.UserResponse;
import com.bankpilot.auth.security.ApiKeyAuthFilter;
import com.bankpilot.auth.service.AuthService;
import com.bankpilot.config.OpenApiConfig;
import com.bankpilot.exception.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@Tag(name = "Auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirements
    @Operation(operationId = "signUp", summary = "Sign up and get an API key",
            description = "Registers a CUSTOMER or BANK_EMPLOYEE and returns an API key. "
                    + "For CUSTOMER, a customer profile is created automatically and its profileId is returned.")
    @ApiResponse(responseCode = "201", description = "User registered and API key issued",
            content = @Content(schema = @Schema(implementation = AuthResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Username already taken",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AuthResponse signUp(@Valid @RequestBody SignUpRequest request) {
        return authService.signUp(request);
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(operationId = "logIn", summary = "Log in and get an API key",
            description = "Generates a new API key for the user. Any previously issued key for that user stops working.")
    @ApiResponse(responseCode = "200", description = "API key issued",
            content = @Content(schema = @Schema(implementation = AuthResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Invalid username or password",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AuthResponse logIn(@Valid @RequestBody LoginRequest request) {
        return authService.logIn(request);
    }

    @GetMapping("/me")
    @Operation(operationId = "getCurrentUser", summary = "Get the user that owns the current API key",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME),
            description = "Lets the UI check that a stored key is still valid and find out the user type.")
    @ApiResponse(responseCode = "200", description = "Current user",
            content = @Content(schema = @Schema(implementation = UserResponse.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public UserResponse getCurrentUser(
            @RequestAttribute(ApiKeyAuthFilter.AUTHENTICATED_USER) UserResponse authenticatedUser) {
        return authenticatedUser;
    }
}

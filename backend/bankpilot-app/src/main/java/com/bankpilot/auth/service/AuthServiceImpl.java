package com.bankpilot.auth.service;

import com.bankpilot.auth.dto.AuthResponse;
import com.bankpilot.auth.dto.LoginRequest;
import com.bankpilot.auth.dto.SignUpRequest;
import com.bankpilot.auth.dto.UserResponse;
import com.bankpilot.auth.entity.User;
import com.bankpilot.auth.entity.UserType;
import com.bankpilot.auth.exception.InvalidCredentialsException;
import com.bankpilot.auth.exception.UnauthorizedException;
import com.bankpilot.auth.exception.UsernameTakenException;
import com.bankpilot.auth.repository.UserRepository;
import com.bankpilot.auth.security.ApiKeyGenerator;
import com.bankpilot.auth.security.ApiKeyHasher;
import com.bankpilot.profile.service.ProfileService;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final ProfileService profileService;
    private final PasswordEncoder passwordEncoder;
    private final ApiKeyGenerator apiKeyGenerator;
    private final ApiKeyHasher apiKeyHasher;
    // Checked for unknown usernames so login timing does not reveal whether a user exists.
    private final String dummyPasswordHash;

    public AuthServiceImpl(UserRepository userRepository, ProfileService profileService,
            PasswordEncoder passwordEncoder, ApiKeyGenerator apiKeyGenerator, ApiKeyHasher apiKeyHasher) {
        this.userRepository = userRepository;
        this.profileService = profileService;
        this.passwordEncoder = passwordEncoder;
        this.apiKeyGenerator = apiKeyGenerator;
        this.apiKeyHasher = apiKeyHasher;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Override
    public AuthResponse signUp(SignUpRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new UsernameTakenException();
        }
        boolean customer = request.userType() == UserType.CUSTOMER;

        User user = new User();
        user.setUserType(request.userType());
        user.setName(request.name());
        user.setEmail(request.email());
        user.setPhone(request.phone());
        user.setUsername(request.username());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setEmployeeId(customer ? null : request.employeeId());
        user.setProfileId(customer
                ? profileService.createCustomerProfile(request.name(), request.email(), request.phone())
                : null);
        String apiKey = issueApiKey(user);

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            if (violatesUsernameConstraint(ex)) {
                throw new UsernameTakenException();
            }
            throw ex;
        }
        return toAuthResponse(user, apiKey);
    }

    private static boolean violatesUsernameConstraint(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            String message = cause.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains(User.USERNAME_UNIQUE_CONSTRAINT)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public AuthResponse logIn(LoginRequest request) {
        Optional<User> found = userRepository.findByUsername(request.username());
        boolean passwordMatches = passwordEncoder.matches(request.password(),
                found.map(User::getPasswordHash).orElse(dummyPasswordHash));
        if (found.isEmpty() || !passwordMatches) {
            throw new InvalidCredentialsException();
        }
        User user = found.get();
        String apiKey = issueApiKey(user);
        userRepository.save(user);
        return toAuthResponse(user, apiKey);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse resolveApiKey(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new UnauthorizedException();
        }
        return userRepository.findByApiKeyHash(apiKeyHasher.hash(apiKey))
                .map(this::toUserResponse)
                .orElseThrow(UnauthorizedException::new);
    }

    private String issueApiKey(User user) {
        String apiKey = apiKeyGenerator.generate();
        user.setApiKeyHash(apiKeyHasher.hash(apiKey));
        return apiKey;
    }

    private AuthResponse toAuthResponse(User user, String apiKey) {
        return new AuthResponse(user.getId(), user.getUserType(), user.getUsername(), apiKey, user.getProfileId());
    }

    private UserResponse toUserResponse(User user) {
        return new UserResponse(user.getId(), user.getUserType(), user.getUsername(), user.getName(),
                user.getEmail(), user.getPhone(), user.getEmployeeId(), user.getProfileId());
    }
}

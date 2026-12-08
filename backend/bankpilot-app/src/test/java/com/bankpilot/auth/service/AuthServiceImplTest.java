package com.bankpilot.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID PROFILE_ID = UUID.randomUUID();

    @Mock
    private UserRepository userRepository;
    @Mock
    private ProfileService profileService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private ApiKeyGenerator apiKeyGenerator;
    @Mock
    private ApiKeyHasher apiKeyHasher;

    private AuthServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AuthServiceImpl(userRepository, profileService, passwordEncoder, apiKeyGenerator,
                apiKeyHasher);
    }

    private static SignUpRequest request(UserType type, String employeeId) {
        return new SignUpRequest(type, "Priya Sharma", "priya@example.com", "+91", "priya.sharma",
                "Pass@1234", employeeId);
    }

    private void stubCommonSignUp() {
        when(userRepository.existsByUsername("priya.sharma")).thenReturn(false);
        when(passwordEncoder.encode("Pass@1234")).thenReturn("bcrypt-hash");
        when(apiKeyGenerator.generate()).thenReturn("bp_plainkey");
        when(apiKeyHasher.hash("bp_plainkey")).thenReturn("sha-hash");
    }

    private void stubSave() {
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(USER_ID);
            return user;
        });
    }

    private static User existingUser() {
        User user = new User();
        user.setId(USER_ID);
        user.setUserType(UserType.CUSTOMER);
        user.setUsername("priya.sharma");
        user.setPasswordHash("bcrypt-hash");
        user.setApiKeyHash("old-hash");
        user.setProfileId(PROFILE_ID);
        return user;
    }

    @Test
    void customerSignUpCreatesProfileAndStoresOnlyHashes() {
        stubCommonSignUp();
        stubSave();
        when(profileService.createCustomerProfile("Priya Sharma", "priya@example.com", "+91"))
                .thenReturn(PROFILE_ID);

        AuthResponse response = service.signUp(request(UserType.CUSTOMER, "IGNORED-EMP"));

        assertThat(response.userId()).isEqualTo(USER_ID);
        assertThat(response.userType()).isEqualTo(UserType.CUSTOMER);
        assertThat(response.username()).isEqualTo("priya.sharma");
        assertThat(response.apiKey()).isEqualTo("bp_plainkey");
        assertThat(response.profileId()).isEqualTo(PROFILE_ID);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        User stored = captor.getValue();
        assertThat(stored.getPasswordHash()).isEqualTo("bcrypt-hash").isNotEqualTo("Pass@1234");
        assertThat(stored.getApiKeyHash()).isEqualTo("sha-hash").isNotEqualTo("bp_plainkey");
        assertThat(stored.getEmployeeId()).isNull();
        assertThat(stored.getProfileId()).isEqualTo(PROFILE_ID);
    }

    @Test
    void employeeSignUpSkipsProfileAndKeepsEmployeeId() {
        stubCommonSignUp();
        stubSave();

        AuthResponse response = service.signUp(request(UserType.BANK_EMPLOYEE, "EMP-1001"));

        assertThat(response.profileId()).isNull();
        assertThat(response.userType()).isEqualTo(UserType.BANK_EMPLOYEE);
        verifyNoInteractions(profileService);
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getEmployeeId()).isEqualTo("EMP-1001");
    }

    @Test
    void signUpWithExistingUsernameIsRejectedBeforeAnySideEffect() {
        when(userRepository.existsByUsername("priya.sharma")).thenReturn(true);

        assertThatThrownBy(() -> service.signUp(request(UserType.CUSTOMER, null)))
                .isInstanceOf(UsernameTakenException.class)
                .hasMessage("Username already exists");

        verifyNoInteractions(profileService);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void uniqueConstraintRaceIsReportedAsUsernameTaken() {
        stubCommonSignUp();
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("dup",
                new IllegalStateException("Unique index violation: UK_USERS_USERNAME_INDEX_4 ON USERS(USERNAME)")));

        assertThatThrownBy(() -> service.signUp(request(UserType.BANK_EMPLOYEE, "EMP-1")))
                .isInstanceOf(UsernameTakenException.class);
    }

    @Test
    void otherIntegrityViolationsAreNotReportedAsUsernameTaken() {
        stubCommonSignUp();
        DataIntegrityViolationException other = new DataIntegrityViolationException("dup",
                new IllegalStateException("Unique index violation: UK_USERS_API_KEY_HASH ON USERS(API_KEY_HASH)"));
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(other);

        assertThatThrownBy(() -> service.signUp(request(UserType.BANK_EMPLOYEE, "EMP-1")))
                .isSameAs(other);
    }

    @Test
    void integrityViolationWithoutAnyMessageIsRethrown() {
        stubCommonSignUp();
        DataIntegrityViolationException bare = new DataIntegrityViolationException(null);
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(bare);

        assertThatThrownBy(() -> service.signUp(request(UserType.BANK_EMPLOYEE, "EMP-1")))
                .isSameAs(bare);
    }

    @Test
    void profileCreationFailureAbortsSignUpWithoutSavingUser() {
        when(userRepository.existsByUsername("priya.sharma")).thenReturn(false);
        when(passwordEncoder.encode("Pass@1234")).thenReturn("bcrypt-hash");
        when(profileService.createCustomerProfile(any(), any(), any())).thenThrow(new IllegalStateException("db"));

        assertThatThrownBy(() -> service.signUp(request(UserType.CUSTOMER, null)))
                .isInstanceOf(IllegalStateException.class);

        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void loginReplacesApiKeyAndReturnsNewOne() {
        User user = existingUser();
        when(userRepository.findByUsername("priya.sharma")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Pass@1234", "bcrypt-hash")).thenReturn(true);
        when(apiKeyGenerator.generate()).thenReturn("bp_newkey");
        when(apiKeyHasher.hash("bp_newkey")).thenReturn("new-hash");

        AuthResponse response = service.logIn(new LoginRequest("priya.sharma", "Pass@1234"));

        assertThat(response.apiKey()).isEqualTo("bp_newkey");
        assertThat(response.userId()).isEqualTo(USER_ID);
        assertThat(response.profileId()).isEqualTo(PROFILE_ID);
        assertThat(user.getApiKeyHash()).isEqualTo("new-hash");
        verify(userRepository).save(user);
    }

    @Test
    void loginWithWrongPasswordIsRejectedAndKeyUntouched() {
        User user = existingUser();
        when(userRepository.findByUsername("priya.sharma")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-pass", "bcrypt-hash")).thenReturn(false);

        assertThatThrownBy(() -> service.logIn(new LoginRequest("priya.sharma", "wrong-pass")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid username or password");

        assertThat(user.getApiKeyHash()).isEqualTo("old-hash");
        verify(userRepository, never()).save(any());
        verifyNoInteractions(apiKeyGenerator);
    }

    @Test
    void loginWithUnknownUserFailsIdenticallyAndStillChecksPassword() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.logIn(new LoginRequest("ghost", "Pass@1234")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid username or password");

        verify(passwordEncoder).matches(eq("Pass@1234"), any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void resolvesUserForValidKeyWithoutExposingSecrets() {
        User user = existingUser();
        user.setName("Priya Sharma");
        user.setEmail("priya@example.com");
        user.setPhone("+91");
        when(apiKeyHasher.hash("bp_valid")).thenReturn("old-hash");
        when(userRepository.findByApiKeyHash("old-hash")).thenReturn(Optional.of(user));

        UserResponse response = service.resolveApiKey("bp_valid");

        assertThat(response.userId()).isEqualTo(USER_ID);
        assertThat(response.userType()).isEqualTo(UserType.CUSTOMER);
        assertThat(response.username()).isEqualTo("priya.sharma");
        assertThat(response.name()).isEqualTo("Priya Sharma");
        assertThat(response.email()).isEqualTo("priya@example.com");
        assertThat(response.phone()).isEqualTo("+91");
        assertThat(response.profileId()).isEqualTo(PROFILE_ID);
        assertThat(response.employeeId()).isNull();
        assertThat(response.toString()).doesNotContain("bcrypt-hash", "old-hash");
    }

    @Test
    void resolveRejectsUnknownKey() {
        when(apiKeyHasher.hash("bp_unknown")).thenReturn("h");
        when(userRepository.findByApiKeyHash("h")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.resolveApiKey("bp_unknown")).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void resolveRejectsNullAndBlankKeysWithoutLookup() {
        assertThatThrownBy(() -> service.resolveApiKey(null)).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.resolveApiKey("   ")).isInstanceOf(UnauthorizedException.class);

        verifyNoInteractions(userRepository, apiKeyHasher);
    }
}

package com.bankpilot.auth.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.bankpilot.auth.entity.UserType;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class AuthDtoTest {

    @Test
    void toStringNeverContainsPasswordOrApiKey() {
        SignUpRequest signUp = new SignUpRequest(UserType.CUSTOMER, "Priya", "p@example.com", "+91",
                "priya.sharma", "SuperSecret1", null);
        LoginRequest login = new LoginRequest("priya.sharma", "SuperSecret1");
        AuthResponse auth = new AuthResponse(UUID.randomUUID(), UserType.CUSTOMER, "priya.sharma",
                "bp_topsecretkey", null);

        assertThat(signUp.toString()).contains("priya.sharma").doesNotContain("SuperSecret1");
        assertThat(login.toString()).contains("priya.sharma").doesNotContain("SuperSecret1");
        assertThat(auth.toString()).contains("priya.sharma").doesNotContain("bp_topsecretkey");
    }

    @Test
    void employeeIdRuleOnlyAppliesToBankEmployees() {
        assertThat(request(UserType.CUSTOMER, null).isEmployeeIdProvidedForEmployee()).isTrue();
        assertThat(request(UserType.BANK_EMPLOYEE, "EMP-1").isEmployeeIdProvidedForEmployee()).isTrue();
        assertThat(request(UserType.BANK_EMPLOYEE, null).isEmployeeIdProvidedForEmployee()).isFalse();
        assertThat(request(UserType.BANK_EMPLOYEE, "  ").isEmployeeIdProvidedForEmployee()).isFalse();
    }

    private static SignUpRequest request(UserType type, String employeeId) {
        return new SignUpRequest(type, "Name", "n@example.com", "+91", "username", "password1", employeeId);
    }

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static Set<String> violations(Object dto) {
        return VALIDATOR.validate(dto).stream().map(ConstraintViolation::getMessage).collect(Collectors.toSet());
    }

    private static String repeat(String unit, int length) {
        return unit.repeat(length);
    }

    // 64-char local part plus dotted labels of at most 63 chars so only the total length varies.
    private static String emailOfLength(int total) {
        String domain = repeat("b", 63) + "." + repeat("b", 63) + "." + repeat("b", total - 64 - 1 - 63 - 1 - 63 - 1 - 4)
                + ".com";
        return repeat("a", 64) + "@" + domain;
    }

    private static SignUpRequest signUp(String name, String email, String phone, String username, String password,
            String employeeId) {
        return new SignUpRequest(UserType.BANK_EMPLOYEE, name, email, phone, username, password, employeeId);
    }

    private static SignUpRequest valid() {
        return signUp("Name", "n@example.com", "+91", "username", "password1", "EMP-1");
    }

    @Test
    void fieldsAtExactly255CharactersAreAccepted() {
        String max = repeat("x", 255);

        assertThat(emailOfLength(255)).hasSize(255);
        assertThat(violations(signUp(max, emailOfLength(255), max, max, "password1", max))).isEmpty();
    }

    @Test
    void fieldsAt256CharactersAreRejected() {
        String over = repeat("x", 256);

        assertThat(violations(signUp(over, "n@example.com", "+91", "username", "password1", "E")))
                .containsExactly("name must be at most 255 characters");
        assertThat(violations(signUp("Name", emailOfLength(256), "+91", "username", "password1", "E")))
                .containsExactly("email must be at most 255 characters");
        assertThat(violations(signUp("Name", "n@example.com", over, "username", "password1", "E")))
                .containsExactly("phone must be at most 255 characters");
        assertThat(violations(signUp("Name", "n@example.com", "+91", over, "password1", "E")))
                .containsExactly("username must be between 4 and 255 characters");
        assertThat(violations(signUp("Name", "n@example.com", "+91", "username", "password1", over)))
                .containsExactly("employeeId must be at most 255 characters");
    }

    @Test
    void passwordAcceptsUpTo72BytesAndRejectsMore() {
        assertThat(violations(withPassword(repeat("a", 72)))).isEmpty();
        assertThat(violations(withPassword(repeat("a", 73)))).containsExactly("password must be at most 72 bytes");
        assertThat(violations(new LoginRequest("user", repeat("a", 72)))).isEmpty();
        assertThat(violations(new LoginRequest("user", repeat("a", 73))))
                .containsExactly("password must be at most 72 bytes");
    }

    @Test
    void passwordLimitCountsBytesNotCharacters() {
        // 36 two-byte characters is exactly 72 bytes; one more character pushes it to 74.
        assertThat(violations(withPassword(repeat("\u00e9", 36)))).isEmpty();
        assertThat(violations(withPassword(repeat("\u00e9", 37)))).containsExactly("password must be at most 72 bytes");
        assertThat(violations(new LoginRequest("user", repeat("\u00e9", 37))))
                .containsExactly("password must be at most 72 bytes");
    }

    @Test
    void passwordMinimumIsEightCharacters() {
        assertThat(violations(withPassword("1234567"))).containsExactly("password must be at least 8 characters");
        assertThat(violations(withPassword("12345678"))).isEmpty();
    }

    @Test
    void validRequestHasNoViolationsAndNullPasswordIsLeftToNotBlank() {
        assertThat(violations(valid())).isEmpty();
        assertThat(violations(withPassword(null))).containsExactly("password is mandatory");
        assertThat(violations(new LoginRequest("user", null))).containsExactly("password is mandatory");
    }

    private static SignUpRequest withPassword(String password) {
        return signUp("Name", "n@example.com", "+91", "username", password, "EMP-1");
    }
}

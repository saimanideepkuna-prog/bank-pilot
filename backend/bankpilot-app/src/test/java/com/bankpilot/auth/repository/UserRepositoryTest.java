package com.bankpilot.auth.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bankpilot.auth.entity.User;
import com.bankpilot.auth.entity.UserType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    private static User newUser(String username, String apiKeyHash) {
        User user = new User();
        user.setUserType(UserType.CUSTOMER);
        user.setName("Priya Sharma");
        user.setEmail("priya@example.com");
        user.setPhone("+919876543210");
        user.setUsername(username);
        user.setPasswordHash("bcrypt-hash");
        user.setApiKeyHash(apiKeyHash);
        return user;
    }

    @Test
    void savesAndFindsByUsernameAndKeyHash() {
        User saved = userRepository.saveAndFlush(newUser("alice", "hash-1"));

        assertThat(saved.getId()).isNotNull();
        assertThat(userRepository.findByUsername("alice")).get().extracting(User::getId).isEqualTo(saved.getId());
        assertThat(userRepository.findByApiKeyHash("hash-1")).isPresent();
        assertThat(userRepository.existsByUsername("alice")).isTrue();
    }

    @Test
    void unknownUsernameAndKeyHashAreNotFound() {
        assertThat(userRepository.findByUsername("nobody")).isEmpty();
        assertThat(userRepository.findByApiKeyHash("missing")).isEmpty();
        assertThat(userRepository.existsByUsername("nobody")).isFalse();
    }

    @Test
    void duplicateUsernameIsRejected() {
        userRepository.saveAndFlush(newUser("alice", "hash-1"));

        assertThatThrownBy(() -> userRepository.saveAndFlush(newUser("alice", "hash-2")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void usernameIsCaseSensitive() {
        userRepository.saveAndFlush(newUser("alice", "hash-1"));
        userRepository.saveAndFlush(newUser("Alice", "hash-2"));

        assertThat(userRepository.findByUsername("alice")).isPresent();
        assertThat(userRepository.findByUsername("Alice")).isPresent();
        assertThat(userRepository.findByUsername("ALICE")).isEmpty();
    }

    @Test
    void replacedKeyHashNoLongerResolves() {
        User user = userRepository.saveAndFlush(newUser("alice", "old-hash"));
        user.setApiKeyHash("new-hash");
        userRepository.saveAndFlush(user);

        assertThat(userRepository.findByApiKeyHash("old-hash")).isEmpty();
        assertThat(userRepository.findByApiKeyHash("new-hash")).isPresent();
    }

    @Test
    void entityExposesAllStoredFields() {
        User user = newUser("emp", "hash");
        user.setUserType(UserType.BANK_EMPLOYEE);
        user.setEmployeeId("EMP-1");
        User saved = userRepository.saveAndFlush(user);

        assertThat(saved.getUserType()).isEqualTo(UserType.BANK_EMPLOYEE);
        assertThat(saved.getEmployeeId()).isEqualTo("EMP-1");
        assertThat(saved.getProfileId()).isNull();
        assertThat(saved.getName()).isEqualTo("Priya Sharma");
        assertThat(saved.getEmail()).isEqualTo("priya@example.com");
        assertThat(saved.getPhone()).isEqualTo("+919876543210");
        assertThat(saved.getPasswordHash()).isEqualTo("bcrypt-hash");
    }
}

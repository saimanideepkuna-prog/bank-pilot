package com.bankpilot.auth.repository;

import com.bankpilot.auth.entity.User;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByUsername(String username);

    Optional<User> findByApiKeyHash(String apiKeyHash);

    boolean existsByUsername(String username);
}

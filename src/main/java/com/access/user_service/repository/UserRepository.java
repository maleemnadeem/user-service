package com.access.user_service.repository;

import com.access.user_service.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmailOrMobileNumber(String email, String mobile);

    Optional<User> findByEmail(String email);

    Optional<User> findByMobileNumber(String mobile);

    // Used for signin (email OR mobile) with status
    default Optional<User> findByIdentifier(String identifier) {
        return identifier.contains("@")
                ? findByEmail(identifier)
                : findByMobileNumber(identifier);
    }
}

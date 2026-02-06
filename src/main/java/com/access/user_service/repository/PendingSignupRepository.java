package com.access.user_service.repository;

import com.access.user_service.domain.PendingSignup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PendingSignupRepository extends JpaRepository<PendingSignup, String> {

    Optional<PendingSignup> findByEmailOrMobileNumber(String email, String mobile);

}

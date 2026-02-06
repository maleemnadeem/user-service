package com.access.user_service.repository;

import com.access.user_service.domain.OneTimePassword;
import com.access.user_service.domain.OneTimePasswordType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OneTimePasswordRepository extends JpaRepository<OneTimePassword, Long> {

    Optional<OneTimePassword> findTopByIdentifierAndTypeOrderByExpiresAtDesc(
            String identifier,
            OneTimePasswordType type
    );

    void deleteByIdentifierAndType(String identifier, OneTimePasswordType type);
}

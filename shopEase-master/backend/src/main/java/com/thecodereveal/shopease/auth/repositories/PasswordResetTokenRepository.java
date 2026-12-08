package com.thecodereveal.shopease.auth.repositories;

import com.thecodereveal.shopease.auth.entities.PasswordResetToken;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PasswordResetTokenRepository
        extends JpaRepository<PasswordResetToken, UUID> {

    Optional<PasswordResetToken> findByTokenHash(
            String tokenHash
    );

    Optional<PasswordResetToken> findByUserId(
            UUID userId
    );

    void deleteByUserId(UUID userId);

    @Query("""
            SELECT COUNT(t)
            FROM PasswordResetToken t
            WHERE t.user.id = :userId
            AND t.tokenHash = :tokenHash
            AND t.expiresAt > :now
            """)
    long countValidToken(
            @Param("userId") UUID userId,
            @Param("tokenHash") String tokenHash,
            @Param("now") Instant now
    );
}
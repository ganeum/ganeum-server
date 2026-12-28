package com.ganeum.account.repository.command;

import com.ganeum.account.entity.RefreshToken;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(byte[] tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT refreshToken FROM RefreshToken refreshToken WHERE refreshToken.tokenHash = :tokenHash")
    Optional<RefreshToken> findByTokenHashForUpdate(byte[] tokenHash);

    @Modifying
    @Query("UPDATE RefreshToken refreshToken SET refreshToken.revokedAt = :revokedAt"
            + " WHERE refreshToken.familyId = :familyId AND refreshToken.revokedAt IS NULL")
    void revokeFamily(UUID familyId, Instant revokedAt);
}

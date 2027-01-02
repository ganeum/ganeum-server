package com.ganeum.pricecheck.repository.command;

import com.ganeum.pricecheck.entity.ChoiceToken;
import com.ganeum.pricecheck.entity.ChoiceTokenKind;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ChoiceTokenRepository extends JpaRepository<ChoiceToken, byte[]> {

    @Modifying
    @Query("UPDATE ChoiceToken token SET token.usedAt = :now"
            + " WHERE token.tokenHash = :tokenHash AND token.kind = :kind AND token.accountId = :accountId"
            + " AND token.usedAt IS NULL AND token.expiresAt > :now")
    int markUsed(byte[] tokenHash, ChoiceTokenKind kind, long accountId, Instant now);

    @Query("SELECT token.state FROM ChoiceToken token WHERE token.tokenHash = :tokenHash")
    String findState(byte[] tokenHash);
}

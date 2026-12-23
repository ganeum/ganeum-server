package com.ganeum.account.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "refresh_token")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long accountId;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(length = 32)
    private byte[] tokenHash;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(length = 16)
    private UUID familyId;

    private Instant expiresAt;

    private Instant createdAt;

    public static RefreshToken create(Long accountId, byte[] tokenHash, UUID familyId, Instant expiresAt) {
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.accountId = accountId;
        refreshToken.tokenHash = tokenHash;
        refreshToken.familyId = familyId;
        refreshToken.expiresAt = expiresAt;
        return refreshToken;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }
}

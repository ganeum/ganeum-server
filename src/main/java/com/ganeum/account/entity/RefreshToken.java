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

    // 한 번 로그인한 뒤 이어서 발급되는 refresh 토큰들이 함께 쓰는 번호다. 토큰을 새로 바꿔 줄 때도 이 값을 물려준다.
    // 이미 쓴 토큰이 다시 들어오면 유출로 보고, 이 번호가 같은 토큰을 한꺼번에 폐기하려고 둔다.
    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(length = 16)
    private UUID familyId;

    private Instant expiresAt;

    private Instant usedAt;

    private Instant revokedAt;

    private Instant createdAt;

    public static RefreshToken create(Long accountId, byte[] tokenHash, UUID familyId, Instant expiresAt) {
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.accountId = accountId;
        refreshToken.tokenHash = tokenHash;
        refreshToken.familyId = familyId;
        refreshToken.expiresAt = expiresAt;
        return refreshToken;
    }

    public boolean isUsed() {
        return usedAt != null;
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isExpiredAt(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public void markUsed(Instant usedAt) {
        this.usedAt = usedAt;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }
}

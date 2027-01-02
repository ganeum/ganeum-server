package com.ganeum.pricecheck.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "choice_token")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChoiceToken implements Persistable<byte[]> {

    @Id
    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(length = 32)
    private byte[] tokenHash;

    @Enumerated(EnumType.STRING)
    private ChoiceTokenKind kind;

    private long accountId;

    @JdbcTypeCode(SqlTypes.JSON)
    private String state;

    private Instant expiresAt;

    private Instant usedAt;

    private Instant createdAt;

    public static ChoiceToken create(
            ChoiceTokenKind kind,
            byte[] tokenHash,
            long accountId,
            String state,
            Instant createdAt,
            Instant expiresAt) {
        ChoiceToken choiceToken = new ChoiceToken();
        choiceToken.kind = kind;
        choiceToken.tokenHash = tokenHash;
        choiceToken.accountId = accountId;
        choiceToken.state = state;
        choiceToken.createdAt = createdAt;
        choiceToken.expiresAt = expiresAt;
        return choiceToken;
    }

    @Override
    public byte[] getId() {
        return tokenHash;
    }

    // id를 직접 넣어서, 없으면 save가 먼저 조회한다.
    @Override
    public boolean isNew() {
        return true;
    }
}

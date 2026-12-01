package com.ganeum.account.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 회원과 비회원을 한 테이블에 둔다. 가입하면 같은 행이 GUEST에서 MEMBER로 바뀐다. */
@Entity
@Table(name = "account")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private AccountKind kind;

    @Enumerated(EnumType.STRING)
    private Plan plan = Plan.FREE;

    private String nickname;

    @Enumerated(EnumType.STRING)
    private SocialProvider provider;

    private String providerSubject;

    private String email;

    private String defaultRegion = "NATIONAL";

    private String defaultChannel = "OFFLINE";

    private String defaultPeriod = "3M";

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(length = 32)
    private byte[] guestTokenHash;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID deviceUuid;

    private Instant guestExpiresAt;

    @JdbcTypeCode(SqlTypes.TINYINT)
    private short guestTurnsUsed;

    private Instant termsAgreedAt;

    private Instant privacyAgreedAt;

    private Instant createdAt;

    private Instant joinedAt;

    private Instant updatedAt;

    public static Account createGuest(byte[] guestTokenHash, UUID deviceUuid, Instant guestExpiresAt) {
        Account account = new Account();
        account.kind = AccountKind.GUEST;
        account.guestTokenHash = guestTokenHash;
        account.deviceUuid = deviceUuid;
        account.guestExpiresAt = guestExpiresAt;
        return account;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}

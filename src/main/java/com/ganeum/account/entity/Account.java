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
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 회원과 비회원을 한 테이블에 둔다. 가입하면 같은 행이 GUEST에서 MEMBER로 바뀐다. */
// 바뀐 칼럼만 UPDATE한다. 없애면 모든 칼럼을 다시 써서, 닉네임과 비교 기본값을 동시에 바꿀 때 하나가 되돌아간다.
@DynamicUpdate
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

    /** 비회원으로 쓰지 않고 바로 가입하는 사람의 계정. 저장하기 전에 {@link #joinAsMember}를 불러야 한다. */
    public static Account createEmpty() {
        return new Account();
    }

    public void joinAsMember(
            SocialProvider provider, String providerSubject, String email, String nickname, Instant joinedAt) {
        this.kind = AccountKind.MEMBER;
        this.provider = provider;
        this.providerSubject = providerSubject;
        this.email = email;
        this.nickname = nickname;
        this.termsAgreedAt = joinedAt;
        this.privacyAgreedAt = joinedAt;
        this.joinedAt = joinedAt;
        // 비회원 토큰을 남겨 두면 로그아웃한 뒤에도 그 토큰으로 이 회원 계정의 요청을 보낼 수 있다.
        this.guestTokenHash = null;
        this.guestExpiresAt = null;
        this.deviceUuid = null;
    }

    public void changeNickname(String nickname) {
        this.nickname = nickname;
    }

    public void changeDefaults(String region, String channel, String period) {
        if (region != null) {
            defaultRegion = region;
        }
        if (channel != null) {
            defaultChannel = channel;
        }
        if (period != null) {
            defaultPeriod = period;
        }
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

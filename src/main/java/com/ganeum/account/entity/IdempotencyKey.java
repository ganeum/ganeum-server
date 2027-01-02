package com.ganeum.account.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "idempotency_key")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IdempotencyKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private long accountId;

    private String idemKey;

    private String endpoint;

    private Instant createdAt;

    public static IdempotencyKey create(long accountId, String idemKey, String endpoint, Instant createdAt) {
        IdempotencyKey idempotencyKey = new IdempotencyKey();
        idempotencyKey.accountId = accountId;
        idempotencyKey.idemKey = idemKey;
        idempotencyKey.endpoint = endpoint;
        idempotencyKey.createdAt = createdAt;
        return idempotencyKey;
    }
}

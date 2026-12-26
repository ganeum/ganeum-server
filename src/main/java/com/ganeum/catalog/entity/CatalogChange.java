package com.ganeum.catalog.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "catalog_change")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CatalogChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long accountId;

    private String version;

    @Enumerated(EnumType.STRING)
    private CatalogTargetType targetType;

    private Long targetId;

    @Enumerated(EnumType.STRING)
    private CatalogChangeAction action;

    @JdbcTypeCode(SqlTypes.JSON)
    private String beforeValue;

    @JdbcTypeCode(SqlTypes.JSON)
    private String afterValue;

    private Instant createdAt;

    public static CatalogChange create(
            long accountId,
            String version,
            CatalogTargetType targetType,
            long targetId,
            CatalogChangeAction action,
            String beforeValue,
            String afterValue,
            Instant createdAt) {
        CatalogChange change = new CatalogChange();
        change.accountId = accountId;
        change.version = version;
        change.targetType = targetType;
        change.targetId = targetId;
        change.action = action;
        change.beforeValue = beforeValue;
        change.afterValue = afterValue;
        change.createdAt = createdAt;
        return change;
    }
}

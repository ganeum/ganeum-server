package com.ganeum.catalog.entity;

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
@Table(name = "catalog_version")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CatalogVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String version;

    private int itemCount;

    private int productCount;

    private Instant createdAt;

    public static CatalogVersion create(String version, int itemCount, int productCount, Instant createdAt) {
        CatalogVersion catalogVersion = new CatalogVersion();
        catalogVersion.version = version;
        catalogVersion.itemCount = itemCount;
        catalogVersion.productCount = productCount;
        catalogVersion.createdAt = createdAt;
        return catalogVersion;
    }
}

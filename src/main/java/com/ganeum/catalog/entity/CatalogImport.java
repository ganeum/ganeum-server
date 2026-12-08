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

/** 카탈로그를 넣거나 고칠 때마다 남는 기록. 가장 최근 version이 X-Catalog-Version이다. */
@Entity
@Table(name = "catalog_import")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CatalogImport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String version;

    private int itemCount;

    private int productCount;

    private Instant importedAt;
}

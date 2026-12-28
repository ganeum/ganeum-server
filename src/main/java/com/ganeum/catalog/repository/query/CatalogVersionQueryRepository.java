package com.ganeum.catalog.repository.query;

import static com.ganeum.global.jooq.Tables.CATALOG_VERSION;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CatalogVersionQueryRepository {

    private final DSLContext dslContext;

    public Optional<String> findLatestVersion() {
        return dslContext
                .select(CATALOG_VERSION.VERSION)
                .from(CATALOG_VERSION)
                .orderBy(CATALOG_VERSION.ID.desc())
                .limit(1)
                .fetchOptional(CATALOG_VERSION.VERSION);
    }

    public int countActiveItems() {
        return dslContext.fetchCount(ITEM, ITEM.RETIRED.isFalse());
    }

    public int countActiveProducts() {
        return dslContext.fetchCount(PRODUCT, PRODUCT.RETIRED.isFalse());
    }
}

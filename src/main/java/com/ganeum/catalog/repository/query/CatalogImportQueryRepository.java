package com.ganeum.catalog.repository.query;

import static com.ganeum.global.jooq.Tables.CATALOG_IMPORT;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CatalogImportQueryRepository {

    private final DSLContext dslContext;

    public Optional<String> findLatestVersion() {
        return dslContext
                .select(CATALOG_IMPORT.VERSION)
                .from(CATALOG_IMPORT)
                .orderBy(CATALOG_IMPORT.ID.desc())
                .limit(1)
                .fetchOptional(CATALOG_IMPORT.VERSION);
    }
}

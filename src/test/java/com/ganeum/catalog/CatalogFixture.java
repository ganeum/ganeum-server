package com.ganeum.catalog;

import static com.ganeum.global.jooq.Tables.CATEGORY;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.ITEM_ALIAS;
import static com.ganeum.global.jooq.Tables.PRODUCT;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.jooq.DSLContext;
import org.jooq.Loader;
import org.jooq.Table;

public final class CatalogFixture {

    private CatalogFixture() {}

    public static void load(DSLContext dslContext) {
        load(dslContext, CATEGORY);
        load(dslContext, ITEM);
        load(dslContext, ITEM_ALIAS);
        load(dslContext, PRODUCT);
    }

    private static void load(DSLContext dslContext, Table<?> table) {
        String path = "/catalog-8e47df3/" + table.getName() + ".tsv";
        try (InputStream rows = CatalogFixture.class.getResourceAsStream(path)) {
            Loader<?> loader = dslContext
                    .loadInto(table)
                    .bulkAll()
                    .loadCSV(rows, StandardCharsets.UTF_8)
                    .fieldsCorresponding()
                    .separator('\t')
                    .nullString("NULL")
                    .execute();
            if (!loader.errors().isEmpty()) {
                throw new IllegalStateException(
                        path + ": " + loader.errors().getFirst().exception());
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}

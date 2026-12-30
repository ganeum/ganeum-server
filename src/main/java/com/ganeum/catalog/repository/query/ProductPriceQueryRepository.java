package com.ganeum.catalog.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_REFERENCE;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.lateral;
import static org.jooq.impl.DSL.selectFrom;
import static org.jooq.impl.DSL.trueCondition;
import static org.jooq.impl.DSL.when;

import com.ganeum.catalog.ProductSource;
import com.ganeum.catalog.dto.ProductSort;
import com.ganeum.global.jooq.tables.records.ProductReferenceRecord;
import com.ganeum.global.pagination.SortValueCursor;
import com.ganeum.global.region.Region;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.DataType;
import org.jooq.Field;
import org.jooq.OrderField;
import org.jooq.Record;
import org.jooq.SelectConditionStep;
import org.jooq.Table;
import org.jooq.TableField;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ProductPriceQueryRepository {

    private static final DataType<BigDecimal> SORT_VALUE = SQLDataType.DECIMAL(12, 2);
    private static final BigDecimal ONLINE_ONLY = BigDecimal.ZERO;
    private static final BigDecimal NO_PRICE = BigDecimal.ONE.negate();
    // unit_price DECIMAL(12,2)의 가장 큰 값과 같아야 한다.
    private static final BigDecimal NO_UNIT_PRICE = new BigDecimal("9999999999.99");

    private final DSLContext dslContext;

    public List<ProductPrice> findPage(
            long itemId, PriceSources sources, ProductSort sort, Optional<SortValueCursor> cursor, int limit) {
        ReferenceTables references = ReferenceTables.of(sources);
        Field<BigDecimal> sortValue = sortValueOf(references, sort);
        return select(references, sortValue)
                .and(PRODUCT.ITEM_ID.eq(itemId))
                .and(cursor.map(lastRow -> isAfter(lastRow, sortValue, sort)).orElse(trueCondition()))
                .orderBy(orderOf(sortValue, sort), PRODUCT.ID)
                .limit(limit)
                .fetchInto(ProductPrice.class);
    }

    public Optional<ProductSource> findJudgeSource(long productId) {
        return dslContext
                .select(ITEM.JUDGE_SOURCE)
                .from(PRODUCT)
                .join(ITEM)
                .on(ITEM.ID.eq(PRODUCT.ITEM_ID))
                .where(PRODUCT.ID.eq(productId), PRODUCT.RETIRED.isFalse(), ITEM.RETIRED.isFalse())
                .fetchOptional(ITEM.JUDGE_SOURCE)
                .map(ProductSource::valueOf);
    }

    public Optional<ProductPrice> findProduct(long productId, PriceSources sources) {
        ReferenceTables references = ReferenceTables.of(sources);
        return select(references, inline(BigDecimal.ZERO))
                .and(PRODUCT.ID.eq(productId))
                .fetchOptionalInto(ProductPrice.class);
    }

    private SelectConditionStep<? extends Record> select(ReferenceTables references, Field<BigDecimal> sortValue) {
        return dslContext
                .select(
                        PRODUCT.ID,
                        PRODUCT.ITEM_ID,
                        PRODUCT.NAME,
                        PRODUCT.SPEC_LABEL,
                        references.store().field(PRODUCT_REFERENCE.SOURCE).as("store_source"),
                        references.online().field(PRODUCT_REFERENCE.SOURCE).as("online_source"),
                        references.shown(PRODUCT_REFERENCE.PRICE),
                        references.shown(PRODUCT_REFERENCE.UNIT_PRICE),
                        references.shown(PRODUCT_REFERENCE.MIN_PRICE),
                        references.shown(PRODUCT_REFERENCE.MAX_PRICE),
                        references.shown(PRODUCT_REFERENCE.SAMPLE_KIND),
                        references.shown(PRODUCT_REFERENCE.SAMPLE_COUNT),
                        references.shown(PRODUCT_REFERENCE.FEW_SAMPLES),
                        references.shown(PRODUCT_REFERENCE.AS_OF),
                        sortValue.as("sort_value"))
                .from(PRODUCT)
                .leftJoin(references.store())
                .on(trueCondition())
                .leftJoin(references.online())
                .on(trueCondition())
                .where(PRODUCT.RETIRED.isFalse());
    }

    private static Field<BigDecimal> sortValueOf(ReferenceTables references, ProductSort sort) {
        return switch (sort) {
            case STORES ->
                when(
                                references.hasStore(),
                                references
                                        .store()
                                        .field(PRODUCT_REFERENCE.SAMPLE_COUNT)
                                        .cast(SORT_VALUE))
                        .when(references.hasOnline(), ONLINE_ONLY)
                        .otherwise(NO_PRICE);
            case UNIT_PRICE -> coalesce(references.shown(PRODUCT_REFERENCE.UNIT_PRICE), NO_UNIT_PRICE);
        };
    }

    private static OrderField<BigDecimal> orderOf(Field<BigDecimal> sortValue, ProductSort sort) {
        return switch (sort) {
            case STORES -> sortValue.desc();
            case UNIT_PRICE -> sortValue.asc();
        };
    }

    private static Condition isAfter(SortValueCursor lastRow, Field<BigDecimal> sortValue, ProductSort sort) {
        Condition isLater = switch (sort) {
            case STORES -> sortValue.lt(lastRow.value());
            case UNIT_PRICE -> sortValue.gt(lastRow.value());
        };
        return isLater.or(sortValue.eq(lastRow.value()).and(PRODUCT.ID.gt(lastRow.id())));
    }

    public record PriceSources(ProductSource storeSource, LocalDate storeSince, LocalDate onlineSince) {}

    private record ReferenceTables(Table<ProductReferenceRecord> store, Table<ProductReferenceRecord> online) {

        static ReferenceTables of(PriceSources sources) {
            return new ReferenceTables(
                    findLatest(sources.storeSource(), sources.storeSince()).as("store"),
                    findLatest(ProductSource.ONLINE, sources.onlineSince()).as("online"));
        }

        private static Table<ProductReferenceRecord> findLatest(ProductSource source, LocalDate since) {
            return lateral(selectFrom(PRODUCT_REFERENCE)
                    .where(PRODUCT_REFERENCE.PRODUCT_ID.eq(PRODUCT.ID), PRODUCT_REFERENCE.SOURCE.eq(source.name()))
                    .and(PRODUCT_REFERENCE.REGION_CODE.eq(Region.NATIONAL.getCode()))
                    .and(PRODUCT_REFERENCE.AS_OF.ge(since))
                    .orderBy(PRODUCT_REFERENCE.AS_OF.desc())
                    .limit(1));
        }

        Condition hasStore() {
            return store.field(PRODUCT_REFERENCE.ID).isNotNull();
        }

        Condition hasOnline() {
            return online.field(PRODUCT_REFERENCE.ID).isNotNull();
        }

        <T> Field<T> shown(TableField<ProductReferenceRecord, T> field) {
            return when(hasStore(), store.field(field)).otherwise(online.field(field));
        }
    }

    public record ProductPrice(
            long id,
            long itemId,
            String name,
            String specLabel,
            String storeSource,
            String onlineSource,
            Integer price,
            BigDecimal unitPrice,
            Integer minPrice,
            Integer maxPrice,
            String sampleKind,
            Integer sampleCount,
            Boolean fewSamples,
            LocalDate asOf,
            BigDecimal sortValue) {}
}

package com.ganeum.source.repository.bulk;

import static com.ganeum.global.jooq.Tables.ITEM_JUDGE_BAND;
import static com.ganeum.global.jooq.Tables.ITEM_REFERENCE;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_REFERENCE;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.val;

import com.ganeum.catalog.ProductSource;
import com.ganeum.global.jooq.tables.records.ItemJudgeBandRecord;
import com.ganeum.global.jooq.tables.records.ItemReferenceRecord;
import com.ganeum.global.jooq.tables.records.ProductReferenceRecord;
import com.ganeum.source.reference.ItemPrice;
import com.ganeum.source.reference.MeasuredBand;
import com.ganeum.source.reference.ProductReference;
import com.ganeum.source.reference.ReferenceScope;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record1;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
public class ReferenceBulkRepository {

    private static final int BATCH_SIZE = 1000;

    private final DSLContext dslContext;

    public boolean hasReferenceAt(ProductSource source, LocalDate asOf) {
        return dslContext.fetchExists(
                        PRODUCT_REFERENCE, PRODUCT_REFERENCE.SOURCE.eq(source.name()), PRODUCT_REFERENCE.AS_OF.eq(asOf))
                || dslContext.fetchExists(
                        ITEM_REFERENCE, ITEM_REFERENCE.SOURCE.eq(source.name()), ITEM_REFERENCE.AS_OF.eq(asOf));
    }

    public Optional<LocalDate> findFirstReferenceDate(ProductSource source) {
        return dslContext
                .select(min(PRODUCT_REFERENCE.AS_OF))
                .from(PRODUCT_REFERENCE)
                .where(PRODUCT_REFERENCE.SOURCE.eq(source.name()))
                .fetchOptional(Record1::value1);
    }

    // 커밋 직후에 부르면 이미 끝난 트랜잭션에 들어가 저장되지 않으므로 새로 시작한다.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void replace(
            ProductSource source,
            ReferenceScope scope,
            List<ProductReference> references,
            List<ItemPrice> itemPrices,
            Instant computedAt) {
        replaceProductReferences(source, scope, references, computedAt);
        dslContext
                .deleteFrom(ITEM_REFERENCE)
                .where(ITEM_REFERENCE.SOURCE.eq(source.name()))
                .and(ITEM_REFERENCE.AS_OF.between(scope.from(), scope.to()))
                .and(isItemIn(scope, ITEM_REFERENCE.ITEM_ID))
                .execute();
        insertItemRanges(source, scope, computedAt);
        forEachBatch(
                itemPrices,
                batch -> dslContext
                        .insertInto(ITEM_REFERENCE)
                        .set(batch.stream()
                                .map(price -> toRecord(source, price, computedAt))
                                .toList())
                        .execute());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void replaceBands(ProductSource source, ReferenceScope scope, List<MeasuredBand> bands, Instant computedAt) {
        dslContext
                .deleteFrom(ITEM_JUDGE_BAND)
                .where(ITEM_JUDGE_BAND.SOURCE.eq(source.name()), isItemIn(scope, ITEM_JUDGE_BAND.ITEM_ID))
                .execute();
        forEachBatch(
                bands,
                batch -> dslContext
                        .insertInto(ITEM_JUDGE_BAND)
                        .set(batch.stream()
                                .map(band -> toRecord(source, band, computedAt))
                                .toList())
                        .execute());
    }

    private void replaceProductReferences(
            ProductSource source, ReferenceScope scope, List<ProductReference> references, Instant computedAt) {
        dslContext
                .deleteFrom(PRODUCT_REFERENCE)
                .where(PRODUCT_REFERENCE.SOURCE.eq(source.name()))
                .and(PRODUCT_REFERENCE.AS_OF.between(scope.from(), scope.to()))
                .and(isProductIn(scope))
                .execute();
        forEachBatch(
                references,
                batch -> dslContext
                        .insertInto(PRODUCT_REFERENCE)
                        .set(batch.stream()
                                .map(reference -> toRecord(reference, computedAt))
                                .toList())
                        .execute());
    }

    private void insertItemRanges(ProductSource source, ReferenceScope scope, Instant computedAt) {
        dslContext
                .insertInto(
                        ITEM_REFERENCE,
                        ITEM_REFERENCE.ITEM_ID,
                        ITEM_REFERENCE.KIND,
                        ITEM_REFERENCE.SOURCE,
                        ITEM_REFERENCE.REGION_CODE,
                        ITEM_REFERENCE.AS_OF,
                        ITEM_REFERENCE.LOW_UNIT_PRICE,
                        ITEM_REFERENCE.HIGH_UNIT_PRICE,
                        ITEM_REFERENCE.SAMPLE_KIND,
                        ITEM_REFERENCE.SAMPLE_COUNT,
                        ITEM_REFERENCE.COMPUTED_AT)
                .select(select(
                                PRODUCT.ITEM_ID,
                                val("RANGE"),
                                PRODUCT_REFERENCE.SOURCE,
                                PRODUCT_REFERENCE.REGION_CODE,
                                PRODUCT_REFERENCE.AS_OF,
                                min(PRODUCT_REFERENCE.UNIT_PRICE),
                                max(PRODUCT_REFERENCE.UNIT_PRICE),
                                val("PRODUCTS"),
                                count(),
                                val(UtcDateTimes.of(computedAt)))
                        .from(PRODUCT_REFERENCE)
                        .join(PRODUCT)
                        .on(PRODUCT.ID.eq(PRODUCT_REFERENCE.PRODUCT_ID))
                        .where(PRODUCT_REFERENCE.SOURCE.eq(source.name()), PRODUCT_REFERENCE.UNIT_PRICE.isNotNull())
                        .and(PRODUCT_REFERENCE
                                .SOURCE
                                .ne(ProductSource.ONLINE.name())
                                .or(PRODUCT_REFERENCE.FEW_SAMPLES.isFalse()))
                        .and(PRODUCT_REFERENCE.AS_OF.between(scope.from(), scope.to()))
                        .and(isItemIn(scope, PRODUCT.ITEM_ID))
                        .and(PRODUCT.RETIRED.isFalse())
                        .groupBy(
                                PRODUCT.ITEM_ID,
                                PRODUCT_REFERENCE.SOURCE,
                                PRODUCT_REFERENCE.REGION_CODE,
                                PRODUCT_REFERENCE.AS_OF))
                .execute();
    }

    private static Condition isItemIn(ReferenceScope scope, Field<Long> itemId) {
        if (scope.isEveryItem()) {
            return noCondition();
        }
        return itemId.in(scope.itemIds());
    }

    private static Condition isProductIn(ReferenceScope scope) {
        if (scope.isEveryItem()) {
            return noCondition();
        }
        return PRODUCT_REFERENCE.PRODUCT_ID.in(
                select(PRODUCT.ID).from(PRODUCT).where(PRODUCT.ITEM_ID.in(scope.itemIds())));
    }

    private static <T> void forEachBatch(List<T> values, Consumer<List<T>> consumer) {
        for (int start = 0; start < values.size(); start += BATCH_SIZE) {
            consumer.accept(values.subList(start, Math.min(start + BATCH_SIZE, values.size())));
        }
    }

    private static ItemJudgeBandRecord toRecord(ProductSource source, MeasuredBand band, Instant computedAt) {
        return new ItemJudgeBandRecord(
                band.itemId(), source.name(), band.percent(), band.sampleCount(), UtcDateTimes.of(computedAt));
    }

    private static ItemReferenceRecord toRecord(ProductSource source, ItemPrice price, Instant computedAt) {
        ItemReferenceRecord record = new ItemReferenceRecord();
        record.setItemId(price.itemId());
        record.setKind("PRICE");
        record.setSource(source.name());
        record.setRegionCode(price.region().getCode());
        record.setAsOf(price.asOf());
        record.setPrice(price.unitPrice().setScale(0, RoundingMode.HALF_UP).intValueExact());
        record.setUnitPrice(price.unitPrice());
        record.setSampleKind(price.sampleKind().name());
        record.setSampleCount(price.sampleCount());
        record.setComputedAt(UtcDateTimes.of(computedAt));
        return record;
    }

    private static ProductReferenceRecord toRecord(ProductReference reference, Instant computedAt) {
        ProductReferenceRecord record = new ProductReferenceRecord();
        record.setProductId(reference.productId());
        record.setSource(reference.source().name());
        record.setRegionCode(reference.region().getCode());
        record.setAsOf(reference.asOf());
        record.setBasisKind(reference.basisKind().name());
        record.setPrice(reference.price());
        record.setUnitPrice(reference.unitPrice());
        record.setMinPrice(reference.minPrice());
        record.setMaxPrice(reference.maxPrice());
        record.setSampleKind(reference.sampleKind().name());
        record.setSampleCount(reference.sampleCount());
        record.setFewSamples(reference.fewSamples());
        record.setComputedAt(UtcDateTimes.of(computedAt));
        return record;
    }
}

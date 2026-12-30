package com.ganeum.source.repository.bulk;

import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_REFERENCE;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.select;

import com.ganeum.catalog.ProductSource;
import com.ganeum.global.jooq.tables.records.ProductReferenceRecord;
import com.ganeum.source.reference.ProductReference;
import com.ganeum.source.reference.ReferenceScope;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Record1;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
public class ReferenceBulkRepository {

    private static final int BATCH_SIZE = 1000;

    private final DSLContext dslContext;

    public boolean hasReferenceAt(ProductSource source, LocalDate asOf) {
        return dslContext.fetchExists(
                PRODUCT_REFERENCE, PRODUCT_REFERENCE.SOURCE.eq(source.name()), PRODUCT_REFERENCE.AS_OF.eq(asOf));
    }

    public Optional<LocalDate> findFirstReferenceDate(ProductSource source) {
        return dslContext
                .select(min(PRODUCT_REFERENCE.AS_OF))
                .from(PRODUCT_REFERENCE)
                .where(PRODUCT_REFERENCE.SOURCE.eq(source.name()))
                .fetchOptional(Record1::value1);
    }

    @Transactional
    public void replaceProductReferences(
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

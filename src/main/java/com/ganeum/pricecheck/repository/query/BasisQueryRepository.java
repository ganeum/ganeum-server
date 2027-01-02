package com.ganeum.pricecheck.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM_REFERENCE;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_REFERENCE;

import com.ganeum.catalog.ProductSource;
import com.ganeum.global.region.Region;
import com.ganeum.pricecheck.judgment.Basis.ItemRange;
import com.ganeum.pricecheck.judgment.LikelyProducts.PricedProduct;
import com.ganeum.pricecheck.judgment.SampleKind;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Records;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class BasisQueryRepository {

    private final DSLContext dslContext;

    public Optional<StoredReference> findProductReference(long productId, ProductSource source, LocalDate since) {
        return dslContext
                .select(
                        PRODUCT_REFERENCE.PRICE,
                        PRODUCT_REFERENCE.UNIT_PRICE,
                        PRODUCT_REFERENCE.SAMPLE_KIND.convertFrom(SampleKind::valueOf),
                        PRODUCT_REFERENCE.SAMPLE_COUNT,
                        PRODUCT_REFERENCE.FEW_SAMPLES,
                        PRODUCT_REFERENCE.AS_OF)
                .from(PRODUCT_REFERENCE)
                .where(PRODUCT_REFERENCE.PRODUCT_ID.eq(productId), PRODUCT_REFERENCE.SOURCE.eq(source.name()))
                .and(PRODUCT_REFERENCE.REGION_CODE.eq(Region.NATIONAL.getCode()))
                .and(PRODUCT_REFERENCE.AS_OF.ge(since))
                .orderBy(PRODUCT_REFERENCE.AS_OF.desc())
                .limit(1)
                .fetchOptional(Records.mapping(StoredReference::new));
    }

    public Optional<StoredItemPrice> findItemPrice(long itemId, ProductSource source, LocalDate since) {
        return dslContext
                .select(
                        ITEM_REFERENCE.UNIT_PRICE,
                        ITEM_REFERENCE.SAMPLE_KIND.convertFrom(SampleKind::valueOf),
                        ITEM_REFERENCE.SAMPLE_COUNT,
                        ITEM_REFERENCE.AS_OF)
                .from(ITEM_REFERENCE)
                .where(ITEM_REFERENCE.ITEM_ID.eq(itemId), ITEM_REFERENCE.KIND.eq("PRICE"))
                .and(ITEM_REFERENCE.SOURCE.eq(source.name()))
                .and(ITEM_REFERENCE.REGION_CODE.eq(Region.NATIONAL.getCode()))
                .and(ITEM_REFERENCE.AS_OF.ge(since))
                .orderBy(ITEM_REFERENCE.AS_OF.desc())
                .limit(1)
                .fetchOptional(Records.mapping(StoredItemPrice::new));
    }

    public Optional<ItemRange> findItemRange(long itemId, ProductSource source, LocalDate since) {
        return dslContext
                .select(
                        ITEM_REFERENCE.SOURCE.convertFrom(ProductSource::valueOf),
                        ITEM_REFERENCE.LOW_UNIT_PRICE,
                        ITEM_REFERENCE.HIGH_UNIT_PRICE,
                        ITEM_REFERENCE.SAMPLE_COUNT,
                        ITEM_REFERENCE.AS_OF)
                .from(ITEM_REFERENCE)
                .where(ITEM_REFERENCE.ITEM_ID.eq(itemId), ITEM_REFERENCE.KIND.eq("RANGE"))
                .and(ITEM_REFERENCE.SOURCE.eq(source.name()))
                .and(ITEM_REFERENCE.REGION_CODE.eq(Region.NATIONAL.getCode()))
                .and(ITEM_REFERENCE.AS_OF.ge(since))
                .orderBy(ITEM_REFERENCE.AS_OF.desc())
                .limit(1)
                .fetchOptional(Records.mapping(ItemRange::new));
    }

    public List<PricedProduct> findProductsInRange(long itemId, ItemRange range) {
        return dslContext
                .select(PRODUCT.ID, PRODUCT.NAME, PRODUCT_REFERENCE.UNIT_PRICE, PRODUCT_REFERENCE.SAMPLE_COUNT)
                .from(PRODUCT)
                .join(PRODUCT_REFERENCE)
                .on(PRODUCT_REFERENCE.PRODUCT_ID.eq(PRODUCT.ID))
                .where(PRODUCT.ITEM_ID.eq(itemId), PRODUCT.RETIRED.isFalse())
                .and(PRODUCT_REFERENCE.SOURCE.eq(range.foundIn().name()))
                .and(PRODUCT_REFERENCE.REGION_CODE.eq(Region.NATIONAL.getCode()))
                .and(PRODUCT_REFERENCE.AS_OF.eq(range.asOf()))
                .and(PRODUCT_REFERENCE
                        .SOURCE
                        .ne(ProductSource.ONLINE.name())
                        .or(PRODUCT_REFERENCE.FEW_SAMPLES.isFalse()))
                .and(PRODUCT_REFERENCE.UNIT_PRICE.isNotNull())
                .fetch(Records.mapping(PricedProduct::new));
    }

    public record StoredReference(
            int price,
            BigDecimal unitPrice,
            SampleKind sampleKind,
            int sampleCount,
            boolean fewSamples,
            LocalDate asOf) {}

    public record StoredItemPrice(BigDecimal unitPrice, SampleKind sampleKind, int sampleCount, LocalDate asOf) {}
}

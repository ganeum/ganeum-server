package com.ganeum.catalog.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.ITEM_ALIAS;
import static com.ganeum.global.jooq.Tables.ITEM_JUDGE_BAND;
import static com.ganeum.global.jooq.Tables.ITEM_REFERENCE;
import static com.ganeum.global.jooq.Tables.ITEM_TREND_POINT;

import com.ganeum.catalog.ProductSource;
import com.ganeum.catalog.dto.ReferenceKind;
import com.ganeum.global.region.Region;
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
public class ItemReferenceQueryRepository {

    private final DSLContext dslContext;

    public Optional<ProductSource> findJudgeSource(long itemId) {
        return dslContext
                .select(ITEM.JUDGE_SOURCE)
                .from(ITEM)
                .where(ITEM.ID.eq(itemId), ITEM.RETIRED.isFalse())
                .fetchOptional(ITEM.JUDGE_SOURCE)
                .map(ProductSource::valueOf);
    }

    public PricedItem findPricedItem(long itemId) {
        return dslContext
                .select(
                        ITEM.JUDGE_SOURCE.convertFrom(ProductSource::valueOf),
                        ITEM.COMPARE_AMOUNT,
                        ITEM.COMPARE_UNIT,
                        ITEM.COMPARE_LABEL,
                        ITEM.TREND_SOURCE)
                .from(ITEM)
                .where(ITEM.ID.eq(itemId))
                .fetchSingle(Records.mapping(PricedItem::new));
    }

    public List<String> findAliases(long itemId) {
        return dslContext
                .select(ITEM_ALIAS.ALIAS)
                .from(ITEM_ALIAS)
                .where(ITEM_ALIAS.ITEM_ID.eq(itemId))
                .orderBy(ITEM_ALIAS.ID)
                .fetch(ITEM_ALIAS.ALIAS);
    }

    public Optional<LatestReference> findLatest(
            long itemId, ReferenceKind kind, ProductSource source, LocalDate since) {
        return dslContext
                .select(
                        ITEM_REFERENCE.KIND.convertFrom(ReferenceKind::valueOf),
                        ITEM_REFERENCE.SOURCE.convertFrom(ProductSource::valueOf),
                        ITEM_REFERENCE.AS_OF,
                        ITEM_REFERENCE.UNIT_PRICE,
                        ITEM_REFERENCE.LOW_UNIT_PRICE,
                        ITEM_REFERENCE.HIGH_UNIT_PRICE,
                        ITEM_REFERENCE.SAMPLE_KIND,
                        ITEM_REFERENCE.SAMPLE_COUNT)
                .from(ITEM_REFERENCE)
                .where(ITEM_REFERENCE.ITEM_ID.eq(itemId), ITEM_REFERENCE.KIND.eq(kind.name()))
                .and(ITEM_REFERENCE.SOURCE.eq(source.name()))
                .and(ITEM_REFERENCE.REGION_CODE.eq(Region.NATIONAL.getCode()))
                .and(ITEM_REFERENCE.AS_OF.ge(since))
                .orderBy(ITEM_REFERENCE.AS_OF.desc())
                .limit(1)
                .fetchOptional(Records.mapping(LatestReference::new));
    }

    public Optional<BigDecimal> findBandPercent(long itemId, ProductSource source) {
        return dslContext
                .select(ITEM_JUDGE_BAND.BAND_PCT)
                .from(ITEM_JUDGE_BAND)
                .where(ITEM_JUDGE_BAND.ITEM_ID.eq(itemId), ITEM_JUDGE_BAND.SOURCE.eq(source.name()))
                .fetchOptional(ITEM_JUDGE_BAND.BAND_PCT);
    }

    public boolean hasTrend(long itemId, String trendSource) {
        return dslContext.fetchExists(
                ITEM_TREND_POINT, ITEM_TREND_POINT.ITEM_ID.eq(itemId), ITEM_TREND_POINT.SOURCE.eq(trendSource));
    }

    public record PricedItem(
            ProductSource judgeSource,
            BigDecimal compareAmount,
            String compareUnit,
            String compareLabel,
            String trendSource) {}

    public record LatestReference(
            ReferenceKind kind,
            ProductSource source,
            LocalDate asOf,
            BigDecimal unitPrice,
            BigDecimal lowUnitPrice,
            BigDecimal highUnitPrice,
            String sampleKind,
            int sampleCount) {}
}

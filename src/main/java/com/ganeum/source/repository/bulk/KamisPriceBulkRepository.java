package com.ganeum.source.repository.bulk;

import static com.ganeum.global.jooq.Tables.KAMIS_PRICE;

import com.ganeum.global.jooq.tables.records.KamisPriceRecord;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class KamisPriceBulkRepository {

    private final DSLContext dslContext;

    public void addPrices(long fetchId, List<KamisPrice> prices) {
        if (prices.isEmpty()) {
            return;
        }
        dslContext
                .insertInto(KAMIS_PRICE)
                .set(prices.stream().map(price -> toRecord(fetchId, price)).toList())
                .onDuplicateKeyUpdate()
                .set(KAMIS_PRICE.ID, KAMIS_PRICE.ID)
                .execute();
    }

    public int countPrices(long fetchId) {
        return dslContext.fetchCount(KAMIS_PRICE, KAMIS_PRICE.SOURCE_FETCH_ID.eq(fetchId));
    }

    public int countPrices(LocalDate from, LocalDate to) {
        return dslContext.fetchCount(KAMIS_PRICE, KAMIS_PRICE.SURVEY_DATE.between(from, to));
    }

    private static KamisPriceRecord toRecord(long fetchId, KamisPrice price) {
        KamisPriceRecord record = new KamisPriceRecord();
        record.setSourceFetchId(fetchId);
        record.setSurveyDate(price.surveyDate());
        record.setCategoryCode(price.categoryCode());
        record.setItemCode(price.itemCode());
        record.setItemName(price.itemName());
        record.setVarietyCode(price.varietyCode());
        record.setVarietyName(price.varietyName());
        record.setGradeCode(price.gradeCode());
        record.setGradeName(price.gradeName());
        record.setRegionCode(price.regionCode());
        record.setRegionName(price.regionName());
        record.setMarketCode(price.marketCode());
        record.setMarketName(price.marketName());
        record.setUnitSize(price.unitSize());
        record.setUnit(price.unit());
        record.setPrice(price.price());
        record.setConvertedPrice(price.convertedPrice());
        record.setRegisteredAt(UtcDateTimes.of(price.registeredAt()));
        return record;
    }

    public record KamisPrice(
            LocalDate surveyDate,
            String categoryCode,
            String itemCode,
            String itemName,
            String varietyCode,
            String varietyName,
            String gradeCode,
            String gradeName,
            String regionCode,
            String regionName,
            String marketCode,
            String marketName,
            BigDecimal unitSize,
            String unit,
            int price,
            Integer convertedPrice,
            Instant registeredAt) {

        public KamisPriceKey key() {
            return new KamisPriceKey(surveyDate, itemCode, varietyCode, gradeCode, regionCode, marketCode);
        }
    }

    /** kamis_price의 유일 키와 같아야 한다. */
    public record KamisPriceKey(
            LocalDate surveyDate,
            String itemCode,
            String varietyCode,
            String gradeCode,
            String regionCode,
            String marketCode) {}
}

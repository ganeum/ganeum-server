package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.KAMIS_PRICE;
import static org.jooq.impl.DSL.min;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Record1;
import org.jooq.Records;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class KamisSampleQueryRepository {

    private final DSLContext dslContext;

    public Optional<LocalDate> findEarliestDate() {
        return dslContext.select(min(KAMIS_PRICE.SURVEY_DATE)).from(KAMIS_PRICE).fetchOptional(Record1::value1);
    }

    public List<SurveyPrice> findPrices(Collection<String> kamisItemCodes, LocalDate from, LocalDate to) {
        return dslContext
                .select(
                        KAMIS_PRICE.SURVEY_DATE,
                        KAMIS_PRICE.CATEGORY_CODE,
                        KAMIS_PRICE.ITEM_CODE,
                        KAMIS_PRICE.VARIETY_CODE,
                        KAMIS_PRICE.VARIETY_NAME,
                        KAMIS_PRICE.GRADE_NAME,
                        KAMIS_PRICE.REGION_CODE,
                        KAMIS_PRICE.MARKET_CODE,
                        KAMIS_PRICE.UNIT_SIZE,
                        KAMIS_PRICE.UNIT,
                        KAMIS_PRICE.PRICE)
                .from(KAMIS_PRICE)
                .where(KAMIS_PRICE.ITEM_CODE.in(kamisItemCodes), KAMIS_PRICE.SURVEY_DATE.between(from, to))
                .fetch(Records.mapping(SurveyPrice::new));
    }

    public record SurveyPrice(
            LocalDate surveyDate,
            String categoryCode,
            String itemCode,
            String varietyCode,
            String varietyName,
            String gradeName,
            String regionCode,
            String marketCode,
            BigDecimal unitSize,
            String unit,
            int price) {

        public String code() {
            return String.join("-", categoryCode, itemCode, varietyCode);
        }

        public boolean isRegionAverage() {
            return marketCode.isEmpty();
        }
    }
}

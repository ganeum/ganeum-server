package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_PRICE;
import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_STORE;
import static org.jooq.impl.DSL.countDistinct;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Record1;
import org.jooq.Record2;
import org.jooq.Records;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ChamgagyeokSampleQueryRepository {

    private final DSLContext dslContext;

    public Optional<LocalDate> findEarliestDate() {
        return dslContext
                .select(min(CHAMGAGYEOK_PRICE.SURVEY_DATE))
                .from(CHAMGAGYEOK_PRICE)
                .fetchOptional(Record1::value1);
    }

    public Optional<SurveyPeriod> findPeriod(long fetchId) {
        return dslContext
                .select(min(CHAMGAGYEOK_PRICE.SURVEY_DATE), max(CHAMGAGYEOK_PRICE.SURVEY_DATE))
                .from(CHAMGAGYEOK_PRICE)
                .where(CHAMGAGYEOK_PRICE.SOURCE_FETCH_ID.eq(fetchId))
                .fetchOptional(Records.mapping(SurveyPeriod::new))
                .filter(period -> period.from() != null);
    }

    public Map<LocalDate, Integer> countStores(LocalDate from, LocalDate to) {
        return dslContext
                .select(CHAMGAGYEOK_PRICE.SURVEY_DATE, countDistinct(CHAMGAGYEOK_PRICE.ENTP_ID))
                .from(CHAMGAGYEOK_PRICE)
                .where(CHAMGAGYEOK_PRICE.SURVEY_DATE.between(from, to))
                .groupBy(CHAMGAGYEOK_PRICE.SURVEY_DATE)
                .fetchMap(Record2::value1, Record2::value2);
    }

    public List<StorePrice> findRegularPrices(Collection<LocalDate> surveyDates, Collection<Long> goodIds) {
        return dslContext
                .select(
                        CHAMGAGYEOK_PRICE.GOOD_ID,
                        CHAMGAGYEOK_PRICE.SURVEY_DATE,
                        CHAMGAGYEOK_STORE.SIDO_CODE,
                        CHAMGAGYEOK_PRICE.PRICE)
                .from(CHAMGAGYEOK_PRICE)
                .leftJoin(CHAMGAGYEOK_STORE)
                .on(CHAMGAGYEOK_STORE.ENTP_ID.eq(CHAMGAGYEOK_PRICE.ENTP_ID))
                .where(CHAMGAGYEOK_PRICE.SURVEY_DATE.in(surveyDates), CHAMGAGYEOK_PRICE.GOOD_ID.in(goodIds))
                .and(CHAMGAGYEOK_PRICE.DISCOUNTED.isFalse())
                .and(CHAMGAGYEOK_PRICE.PLUS_ONE.isFalse())
                .fetch(Records.mapping(StorePrice::new));
    }

    public record SurveyPeriod(LocalDate from, LocalDate to) {}

    public record StorePrice(long goodId, LocalDate surveyDate, String sidoCode, int price) {}
}

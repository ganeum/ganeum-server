package com.ganeum.pricecheck.repository.query;

import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_PRICE;
import static com.ganeum.global.jooq.Tables.PRODUCT_SOURCE_CODE;
import static org.jooq.impl.DSL.count;

import com.ganeum.catalog.ProductSource;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Records;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class StorePriceQueryRepository {

    private final DSLContext dslContext;

    public List<PriceCount> countRegularPrices(long productId, LocalDate surveyDate) {
        return dslContext
                .select(CHAMGAGYEOK_PRICE.PRICE, count())
                .from(PRODUCT_SOURCE_CODE)
                .join(CHAMGAGYEOK_PRICE)
                .on(CHAMGAGYEOK_PRICE.GOOD_ID.eq(PRODUCT_SOURCE_CODE.CODE.cast(SQLDataType.BIGINT)))
                .where(PRODUCT_SOURCE_CODE.PRODUCT_ID.eq(productId))
                .and(PRODUCT_SOURCE_CODE.SOURCE.eq(ProductSource.CHAMGAGYEOK.name()))
                .and(CHAMGAGYEOK_PRICE.SURVEY_DATE.eq(surveyDate))
                .and(CHAMGAGYEOK_PRICE.DISCOUNTED.isFalse())
                .and(CHAMGAGYEOK_PRICE.PLUS_ONE.isFalse())
                .groupBy(CHAMGAGYEOK_PRICE.PRICE)
                .fetch(Records.mapping(PriceCount::new));
    }

    public record PriceCount(int price, int stores) {}
}

package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.ONLINE_LISTING;
import static com.ganeum.global.jooq.Tables.ONLINE_PRICE;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_SOURCE_CODE;
import static org.jooq.impl.DSL.min;

import com.ganeum.catalog.ProductSource;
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
public class OnlineSampleQueryRepository {

    private final DSLContext dslContext;

    public Optional<LocalDate> findEarliestDate() {
        return dslContext
                .select(min(ONLINE_LISTING.FIRST_SEEN))
                .from(PRODUCT_SOURCE_CODE)
                .join(PRODUCT)
                .on(PRODUCT.ID.eq(PRODUCT_SOURCE_CODE.PRODUCT_ID), PRODUCT.RETIRED.isFalse())
                .join(ONLINE_LISTING)
                .on(ONLINE_LISTING.GROUP_ID.eq(PRODUCT_SOURCE_CODE.CODE.cast(Long.class)))
                .where(PRODUCT_SOURCE_CODE.SOURCE.eq(ProductSource.ONLINE.name()))
                .and(ONLINE_LISTING.EXCLUDED_REASON.isNull())
                .fetchOptional(Record1::value1);
    }

    public List<ListingPrice> findPrices(Collection<Long> groupIds, LocalDate from, LocalDate to) {
        return dslContext
                .select(
                        ONLINE_LISTING.GROUP_ID,
                        ONLINE_LISTING.ID,
                        ONLINE_LISTING.PARSED_PACK,
                        ONLINE_PRICE.PRICE_DATE,
                        ONLINE_PRICE.SALE_PRICE)
                .from(ONLINE_LISTING)
                .join(ONLINE_PRICE)
                .on(ONLINE_PRICE.LISTING_ID.eq(ONLINE_LISTING.ID))
                .where(ONLINE_LISTING.GROUP_ID.in(groupIds), ONLINE_LISTING.EXCLUDED_REASON.isNull())
                .and(ONLINE_PRICE.PRICE_DATE.between(from, to))
                .fetch(Records.mapping(ListingPrice::new));
    }

    public record ListingPrice(long groupId, long listingId, int packCount, LocalDate priceDate, int salePrice) {}
}

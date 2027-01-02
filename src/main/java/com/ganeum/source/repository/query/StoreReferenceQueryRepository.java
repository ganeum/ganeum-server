package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.PRODUCT_REFERENCE;

import com.ganeum.catalog.ProductSource;
import com.ganeum.global.region.Region;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Record2;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class StoreReferenceQueryRepository {

    private final DSLContext dslContext;

    public Map<Long, Integer> findLatestPrices(Collection<Long> productIds, LocalDate since) {
        return dslContext
                .select(PRODUCT_REFERENCE.PRODUCT_ID, PRODUCT_REFERENCE.PRICE)
                .from(PRODUCT_REFERENCE)
                .where(PRODUCT_REFERENCE.PRODUCT_ID.in(productIds))
                .and(PRODUCT_REFERENCE.SOURCE.eq(ProductSource.CHAMGAGYEOK.name()))
                .and(PRODUCT_REFERENCE.REGION_CODE.eq(Region.NATIONAL.getCode()))
                .and(PRODUCT_REFERENCE.AS_OF.ge(since))
                .orderBy(PRODUCT_REFERENCE.AS_OF.desc())
                .fetch()
                .stream()
                .collect(Collectors.toMap(Record2::value1, Record2::value2, (latest, earlier) -> latest));
    }
}

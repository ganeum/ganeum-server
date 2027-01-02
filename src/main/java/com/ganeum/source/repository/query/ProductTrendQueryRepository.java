package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_REFERENCE;
import static org.jooq.impl.DSL.max;

import com.ganeum.catalog.ProductSource;
import com.ganeum.global.region.Region;
import com.ganeum.source.dto.TrendResponse.Point;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Record1;
import org.jooq.Records;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ProductTrendQueryRepository {

    private final DSLContext dslContext;

    public Optional<TrendProduct> findProduct(long productId) {
        return dslContext
                .select(
                        PRODUCT.ID,
                        PRODUCT.NAME,
                        ITEM.COMPARE_LABEL,
                        ITEM.JUDGE_SOURCE.convertFrom(ProductSource::valueOf))
                .from(PRODUCT)
                .join(ITEM)
                .on(ITEM.ID.eq(PRODUCT.ITEM_ID))
                .where(PRODUCT.ID.eq(productId), PRODUCT.RETIRED.isFalse(), ITEM.RETIRED.isFalse())
                .fetchOptional(Records.mapping(TrendProduct::new));
    }

    public Optional<LocalDate> findLastDate(long productId, ProductSource source) {
        return dslContext
                .select(max(PRODUCT_REFERENCE.AS_OF))
                .from(PRODUCT_REFERENCE)
                .where(isTrendOf(productId, source))
                .fetchOptional(Record1::value1);
    }

    public List<Point> findPoints(long productId, ProductSource source, LocalDate from) {
        return dslContext
                .select(PRODUCT_REFERENCE.AS_OF, PRODUCT_REFERENCE.UNIT_PRICE)
                .from(PRODUCT_REFERENCE)
                .where(isTrendOf(productId, source))
                .and(PRODUCT_REFERENCE.AS_OF.ge(from))
                .orderBy(PRODUCT_REFERENCE.AS_OF)
                .fetch(Records.mapping(Point::new));
    }

    private static Condition isTrendOf(long productId, ProductSource source) {
        Condition isNationalUnitPrice = PRODUCT_REFERENCE
                .PRODUCT_ID
                .eq(productId)
                .and(PRODUCT_REFERENCE.SOURCE.eq(source.name()))
                .and(PRODUCT_REFERENCE.REGION_CODE.eq(Region.NATIONAL.getCode()))
                .and(PRODUCT_REFERENCE.UNIT_PRICE.isNotNull());
        if (source == ProductSource.ONLINE) {
            return isNationalUnitPrice.and(PRODUCT_REFERENCE.FEW_SAMPLES.isFalse());
        }
        return isNationalUnitPrice;
    }

    public record TrendProduct(long id, String name, String compareLabel, ProductSource judgeSource) {}
}

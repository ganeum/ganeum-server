package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_SOURCE_CODE;

import com.ganeum.catalog.ProductSource;
import com.ganeum.catalog.Quantity;
import com.ganeum.source.reference.PackSize;
import com.ganeum.source.reference.ReferenceScope;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Records;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class LinkedProductQueryRepository {

    private final DSLContext dslContext;

    public List<LinkedProduct> find(ProductSource source, ReferenceScope scope) {
        return dslContext
                .select(
                        PRODUCT.ID,
                        PRODUCT.ITEM_ID,
                        PRODUCT_SOURCE_CODE.CODE,
                        PRODUCT_SOURCE_CODE.GRADE,
                        PRODUCT.AMOUNT,
                        PRODUCT.AMOUNT_UNIT,
                        PRODUCT.PACK_COUNT,
                        ITEM.COMPARE_AMOUNT,
                        ITEM.COMPARE_UNIT,
                        ITEM.JUDGE_SOURCE)
                .from(PRODUCT_SOURCE_CODE)
                .join(PRODUCT)
                .on(PRODUCT.ID.eq(PRODUCT_SOURCE_CODE.PRODUCT_ID))
                .join(ITEM)
                .on(ITEM.ID.eq(PRODUCT.ITEM_ID))
                .where(PRODUCT_SOURCE_CODE.SOURCE.eq(source.name()), PRODUCT.RETIRED.isFalse())
                .and(ScopeConditions.includes(scope, PRODUCT.ITEM_ID))
                .orderBy(PRODUCT.ID, PRODUCT_SOURCE_CODE.CODE)
                .fetch(Records.mapping(LinkedProduct::new));
    }

    public record LinkedProduct(
            long id,
            long itemId,
            String code,
            String grade,
            BigDecimal amount,
            String amountUnit,
            int packCount,
            BigDecimal compareAmount,
            String compareUnit,
            String judgeSource) {

        public Quantity compareBasis() {
            return Quantity.of(compareAmount, compareUnit);
        }

        public Optional<BigDecimal> unitPrice(BigDecimal price) {
            if (amount == null) {
                return Optional.empty();
            }
            boolean packagedGoods = judgeSource.equals(ProductSource.CHAMGAGYEOK.name());
            return new PackSize(Quantity.of(amount, amountUnit), packCount, packagedGoods)
                    .unitPrice(price, compareBasis());
        }
    }
}

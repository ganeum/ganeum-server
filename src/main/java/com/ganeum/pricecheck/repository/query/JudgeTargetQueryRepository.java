package com.ganeum.pricecheck.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static org.jooq.impl.DSL.length;
import static org.jooq.impl.DSL.val;

import com.ganeum.catalog.PackSize;
import com.ganeum.catalog.ProductSource;
import com.ganeum.catalog.Quantity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Record6;
import org.jooq.Records;
import org.jooq.SelectJoinStep;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class JudgeTargetQueryRepository {

    private final DSLContext dslContext;

    public Optional<JudgedItem> findItem(long itemId) {
        return dslContext
                .select(
                        ITEM.ID,
                        ITEM.DISPLAY_NAME,
                        ITEM.ICON_KEY,
                        ITEM.JUDGE_SOURCE.convertFrom(ProductSource::valueOf),
                        ITEM.COMPARE_AMOUNT,
                        ITEM.COMPARE_UNIT,
                        ITEM.COMPARE_LABEL)
                .from(ITEM)
                .where(ITEM.ID.eq(itemId), ITEM.RETIRED.isFalse())
                .fetchOptional(Records.mapping(JudgedItem::new));
    }

    public Optional<JudgedProduct> findProduct(long itemId, long productId) {
        return selectProducts()
                .where(PRODUCT.ID.eq(productId), PRODUCT.ITEM_ID.eq(itemId), PRODUCT.RETIRED.isFalse())
                .fetchOptional(Records.mapping(JudgedProduct::new));
    }

    public List<JudgedProduct> findSimilarProducts(long itemId, String cleanName, int limit) {
        return selectProducts()
                .where(PRODUCT.ITEM_ID.eq(itemId), PRODUCT.RETIRED.isFalse())
                .and(PRODUCT.CLEAN_NAME.contains(cleanName).or(val(cleanName).contains(PRODUCT.CLEAN_NAME)))
                .orderBy(length(PRODUCT.CLEAN_NAME), PRODUCT.ID)
                .limit(limit)
                .fetch(Records.mapping(JudgedProduct::new));
    }

    public int countProducts(long itemId) {
        return dslContext.fetchCount(PRODUCT, PRODUCT.ITEM_ID.eq(itemId), PRODUCT.RETIRED.isFalse());
    }

    private SelectJoinStep<Record6<Long, String, String, BigDecimal, String, Integer>> selectProducts() {
        return dslContext
                .select(
                        PRODUCT.ID,
                        PRODUCT.NAME,
                        PRODUCT.SPEC_LABEL,
                        PRODUCT.AMOUNT,
                        PRODUCT.AMOUNT_UNIT,
                        PRODUCT.PACK_COUNT)
                .from(PRODUCT);
    }

    public record JudgedItem(
            long id,
            String name,
            String iconKey,
            ProductSource judgeSource,
            BigDecimal compareAmount,
            String compareUnit,
            String compareLabel) {

        public Quantity compareBasis() {
            return Quantity.of(compareAmount, compareUnit);
        }

        public String unitLabel() {
            return compareLabel + "당";
        }
    }

    public record JudgedProduct(
            long id, String name, String specLabel, BigDecimal amount, String amountUnit, int packCount) {

        public Optional<PackSize> packSize(ProductSource judgeSource) {
            return PackSize.of(amount, amountUnit, packCount, judgeSource);
        }
    }
}

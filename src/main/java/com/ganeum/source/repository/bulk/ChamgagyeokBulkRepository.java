package com.ganeum.source.repository.bulk;

import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_GOOD;
import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_PRICE;
import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_STORE;

import com.ganeum.global.jooq.tables.records.ChamgagyeokGoodRecord;
import com.ganeum.global.jooq.tables.records.ChamgagyeokPriceRecord;
import com.ganeum.global.jooq.tables.records.ChamgagyeokStoreRecord;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ChamgagyeokBulkRepository {

    private final DSLContext dslContext;
    private final Clock clock;

    public void overwriteProducts(long fetchId, List<ChamgagyeokProduct> products) {
        LocalDateTime updatedAt = LocalDateTime.now(clock);
        List<ChamgagyeokGoodRecord> records = products.stream()
                .map(product -> new ChamgagyeokGoodRecord(
                        product.goodId(),
                        product.name(),
                        product.subClassCode(),
                        product.amount(),
                        product.amountUnit(),
                        product.makerCode(),
                        fetchId,
                        updatedAt))
                .toList();
        dslContext
                .insertInto(CHAMGAGYEOK_GOOD)
                .set(records)
                .onDuplicateKeyUpdate()
                .setAllToExcluded()
                .execute();
    }

    public void overwriteStores(long fetchId, List<ChamgagyeokStore> stores) {
        LocalDateTime updatedAt = LocalDateTime.now(clock);
        List<ChamgagyeokStoreRecord> records = stores.stream()
                .map(store -> new ChamgagyeokStoreRecord(
                        store.entpId(),
                        store.name(),
                        store.storeType(),
                        store.address(),
                        store.sidoCode(),
                        store.areaCode(),
                        fetchId,
                        updatedAt))
                .toList();
        dslContext
                .insertInto(CHAMGAGYEOK_STORE)
                .set(records)
                .onDuplicateKeyUpdate()
                .setAllToExcluded()
                .execute();
    }

    // INSERT IGNORE는 잘린 값 같은 다른 오류까지 숨겨서 쓰지 않는다.
    public void addPrices(long fetchId, List<StorePrice> prices) {
        List<ChamgagyeokPriceRecord> records =
                prices.stream().map(price -> toRecord(fetchId, price)).toList();
        dslContext
                .insertInto(CHAMGAGYEOK_PRICE)
                .set(records)
                .onDuplicateKeyUpdate()
                .set(CHAMGAGYEOK_PRICE.ID, CHAMGAGYEOK_PRICE.ID)
                .execute();
    }

    public int countPrices(long fetchId) {
        return dslContext.fetchCount(CHAMGAGYEOK_PRICE, CHAMGAGYEOK_PRICE.SOURCE_FETCH_ID.eq(fetchId));
    }

    private static ChamgagyeokPriceRecord toRecord(long fetchId, StorePrice price) {
        ChamgagyeokPriceRecord record = new ChamgagyeokPriceRecord();
        record.setSourceFetchId(fetchId);
        record.setSurveyDate(price.surveyDate());
        record.setGoodId(price.goodId());
        record.setEntpId(price.entpId());
        record.setPrice(price.price());
        record.setDiscounted(price.discounted());
        record.setPlusOne(price.plusOne());
        record.setDiscountStart(price.discountStart());
        record.setDiscountEnd(price.discountEnd());
        record.setInputAt(toUtc(price.inputAt()));
        return record;
    }

    private static LocalDateTime toUtc(Instant instant) {
        if (instant == null) {
            return null;
        }
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    public record ChamgagyeokProduct(
            long goodId, String name, String subClassCode, BigDecimal amount, String amountUnit, String makerCode) {}

    public record ChamgagyeokStore(
            long entpId, String name, String storeType, String address, String sidoCode, String areaCode) {}

    public record StorePrice(
            LocalDate surveyDate,
            long goodId,
            long entpId,
            int price,
            boolean discounted,
            boolean plusOne,
            LocalDate discountStart,
            LocalDate discountEnd,
            Instant inputAt) {}
}

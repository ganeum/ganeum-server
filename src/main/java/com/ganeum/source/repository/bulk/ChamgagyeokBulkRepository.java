package com.ganeum.source.repository.bulk;

import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_GOOD;
import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_STORE;

import com.ganeum.global.jooq.tables.records.ChamgagyeokGoodRecord;
import com.ganeum.global.jooq.tables.records.ChamgagyeokStoreRecord;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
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

    public record ChamgagyeokProduct(
            long goodId, String name, String subClassCode, BigDecimal amount, String amountUnit, String makerCode) {}

    public record ChamgagyeokStore(
            long entpId, String name, String storeType, String address, String sidoCode, String areaCode) {}
}

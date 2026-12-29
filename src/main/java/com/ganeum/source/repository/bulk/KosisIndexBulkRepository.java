package com.ganeum.source.repository.bulk;

import static com.ganeum.global.jooq.Tables.KOSIS_INDEX;

import com.ganeum.global.jooq.tables.records.KosisIndexRecord;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class KosisIndexBulkRepository {

    private final DSLContext dslContext;

    public void addIndexes(long fetchId, List<KosisIndex> indexes) {
        dslContext
                .insertInto(KOSIS_INDEX)
                .set(indexes.stream().map(index -> toRecord(fetchId, index)).toList())
                .onDuplicateKeyUpdate()
                .set(KOSIS_INDEX.ID, KOSIS_INDEX.ID)
                .execute();
    }

    public int countIndexes(long fetchId) {
        return dslContext.fetchCount(KOSIS_INDEX, KOSIS_INDEX.SOURCE_FETCH_ID.eq(fetchId));
    }

    private static KosisIndexRecord toRecord(long fetchId, KosisIndex index) {
        KosisIndexRecord record = new KosisIndexRecord();
        record.setSourceFetchId(fetchId);
        record.setTableId(index.tableId());
        record.setItemCode(index.itemCode());
        record.setItemName(index.itemName());
        record.setRegionCode(index.regionCode());
        record.setMonth(index.month());
        record.setValue(index.value());
        return record;
    }

    public record KosisIndex(
            String tableId, String itemCode, String itemName, String regionCode, LocalDate month, BigDecimal value) {}
}

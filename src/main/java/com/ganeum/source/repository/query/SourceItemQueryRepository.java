package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;

import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Records;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class SourceItemQueryRepository {

    private final DSLContext dslContext;

    public Map<String, List<SourceItem>> findItemsByChamgagyeokCode() {
        return dslContext
                .select(ITEM_SOURCE_CODE.CODE, ITEM.ID, ITEM.COMPARE_UNIT)
                .from(ITEM_SOURCE_CODE)
                .join(ITEM)
                .on(ITEM.ID.eq(ITEM_SOURCE_CODE.ITEM_ID))
                .where(ITEM_SOURCE_CODE.SOURCE.eq("CHAMGAGYEOK"), ITEM.RETIRED.isFalse())
                .fetchGroups(
                        ITEM_SOURCE_CODE.CODE,
                        Records.mapping((code, itemId, compareUnit) -> new SourceItem(itemId, compareUnit)));
    }

    public record SourceItem(long id, String compareUnit) {}
}

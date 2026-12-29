package com.ganeum.catalog.repository.query;

import static com.ganeum.global.jooq.Tables.ACCOUNT;
import static com.ganeum.global.jooq.Tables.CATALOG_CHANGE;
import static com.ganeum.global.jooq.Tables.CATEGORY;
import static com.ganeum.global.jooq.Tables.ITEM;

import com.ganeum.catalog.dto.CatalogChangeListResponse.Admin;
import com.ganeum.catalog.dto.CatalogChangeListResponse.Change;
import com.ganeum.catalog.entity.CatalogTargetType;
import java.time.ZoneOffset;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Converter;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.JSON;
import org.jooq.Records;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CatalogChangeQueryRepository {

    // 별칭과 원천 코드의 기록에는 품목 번호가 저장된 값 안에만 있다.
    private static final Field<Long> CHANGED_ITEM_ID = DSL.when(
                    CATALOG_CHANGE.TARGET_TYPE.eq(CatalogTargetType.ITEM.name()), CATALOG_CHANGE.TARGET_ID)
            .otherwise(DSL.jsonValue(DSL.coalesce(CATALOG_CHANGE.AFTER_VALUE, CATALOG_CHANGE.BEFORE_VALUE), "$.itemId")
                    .cast(SQLDataType.BIGINT));

    private final DSLContext dslContext;

    public List<Change> findPage(CatalogTargetType targetType, Long itemId, long beforeId, int limit) {
        return dslContext
                .select(
                        CATALOG_CHANGE.ID,
                        CATALOG_CHANGE.VERSION,
                        DSL.row(CATALOG_CHANGE.ACCOUNT_ID, ACCOUNT.NICKNAME).mapping(Admin::new),
                        CATALOG_CHANGE.TARGET_TYPE,
                        CATALOG_CHANGE.TARGET_ID,
                        CHANGED_ITEM_ID,
                        DSL.coalesce(ITEM.DISPLAY_NAME, CATEGORY.NAME),
                        CATALOG_CHANGE.ACTION,
                        rawJson(CATALOG_CHANGE.BEFORE_VALUE),
                        rawJson(CATALOG_CHANGE.AFTER_VALUE),
                        CATALOG_CHANGE.CREATED_AT.convertFrom(createdAt -> createdAt.toInstant(ZoneOffset.UTC)))
                .from(CATALOG_CHANGE)
                .leftJoin(ACCOUNT)
                .on(ACCOUNT.ID.eq(CATALOG_CHANGE.ACCOUNT_ID))
                .leftJoin(ITEM)
                .on(ITEM.ID.eq(CHANGED_ITEM_ID))
                .leftJoin(CATEGORY)
                .on(
                        CATALOG_CHANGE.TARGET_TYPE.eq(CatalogTargetType.CATEGORY.name()),
                        CATEGORY.ID.eq(CATALOG_CHANGE.TARGET_ID))
                .where(olderThan(beforeId), hasTargetType(targetType), changesItem(itemId))
                .orderBy(CATALOG_CHANGE.ID.desc())
                .limit(limit)
                .fetch(Records.mapping(Change::new));
    }

    private static Field<String> rawJson(Field<JSON> storedValue) {
        return storedValue.convert(Converter.fromNullable(JSON.class, String.class, JSON::data));
    }

    private static Condition olderThan(long beforeId) {
        if (beforeId == 0) {
            return DSL.noCondition();
        }
        return CATALOG_CHANGE.ID.lt(beforeId);
    }

    private static Condition hasTargetType(CatalogTargetType targetType) {
        if (targetType == null) {
            return DSL.noCondition();
        }
        return CATALOG_CHANGE.TARGET_TYPE.eq(targetType.name());
    }

    private static Condition changesItem(Long itemId) {
        if (itemId == null) {
            return DSL.noCondition();
        }
        return CHANGED_ITEM_ID.eq(itemId);
    }
}

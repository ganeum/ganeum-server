package com.ganeum.source.repository.bulk;

import static com.ganeum.global.jooq.Tables.ONLINE_GROUP;
import static com.ganeum.global.jooq.Tables.ONLINE_LISTING;
import static org.jooq.impl.DSL.selectCount;
import static org.jooq.impl.DSL.when;

import com.ganeum.global.jooq.tables.records.OnlineGroupRecord;
import com.ganeum.global.jooq.tables.records.OnlineListingRecord;
import com.ganeum.source.online.ExcludedReason;
import com.ganeum.source.online.ListingName;
import com.ganeum.source.online.WaitingReason;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
public class OnlineGroupBulkRepository {

    private static final String WAITING = "WAITING";
    private static final String LINKED = "LINKED";
    private static final int ID_BATCH_SIZE = 5000;

    private final DSLContext dslContext;

    @Transactional
    public void saveReadings(List<ListingReading> readings) {
        Map<GroupKey, Long> groupIds = saveGroups(readings);
        List<OnlineListingRecord> records =
                readings.stream().map(reading -> toRecord(reading, groupIds)).toList();
        dslContext.batchUpdate(records).execute();
        updateListingCounts(groupIds.values());
    }

    private Map<GroupKey, Long> saveGroups(List<ListingReading> readings) {
        Map<GroupKey, OnlineGroupRecord> groups = new LinkedHashMap<>();
        readings.stream()
                .filter(reading -> reading.name() != null)
                .forEach(reading -> groups.computeIfAbsent(GroupKey.of(reading), key -> toGroupRecord(reading)));
        if (groups.isEmpty()) {
            return Map.of();
        }
        dslContext
                .insertInto(ONLINE_GROUP)
                .set(groups.values())
                .onDuplicateKeyUpdate()
                .set(ONLINE_GROUP.WAITING_REASON, when(ONLINE_GROUP.STATUS.ne(WAITING), ONLINE_GROUP.WAITING_REASON))
                .execute();
        Map<GroupKey, Long> groupIds = new HashMap<>();
        dslContext
                .selectFrom(ONLINE_GROUP)
                .where(ONLINE_GROUP.ITEM_ID.in(groups.keySet().stream()
                        .map(GroupKey::itemId)
                        .distinct()
                        .toList()))
                .and(ONLINE_GROUP.CLEAN_NAME.in(groups.keySet().stream()
                        .map(GroupKey::cleanName)
                        .distinct()
                        .toList()))
                .forEach(group -> {
                    GroupKey key = new GroupKey(
                            group.getItemId(),
                            group.getCleanName(),
                            group.getAmount().stripTrailingZeros(),
                            group.getUnit());
                    if (groups.containsKey(key)) {
                        groupIds.put(key, group.getId());
                    }
                });
        return groupIds;
    }

    private void updateListingCounts(Collection<Long> groupIds) {
        dslContext
                .update(ONLINE_GROUP)
                .set(
                        ONLINE_GROUP.LISTING_COUNT,
                        selectCount()
                                .from(ONLINE_LISTING)
                                .where(ONLINE_LISTING.GROUP_ID.eq(ONLINE_GROUP.ID))
                                .and(ONLINE_LISTING.EXCLUDED_REASON.isNull())
                                .asField()
                                .coerce(ONLINE_GROUP.LISTING_COUNT))
                .where(ONLINE_GROUP.ID.in(groupIds))
                .execute();
    }

    public void recheckWaitingGroups(Collection<Long> itemIds) {
        dslContext
                .update(ONLINE_GROUP)
                .setNull(ONLINE_GROUP.WAITING_REASON)
                .where(ONLINE_GROUP.STATUS.eq(WAITING), ONLINE_GROUP.ITEM_ID.in(itemIds))
                .execute();
    }

    public void markWaiting(WaitingReason reason, List<Long> groupIds) {
        forEachBatch(
                groupIds,
                batch -> dslContext
                        .update(ONLINE_GROUP)
                        .set(ONLINE_GROUP.WAITING_REASON, reason.name())
                        .where(ONLINE_GROUP.ID.in(batch))
                        .execute());
    }

    public void markLinked(List<Long> groupIds) {
        forEachBatch(
                groupIds,
                batch -> dslContext
                        .update(ONLINE_GROUP)
                        .set(ONLINE_GROUP.STATUS, LINKED)
                        .where(ONLINE_GROUP.ID.in(batch))
                        .execute());
    }

    private static void forEachBatch(List<Long> ids, Consumer<List<Long>> consumer) {
        for (int start = 0; start < ids.size(); start += ID_BATCH_SIZE) {
            consumer.accept(ids.subList(start, Math.min(start + ID_BATCH_SIZE, ids.size())));
        }
    }

    private static OnlineGroupRecord toGroupRecord(ListingReading reading) {
        OnlineGroupRecord record = new OnlineGroupRecord();
        record.setItemId(reading.itemId());
        record.setCleanName(reading.name().cleanName());
        record.setName(reading.name().displayName());
        record.setAmount(reading.name().amount());
        record.setUnit(reading.name().unit().name());
        record.setStatus(WAITING);
        return record;
    }

    private static OnlineListingRecord toRecord(ListingReading reading, Map<GroupKey, Long> groupIds) {
        OnlineListingRecord record = new OnlineListingRecord();
        record.setId(reading.listingId());
        record.touched(false);
        if (reading.name() == null) {
            record.setExcludedReason(reading.excludedReason().name());
            return record;
        }
        record.setParsedAmount(reading.name().amount());
        record.setParsedUnit(reading.name().unit().name());
        record.setParsedPack(reading.name().packCount());
        record.setGroupId(groupIds.get(GroupKey.of(reading)));
        return record;
    }

    public record ListingReading(long listingId, Long itemId, ListingName name, ExcludedReason excludedReason) {

        public static ListingReading of(long listingId, long itemId, ListingName name) {
            return new ListingReading(listingId, itemId, name, null);
        }

        public static ListingReading excluded(long listingId, ExcludedReason reason) {
            return new ListingReading(listingId, null, null, reason);
        }
    }

    private record GroupKey(long itemId, String cleanName, BigDecimal amount, String unit) {

        static GroupKey of(ListingReading reading) {
            ListingName name = reading.name();
            return new GroupKey(
                    reading.itemId(),
                    name.cleanName(),
                    name.amount().stripTrailingZeros(),
                    name.unit().name());
        }
    }
}

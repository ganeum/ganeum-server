package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.SOURCE_FETCH;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.jsonGetAttributeAsText;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.notExists;
import static org.jooq.impl.DSL.selectOne;

import com.ganeum.global.jooq.tables.SourceFetch;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.entity.FetchStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.JSON;
import org.jooq.Record10;
import org.jooq.Records;
import org.jooq.SelectJoinStep;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class SourceFetchQueryRepository {

    private final DSLContext dslContext;

    public List<FetchAttempt> findAttempts(FetchSource source) {
        Field<String> firstDate = jsonGetAttributeAsText(SOURCE_FETCH.PARAMS, "from");
        Field<String> lastDate = jsonGetAttributeAsText(SOURCE_FETCH.PARAMS, "to");
        return dslContext
                .select(
                        firstDate,
                        lastDate,
                        SOURCE_FETCH.STATUS,
                        SOURCE_FETCH.STARTED_AT,
                        SOURCE_FETCH.ROW_COUNT,
                        SOURCE_FETCH.SKIPPED_COUNT)
                .from(SOURCE_FETCH)
                .where(SOURCE_FETCH.SOURCE.eq(source.name()))
                .and(lastDate.isNotNull())
                .fetch(attempt -> new FetchAttempt(
                        LocalDate.parse(attempt.value1()),
                        LocalDate.parse(attempt.value2()),
                        attempt.value4().toInstant(ZoneOffset.UTC),
                        attempt.value3().equals(FetchStatus.SUCCEEDED.name()),
                        attempt.value5() + attempt.value6() > 0));
    }

    public List<SourceFetchDetails> findPage(FetchSource source, FetchStatus status, long beforeId, int limit) {
        return selectDetails()
                .where(hasSource(source), hasStatus(status), olderThan(beforeId))
                .orderBy(SOURCE_FETCH.ID.desc())
                .limit(limit)
                .fetch(Records.mapping(SourceFetchDetails::new));
    }

    public Optional<SourceFetchDetails> findDetails(long fetchId) {
        return selectDetails()
                .where(SOURCE_FETCH.ID.eq(fetchId))
                .fetchOptional(Records.mapping(SourceFetchDetails::new));
    }

    private SelectJoinStep<Record10<Long, String, JSON, String, Integer, Integer, String, Instant, Instant, Boolean>>
            selectDetails() {
        return dslContext
                .select(
                        SOURCE_FETCH.ID,
                        SOURCE_FETCH.SOURCE,
                        SOURCE_FETCH.PARAMS,
                        SOURCE_FETCH.STATUS,
                        SOURCE_FETCH.ROW_COUNT,
                        SOURCE_FETCH.SKIPPED_COUNT,
                        SOURCE_FETCH.ERROR,
                        SOURCE_FETCH.STARTED_AT.convertFrom(SourceFetchQueryRepository::toInstant),
                        SOURCE_FETCH.FINISHED_AT.convertFrom(SourceFetchQueryRepository::toInstant),
                        field(isRetryable()))
                .from(SOURCE_FETCH);
    }

    private static Instant toInstant(LocalDateTime utcDateTime) {
        if (utcDateTime == null) {
            return null;
        }
        return utcDateTime.toInstant(ZoneOffset.UTC);
    }

    // CSV는 서버에 파일이 남아 있지 않아서 관리자가 다시 올려야 한다.
    private static Condition isRetryable() {
        SourceFetch laterFetch = SOURCE_FETCH.as("later_fetch");
        return SOURCE_FETCH
                .STATUS
                .eq(FetchStatus.FAILED.name())
                .and(SOURCE_FETCH.SOURCE.ne(FetchSource.CHAMGAGYEOK_CSV.name()))
                .and(notExists(selectOne()
                        .from(laterFetch)
                        .where(laterFetch.SOURCE.eq(SOURCE_FETCH.SOURCE), laterFetch.ID.gt(SOURCE_FETCH.ID))));
    }

    private static Condition hasSource(FetchSource source) {
        if (source == null) {
            return noCondition();
        }
        return SOURCE_FETCH.SOURCE.eq(source.name());
    }

    private static Condition hasStatus(FetchStatus status) {
        if (status == null) {
            return noCondition();
        }
        return SOURCE_FETCH.STATUS.eq(status.name());
    }

    private static Condition olderThan(long beforeId) {
        if (beforeId == 0) {
            return noCondition();
        }
        return SOURCE_FETCH.ID.lt(beforeId);
    }

    public record SourceFetchDetails(
            long id,
            String source,
            JSON params,
            String status,
            int rowCount,
            int skippedCount,
            String error,
            Instant startedAt,
            Instant finishedAt,
            boolean retryable) {}

    public record FetchAttempt(
            LocalDate firstDate, LocalDate lastDate, Instant startedAt, boolean succeeded, boolean received) {}
}

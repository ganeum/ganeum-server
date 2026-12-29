package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.SOURCE_FETCH;
import static org.jooq.impl.DSL.jsonGetAttributeAsText;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.entity.FetchStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class SourceFetchQueryRepository {

    private final DSLContext dslContext;

    public List<FetchAttempt> findAttempts(FetchSource source) {
        Field<String> lastDate = jsonGetAttributeAsText(SOURCE_FETCH.PARAMS, "to");
        return dslContext
                .select(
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
                        attempt.value3().toInstant(ZoneOffset.UTC),
                        attempt.value2().equals(FetchStatus.SUCCEEDED.name()),
                        attempt.value4() + attempt.value5() > 0));
    }

    public record FetchAttempt(LocalDate lastDate, Instant startedAt, boolean succeeded, boolean received) {}
}

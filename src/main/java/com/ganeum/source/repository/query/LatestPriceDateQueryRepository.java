package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_PRICE;
import static com.ganeum.global.jooq.Tables.KAMIS_PRICE;
import static com.ganeum.global.jooq.Tables.KOSIS_INDEX;
import static org.jooq.impl.DSL.max;

import com.ganeum.source.entity.FetchSource;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Record1;
import org.jooq.TableField;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class LatestPriceDateQueryRepository {

    private final DSLContext dslContext;
    private final SourceFetchQueryRepository sourceFetchQueryRepository;

    public Optional<LocalDate> find(FetchSource source) {
        return switch (source) {
            case KAMIS_RETAIL -> findMax(KAMIS_PRICE.SURVEY_DATE);
            case CHAMGAGYEOK_PRICE, CHAMGAGYEOK_CSV -> findMax(CHAMGAGYEOK_PRICE.SURVEY_DATE);
            case KOSIS_INDEX -> findMax(KOSIS_INDEX.MONTH);
            case ONLINE_PRICE -> findOnline();
            case CHAMGAGYEOK_GOOD, CHAMGAGYEOK_STORE -> Optional.empty();
        };
    }

    // online_price에는 날짜로 시작하는 인덱스가 없어서 수집 기록에서 찾는다.
    private Optional<LocalDate> findOnline() {
        return sourceFetchQueryRepository.findAttempts(FetchSource.ONLINE_PRICE).stream()
                .filter(attempt -> attempt.succeeded() && attempt.received())
                .map(SourceFetchQueryRepository.FetchAttempt::lastDate)
                .max(Comparator.naturalOrder());
    }

    private Optional<LocalDate> findMax(TableField<?, LocalDate> date) {
        return dslContext.select(max(date)).from(date.getTable()).fetchOptional(Record1::value1);
    }
}

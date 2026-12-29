package com.ganeum.source.service.kosis;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.repository.bulk.KosisIndexBulkRepository;
import com.ganeum.source.repository.bulk.KosisIndexBulkRepository.KosisIndex;
import com.ganeum.source.repository.query.KosisIndexQueryRepository;
import com.ganeum.source.repository.query.SourceFetchQueryRepository.FetchAttempt;
import com.ganeum.source.service.FetchParams;
import com.ganeum.source.service.FetchProgress;
import com.ganeum.source.service.SourceCollector;
import com.ganeum.source.service.api.SourceRecord;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
class KosisIndexCollector implements SourceCollector {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyyMM");
    private static final int REQUESTED_MONTHS = 24;

    private final KosisClient kosisClient;
    private final KosisIndexBulkRepository kosisIndexBulkRepository;
    private final KosisIndexQueryRepository kosisIndexQueryRepository;

    @Override
    public FetchSource source() {
        return FetchSource.KOSIS_INDEX;
    }

    // 지난달 지수가 나오는 날이 정해져 있지 않아서 들어올 때까지 날마다 물어본다.
    @Override
    public List<FetchParams> findDue(LocalDate today, List<FetchAttempt> attempts) {
        YearMonth expectedMonth = YearMonth.from(today).minusMonths(1);
        YearMonth latestMonth = kosisIndexQueryRepository
                .findLatestMonth(kosisClient.tableId())
                .map(YearMonth::from)
                .orElse(YearMonth.of(1, 1));
        if (!latestMonth.isBefore(expectedMonth)) {
            return List.of();
        }
        // 한 번에 4만 건까지 받을 수 있어서 늘 2년치를 받아 빠진 달까지 채운다.
        return List.of(FetchParams.ofDates(
                expectedMonth.minusMonths(REQUESTED_MONTHS - 1).atDay(1), expectedMonth.atDay(1)));
    }

    @Override
    public void collect(FetchParams params, FetchProgress progress) {
        List<KosisIndex> indexes =
                kosisClient.getIndexes(YearMonth.from(params.from()), YearMonth.from(params.to())).stream()
                        .map(KosisIndexCollector::toIndex)
                        .toList();
        kosisIndexBulkRepository.addIndexes(progress.getFetchId(), indexes);
        progress.addReceived(indexes.size());
        progress.setSavedCount(kosisIndexBulkRepository.countIndexes(progress.getFetchId()));
        warnChangedCodes();
    }

    // 통계표가 바뀌면 같은 코드가 다른 품목을 뜻할 수 있어서 이름도 비교한다.
    private void warnChangedCodes() {
        List<String> changedCodes = kosisIndexQueryRepository.findCodesWithoutSameName(kosisClient.tableId());
        if (!changedCodes.isEmpty()) {
            log.error("KOSIS 품목 코드가 가리키는 품목이 카탈로그와 다르다. 관리자 화면에서 코드를 고쳐야 한다: {}", changedCodes);
        }
    }

    private static KosisIndex toIndex(SourceRecord record) {
        YearMonth month = YearMonth.parse(record.required("PRD_DE"), MONTH);
        LocalDate firstDay = month.atDay(1);
        return new KosisIndex(
                record.required("TBL_ID"),
                record.required("C2"),
                record.required("C2_NM"),
                record.required("C1"),
                firstDay,
                new BigDecimal(record.required("DT")));
    }
}

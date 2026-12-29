package com.ganeum.source.service.kosis;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.repository.bulk.KosisIndexBulkRepository;
import com.ganeum.source.repository.bulk.KosisIndexBulkRepository.KosisIndex;
import com.ganeum.source.repository.query.KosisIndexQueryRepository;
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

    private final KosisClient kosisClient;
    private final KosisIndexBulkRepository kosisIndexBulkRepository;
    private final KosisIndexQueryRepository kosisIndexQueryRepository;

    @Override
    public FetchSource source() {
        return FetchSource.KOSIS_INDEX;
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
        warnChangedCodes(indexes.getFirst().tableId());
    }

    // 통계표가 바뀌면 같은 코드가 다른 품목을 뜻할 수 있어서 이름도 비교한다.
    private void warnChangedCodes(String tableId) {
        List<String> changedCodes = kosisIndexQueryRepository.findCodesWithoutSameName(tableId);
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

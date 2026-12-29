package com.ganeum.source.service.chamgagyeok;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository.StorePrice;
import com.ganeum.source.repository.query.ChamgagyeokQueryRepository;
import com.ganeum.source.repository.query.SourceFetchQueryRepository.FetchAttempt;
import com.ganeum.source.service.FetchParams;
import com.ganeum.source.service.FetchProgress;
import com.ganeum.source.service.SourceCollector;
import com.ganeum.source.service.SourceException;
import com.ganeum.source.service.api.SourceRecord;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class ChamgagyeokPriceCollector implements SourceCollector {

    // 조사하지 않은 날이면 나머지 약 600번을 부르지 않으려고 앞의 상품 몇 개로 먼저 확인한다.
    static final int PROBE_PRODUCT_COUNT = 20;

    private static final int CANDIDATE_WEEKS = 5;
    private static final int REFRESH_DAYS = 7;
    private static final String YES = "Y";
    private static final ZoneId SOURCE_ZONE = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter INPUT_AT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ChamgagyeokClient chamgagyeokClient;
    private final ChamgagyeokQueryRepository chamgagyeokQueryRepository;
    private final ChamgagyeokBulkRepository chamgagyeokBulkRepository;

    @Override
    public FetchSource source() {
        return FetchSource.CHAMGAGYEOK_PRICE;
    }

    // 조사 간격이 일정하지 않고 값도 몇 주에 걸쳐 올라와서, 지난 금요일을 차례로 물어보고 일주일마다 다시 받는다.
    @Override
    public List<FetchParams> findDue(LocalDate today, List<FetchAttempt> attempts) {
        Map<LocalDate, Instant> lastTriedAt = attempts.stream()
                .collect(Collectors.toMap(
                        FetchAttempt::lastDate,
                        FetchAttempt::startedAt,
                        BinaryOperator.maxBy(Comparator.naturalOrder())));
        Set<LocalDate> receivedRecently = attempts.stream()
                .filter(FetchAttempt::succeeded)
                .filter(attempt -> attempt.startedAt().isAfter(startOf(today.minusDays(REFRESH_DAYS - 1))))
                .map(FetchAttempt::lastDate)
                .collect(Collectors.toSet());
        LocalDate lastFriday = today.with(TemporalAdjusters.previous(DayOfWeek.FRIDAY));
        return Stream.iterate(lastFriday, friday -> friday.minusWeeks(1))
                .limit(CANDIDATE_WEEKS)
                .filter(friday -> !receivedRecently.contains(friday))
                .min(Comparator.comparing(friday -> lastTriedAt.getOrDefault(friday, Instant.EPOCH)))
                .map(friday -> List.of(FetchParams.ofDates(friday, friday)))
                .orElse(List.of());
    }

    private static Instant startOf(LocalDate date) {
        return date.atStartOfDay(SOURCE_ZONE).toInstant();
    }

    @Override
    public void collect(FetchParams params, FetchProgress progress) {
        List<Long> goodIds = chamgagyeokQueryRepository.findGoodIds();
        if (goodIds.isEmpty()) {
            throw new SourceException("참가격 상품 정보를 먼저 받아야 해요");
        }
        try {
            for (int index = 0; index < goodIds.size(); index++) {
                if (index == PROBE_PRODUCT_COUNT && progress.getReceivedCount() == 0) {
                    return;
                }
                collectPrices(params.to(), goodIds.get(index), progress);
            }
        } finally {
            progress.setSavedCount(chamgagyeokBulkRepository.countPrices(progress.getFetchId()));
        }
    }

    private void collectPrices(LocalDate surveyDate, long goodId, FetchProgress progress) {
        List<StorePrice> prices = chamgagyeokClient.getPrices(surveyDate, goodId).stream()
                .map(ChamgagyeokPriceCollector::toPrice)
                .toList();
        if (!prices.isEmpty()) {
            chamgagyeokBulkRepository.addPrices(progress.getFetchId(), prices);
            progress.addReceived(prices.size());
        }
    }

    private static StorePrice toPrice(SourceRecord record) {
        return new StorePrice(
                date(record.required("goodInspectDay")),
                record.requiredLong("goodId"),
                record.requiredLong("entpId"),
                Math.toIntExact(record.requiredLong("goodPrice")),
                YES.equals(record.optional("goodDcYn")),
                YES.equals(record.optional("plusoneYn")),
                date(record.optional("goodDcStartDay")),
                date(record.optional("goodDcEndDay")),
                inputAt(record.optional("inputDttm")));
    }

    private static LocalDate date(String value) {
        if (value == null) {
            return null;
        }
        return LocalDate.parse(value, DateTimeFormatter.BASIC_ISO_DATE);
    }

    private static Instant inputAt(String value) {
        if (value == null) {
            return null;
        }
        return LocalDateTime.parse(value, INPUT_AT).atZone(SOURCE_ZONE).toInstant();
    }
}

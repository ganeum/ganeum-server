package com.ganeum.source.service.kamis;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.repository.bulk.KamisPriceBulkRepository;
import com.ganeum.source.repository.bulk.KamisPriceBulkRepository.KamisPrice;
import com.ganeum.source.repository.bulk.KamisPriceBulkRepository.KamisPriceKey;
import com.ganeum.source.repository.query.SourceFetchQueryRepository.FetchAttempt;
import com.ganeum.source.service.FetchParams;
import com.ganeum.source.service.FetchProgress;
import com.ganeum.source.service.SourceCollector;
import com.ganeum.source.service.SourceException;
import com.ganeum.source.service.api.SourceRecord;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
class KamisPriceCollector implements SourceCollector {

    // 끝에 UTC를 뜻하는 Z가 붙어 있지만 실제로는 한국 시각이다.
    private static final DateTimeFormatter REGISTERED_AT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'");
    private static final ZoneId SOURCE_ZONE = ZoneId.of("Asia/Seoul");

    private static final int REFRESH_DAYS = 14;
    // 나눠서 받으면 도중에 실패해도 받은 달부터 이어진다.
    private static final int MAX_DAYS = 31;
    private static final int MAX_READS = 3;

    private final KamisClient kamisClient;
    private final KamisPriceBulkRepository kamisPriceBulkRepository;

    @Override
    public FetchSource source() {
        return FetchSource.KAMIS_RETAIL;
    }

    // 며칠 늦게 등록되는 값이 있어서 이미 받은 날도 2주 동안은 다시 받는다.
    // 옛 기간을 계속 받지 못해도 지금 가격은 받아야 하므로 최근 2주를 맨 앞에 둔다.
    @Override
    public List<FetchParams> findDue(LocalDate today, List<FetchAttempt> attempts) {
        LocalDate yesterday = today.minusDays(1);
        LocalDate refreshFrom = yesterday.minusDays(REFRESH_DAYS - 1);
        List<FetchParams> dueParams = new ArrayList<>();
        dueParams.add(FetchParams.ofDates(refreshFrom, yesterday));
        dueParams.addAll(findMissingPeriods(yesterday.minusYears(1), refreshFrom.minusDays(1), attempts));
        return dueParams;
    }

    private static List<FetchParams> findMissingPeriods(LocalDate from, LocalDate to, List<FetchAttempt> attempts) {
        Set<LocalDate> receivedDates = attempts.stream()
                .filter(FetchAttempt::succeeded)
                .flatMap(attempt ->
                        attempt.firstDate().datesUntil(attempt.lastDate().plusDays(1)))
                .collect(Collectors.toSet());
        List<FetchParams> missingPeriods = new ArrayList<>();
        LocalDate date = from;
        while (!date.isAfter(to)) {
            if (receivedDates.contains(date)) {
                date = date.plusDays(1);
            } else {
                LocalDate lastMissingDate = findLastMissingDate(date, to, receivedDates);
                missingPeriods.add(FetchParams.ofDates(date, lastMissingDate));
                date = lastMissingDate.plusDays(1);
            }
        }
        return missingPeriods;
    }

    private static LocalDate findLastMissingDate(LocalDate from, LocalDate to, Set<LocalDate> receivedDates) {
        LocalDate limit = earlier(from.plusDays(MAX_DAYS - 1), to);
        LocalDate lastMissingDate = from;
        while (lastMissingDate.isBefore(limit) && !receivedDates.contains(lastMissingDate.plusDays(1))) {
            lastMissingDate = lastMissingDate.plusDays(1);
        }
        return lastMissingDate;
    }

    private static LocalDate earlier(LocalDate first, LocalDate second) {
        if (first.isBefore(second)) {
            return first;
        }
        return second;
    }

    // 쪽을 넘기는 사이에 출처의 순서가 바뀌면, 건수는 맞는데 같은 행이 두 번 오고 다른 행이 빠진다.
    // 빠지는 행이 받을 때마다 달라서, 이번에 받은 행만 세면 전에 받은 것과 합쳐 다 채우고도 실패로 남는다.
    @Override
    public void collect(FetchParams params, FetchProgress progress) {
        Set<KamisPriceKey> receivedKeys = new HashSet<>();
        int totalCount = 0;
        int storedCount = 0;
        try {
            for (int readCount = 1; readCount <= MAX_READS; readCount++) {
                totalCount = readPrices(params, progress.getFetchId(), receivedKeys);
                storedCount = kamisPriceBulkRepository.countPrices(params.from(), params.to());
                if (storedCount >= totalCount) {
                    return;
                }
                log.warn("KAMIS가 같은 행을 두 번 보내 빠진 행이 있다: {}, 전체 {}건, 저장된 행 {}건", params, totalCount, storedCount);
            }
            throw new SourceException("%d번 받았지만 %d건 가운데 %d건만 저장됐어요".formatted(MAX_READS, totalCount, storedCount));
        } finally {
            progress.addReceived(receivedKeys.size());
            progress.setSavedCount(kamisPriceBulkRepository.countPrices(progress.getFetchId()));
        }
    }

    private int readPrices(FetchParams params, long fetchId, Set<KamisPriceKey> receivedKeys) {
        return kamisClient.readPrices(params.from(), params.to(), records -> {
            List<KamisPrice> prices =
                    records.stream().map(KamisPriceCollector::toPrice).toList();
            prices.stream().map(KamisPrice::key).forEach(receivedKeys::add);
            kamisPriceBulkRepository.addPrices(fetchId, prices);
        });
    }

    private static KamisPrice toPrice(SourceRecord record) {
        return new KamisPrice(
                LocalDate.parse(record.required("exmn_ymd"), DateTimeFormatter.BASIC_ISO_DATE),
                record.required("ctgry_cd"),
                record.required("item_cd"),
                record.required("item_nm"),
                record.required("vrty_cd"),
                record.required("vrty_nm"),
                record.required("grd_cd"),
                record.required("grd_nm"),
                record.required("sgg_cd"),
                record.required("sgg_nm"),
                Objects.requireNonNullElse(record.optional("mrkt_cd"), ""),
                Objects.requireNonNullElse(record.optional("mrkt_nm"), ""),
                new BigDecimal(record.required("unit_sz")),
                record.required("unit"),
                Math.toIntExact(record.requiredLong("exmn_dd_prc")),
                convertedPrice(record),
                registeredAt(record.optional("orgnl_reg_dt")));
    }

    private static Integer convertedPrice(SourceRecord record) {
        if (record.optional("exmn_dd_cnvs_prc") == null) {
            return null;
        }
        return Math.toIntExact(record.requiredLong("exmn_dd_cnvs_prc"));
    }

    private static Instant registeredAt(String value) {
        if (value == null) {
            return null;
        }
        return LocalDateTime.parse(value, REGISTERED_AT).atZone(SOURCE_ZONE).toInstant();
    }
}

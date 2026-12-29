package com.ganeum.source.service.kamis;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.repository.bulk.KamisPriceBulkRepository;
import com.ganeum.source.repository.bulk.KamisPriceBulkRepository.KamisPrice;
import com.ganeum.source.repository.query.SourceFetchQueryRepository.FetchAttempt;
import com.ganeum.source.service.FetchParams;
import com.ganeum.source.service.FetchProgress;
import com.ganeum.source.service.SourceCollector;
import com.ganeum.source.service.api.SourceRecord;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class KamisPriceCollector implements SourceCollector {

    // 끝에 UTC를 뜻하는 Z가 붙어 있지만 실제로는 한국 시각이다.
    private static final DateTimeFormatter REGISTERED_AT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'");
    private static final ZoneId SOURCE_ZONE = ZoneId.of("Asia/Seoul");

    private static final int REFRESH_DAYS = 14;
    // 나눠서 받으면 도중에 실패해도 받은 달부터 이어진다.
    private static final int MAX_DAYS = 31;

    private final KamisClient kamisClient;
    private final KamisPriceBulkRepository kamisPriceBulkRepository;

    @Override
    public FetchSource source() {
        return FetchSource.KAMIS_RETAIL;
    }

    // 며칠 늦게 등록되는 값이 있어서 이미 받은 날도 2주 동안은 다시 받는다.
    @Override
    public List<FetchParams> findDue(LocalDate today, List<FetchAttempt> attempts) {
        LocalDate yesterday = today.minusDays(1);
        LocalDate from = attempts.stream()
                .filter(FetchAttempt::succeeded)
                .map(FetchAttempt::lastDate)
                .max(Comparator.naturalOrder())
                .map(lastDate -> earlier(lastDate.plusDays(1), yesterday.minusDays(REFRESH_DAYS - 1)))
                .orElse(yesterday.minusYears(1));
        List<FetchParams> dueParams = new ArrayList<>();
        while (!from.isAfter(yesterday)) {
            LocalDate to = earlier(from.plusDays(MAX_DAYS - 1), yesterday);
            dueParams.add(FetchParams.ofDates(from, to));
            from = to.plusDays(1);
        }
        return dueParams;
    }

    private static LocalDate earlier(LocalDate first, LocalDate second) {
        if (first.isBefore(second)) {
            return first;
        }
        return second;
    }

    @Override
    public void collect(FetchParams params, FetchProgress progress) {
        try {
            kamisClient.readPrices(params.from(), params.to(), records -> {
                kamisPriceBulkRepository.addPrices(
                        progress.getFetchId(),
                        records.stream().map(KamisPriceCollector::toPrice).toList());
                progress.addReceived(records.size());
            });
        } finally {
            progress.setSavedCount(kamisPriceBulkRepository.countPrices(progress.getFetchId()));
        }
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

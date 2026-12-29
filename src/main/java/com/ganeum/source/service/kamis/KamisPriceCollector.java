package com.ganeum.source.service.kamis;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.repository.bulk.KamisPriceBulkRepository;
import com.ganeum.source.repository.bulk.KamisPriceBulkRepository.KamisPrice;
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
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class KamisPriceCollector implements SourceCollector {

    // 끝에 UTC를 뜻하는 Z가 붙어 있지만 실제로는 한국 시각이다.
    private static final DateTimeFormatter REGISTERED_AT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'");
    private static final ZoneId SOURCE_ZONE = ZoneId.of("Asia/Seoul");

    private final KamisClient kamisClient;
    private final KamisPriceBulkRepository kamisPriceBulkRepository;

    @Override
    public FetchSource source() {
        return FetchSource.KAMIS_RETAIL;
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

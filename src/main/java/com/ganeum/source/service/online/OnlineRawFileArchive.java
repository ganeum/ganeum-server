package com.ganeum.source.service.online;

import com.ganeum.source.service.rawfile.RawFileStore;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class OnlineRawFileArchive {

    private static final String KEY = "online-price/price_date=%s/fetch_id=%d/prices.csv.gz";
    private static final String DATE_PREFIX = "online-price/price_date=%s/";
    private static final Pattern FETCH_ID = Pattern.compile("^.*/fetch_id=(\\d+)/prices\\.csv\\.gz$");

    private final RawFileStore rawFileStore;

    void save(LocalDate priceDate, long fetchId, Path file) throws IOException {
        rawFileStore.save(KEY.formatted(priceDate, fetchId), file);
    }

    boolean readLatest(LocalDate priceDate, Path target) throws IOException {
        // S3는 이름순으로 돌려줘서 회차 10이 9보다 먼저 나온다.
        Optional<String> latestKey = rawFileStore.findKeys(DATE_PREFIX.formatted(priceDate)).stream()
                .filter(key -> FETCH_ID.matcher(key).find())
                .max(Comparator.comparingLong(OnlineRawFileArchive::fetchIdOf));
        if (latestKey.isEmpty()) {
            return false;
        }
        rawFileStore.read(latestKey.get(), target);
        return true;
    }

    private static long fetchIdOf(String key) {
        return Long.parseLong(FETCH_ID.matcher(key).replaceFirst("$1"));
    }
}

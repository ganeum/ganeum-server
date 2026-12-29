package com.ganeum.source.service.online;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.repository.bulk.OnlinePriceBulkRepository;
import com.ganeum.source.repository.bulk.OnlinePriceBulkRepository.ListingPrice;
import com.ganeum.source.repository.query.SourceFetchQueryRepository.FetchAttempt;
import com.ganeum.source.service.FetchParams;
import com.ganeum.source.service.FetchProgress;
import com.ganeum.source.service.SourceCollector;
import com.ganeum.source.service.SourceException;
import com.ganeum.source.service.online.OnlineClient.OnlineItem;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class OnlinePriceCollector implements SourceCollector {

    private static final int BATCH_SIZE = 2000;
    private static final int PUBLISH_DELAY_DAYS = 11;
    private static final int FIRST_COLLECT_DAYS = 7;
    // 하루치에 약 470번을 부르고 하루 호출 한도는 1만 번이다.
    private static final int MAX_DAYS_PER_RUN = 3;

    private final OnlineClient onlineClient;
    private final OnlineRawFileArchive onlineRawFileArchive;
    private final OnlinePriceBulkRepository onlinePriceBulkRepository;

    @Override
    public FetchSource source() {
        return FetchSource.ONLINE_PRICE;
    }

    @Override
    public List<FetchParams> findDue(LocalDate today, List<FetchAttempt> attempts) {
        LocalDate latestPublished = today.minusDays(PUBLISH_DELAY_DAYS);
        LocalDate firstMissing = attempts.stream()
                .filter(attempt -> attempt.succeeded() && attempt.received())
                .map(FetchAttempt::lastDate)
                .max(Comparator.naturalOrder())
                .map(lastDate -> lastDate.plusDays(1))
                .orElse(latestPublished.minusDays(FIRST_COLLECT_DAYS - 1));
        return Stream.iterate(firstMissing, date -> !date.isAfter(latestPublished), date -> date.plusDays(1))
                .limit(MAX_DAYS_PER_RUN)
                .map(priceDate -> FetchParams.ofDates(priceDate, priceDate))
                .toList();
    }

    @Override
    public void collect(FetchParams params, FetchProgress progress) {
        LocalDate priceDate = params.to();
        try {
            Path rawFile = Files.createTempFile("online-price-", ".csv.gz");
            try {
                if (prepareRawFile(priceDate, rawFile, progress)) {
                    load(priceDate, rawFile, progress);
                }
            } finally {
                Files.deleteIfExists(rawFile);
            }
        } catch (IOException | UncheckedIOException exception) {
            throw new SourceException("원본 파일을 읽거나 쓸 수 없어요", exception);
        }
    }

    // 원본이 있으면 앞의 수집이 MySQL에 넣다가 실패한 것이라 다시 받지 않는다.
    private boolean prepareRawFile(LocalDate priceDate, Path rawFile, FetchProgress progress) throws IOException {
        if (onlineRawFileArchive.readLatest(priceDate, rawFile)) {
            return true;
        }
        if (receive(priceDate, rawFile) == 0) {
            return false;
        }
        onlineRawFileArchive.save(priceDate, progress.getFetchId(), rawFile);
        return true;
    }

    private int receive(LocalDate priceDate, Path rawFile) throws IOException {
        try (OnlineRawFile.Writer writer = OnlineRawFile.create(rawFile, priceDate)) {
            for (OnlineItem item : onlineClient.getItems()) {
                onlineClient.readPrices(
                        item,
                        priceDate,
                        records -> records.forEach(record -> {
                            try {
                                writer.write(item, record);
                            } catch (IOException exception) {
                                throw new UncheckedIOException(exception);
                            }
                        }));
            }
            return writer.writtenCount();
        }
    }

    private void load(LocalDate priceDate, Path rawFile, FetchProgress progress) throws IOException {
        OnlineDailyPrices dailyPrices = new OnlineDailyPrices();
        OnlineRawFile.read(rawFile, price -> {
            progress.addReceived(1);
            if (price.isStorable()) {
                dailyPrices.add(price);
            }
        });
        List<ListingPrice> listingPrices = dailyPrices.sorted();
        int savedCount = 0;
        for (int start = 0; start < listingPrices.size(); start += BATCH_SIZE) {
            List<ListingPrice> batch = listingPrices.subList(start, Math.min(start + BATCH_SIZE, listingPrices.size()));
            savedCount += onlinePriceBulkRepository.addPrices(progress.getFetchId(), priceDate, batch);
            progress.setSavedCount(savedCount);
        }
    }
}

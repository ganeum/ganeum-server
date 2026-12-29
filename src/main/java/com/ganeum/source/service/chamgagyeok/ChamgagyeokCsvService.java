package com.ganeum.source.service.chamgagyeok;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository.StorePrice;
import com.ganeum.source.repository.query.ChamgagyeokQueryRepository;
import com.ganeum.source.service.CollectionService;
import com.ganeum.source.service.FetchParams;
import com.ganeum.source.service.FetchProgress;
import com.ganeum.source.service.SourceException;
import com.ganeum.source.service.chamgagyeok.ChamgagyeokCsvReader.CsvPrice;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ChamgagyeokCsvService {

    private static final int BATCH_SIZE = 1000;

    private final CollectionService collectionService;
    private final ChamgagyeokQueryRepository chamgagyeokQueryRepository;
    private final ChamgagyeokBulkRepository chamgagyeokBulkRepository;

    public long load(String fileName, InputStream content) throws IOException {
        Path csvFile = Files.createTempFile("chamgagyeok-", ".csv");
        try {
            Files.copy(content, csvFile, StandardCopyOption.REPLACE_EXISTING);
            return collectionService.collectInBackground(
                    FetchSource.CHAMGAGYEOK_CSV,
                    FetchParams.ofFile(fileName),
                    progress -> loadAndDelete(csvFile, progress));
        } catch (IOException | RuntimeException exception) {
            Files.deleteIfExists(csvFile);
            throw exception;
        }
    }

    private void loadAndDelete(Path csvFile, FetchProgress progress) {
        try {
            savePrices(csvFile, progress);
        } catch (IOException exception) {
            throw new SourceException("CSV 파일을 읽을 수 없어요", exception);
        } finally {
            progress.setSavedCount(chamgagyeokBulkRepository.countPrices(progress.getFetchId()));
            delete(csvFile);
        }
    }

    private void savePrices(Path csvFile, FetchProgress progress) throws IOException {
        Map<String, Long> goodIds = chamgagyeokQueryRepository.findGoodIdsByName();
        Map<String, Long> entpIds = chamgagyeokQueryRepository.findEntpIdsByName();
        List<StorePrice> batch = new ArrayList<>(BATCH_SIZE);
        ChamgagyeokCsvReader.read(csvFile, csvPrice -> {
            progress.addReceived(1);
            Long goodId = goodIds.get(csvPrice.productName());
            Long entpId = entpIds.get(csvPrice.storeName());
            if (goodId == null || entpId == null) {
                return;
            }
            batch.add(toStorePrice(csvPrice, goodId, entpId));
            if (batch.size() == BATCH_SIZE) {
                chamgagyeokBulkRepository.addPrices(progress.getFetchId(), batch);
                batch.clear();
            }
        });
        if (!batch.isEmpty()) {
            chamgagyeokBulkRepository.addPrices(progress.getFetchId(), batch);
        }
    }

    private static StorePrice toStorePrice(CsvPrice csvPrice, long goodId, long entpId) {
        return new StorePrice(
                csvPrice.surveyDate(),
                goodId,
                entpId,
                csvPrice.price(),
                csvPrice.discounted(),
                csvPrice.plusOne(),
                null,
                null,
                null);
    }

    private static void delete(Path csvFile) {
        try {
            Files.deleteIfExists(csvFile);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}

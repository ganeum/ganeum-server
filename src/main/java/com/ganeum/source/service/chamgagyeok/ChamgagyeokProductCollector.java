package com.ganeum.source.service.chamgagyeok;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository.ChamgagyeokProduct;
import com.ganeum.source.repository.query.SourceFetchQueryRepository.FetchAttempt;
import com.ganeum.source.service.FetchParams;
import com.ganeum.source.service.FetchProgress;
import com.ganeum.source.service.SourceCollector;
import com.ganeum.source.service.SourceException;
import com.ganeum.source.service.api.SourceRecord;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class ChamgagyeokProductCollector implements SourceCollector {

    private final ChamgagyeokClient chamgagyeokClient;
    private final ChamgagyeokBulkRepository chamgagyeokBulkRepository;

    @Override
    public FetchSource source() {
        return FetchSource.CHAMGAGYEOK_GOOD;
    }

    @Override
    public List<FetchParams> findDue(LocalDate today, List<FetchAttempt> attempts) {
        return List.of(FetchParams.none());
    }

    @Override
    public void collect(FetchParams params, FetchProgress progress) {
        List<ChamgagyeokProduct> products = chamgagyeokClient.getProducts().stream()
                .map(ChamgagyeokProductCollector::toProduct)
                .toList();
        if (products.isEmpty()) {
            throw new SourceException("참가격이 상품을 하나도 보내지 않았어요");
        }
        chamgagyeokBulkRepository.overwriteProducts(progress.getFetchId(), products);
        progress.addReceived(products.size());
        progress.setSavedCount(products.size());
    }

    private static ChamgagyeokProduct toProduct(SourceRecord record) {
        return new ChamgagyeokProduct(
                record.requiredLong("goodId"),
                record.required("goodName"),
                record.required("goodSmlclsCode"),
                new BigDecimal(record.required("goodTotalCnt")),
                record.required("goodTotalDivCode"),
                record.optional("productEntpCode"));
    }
}

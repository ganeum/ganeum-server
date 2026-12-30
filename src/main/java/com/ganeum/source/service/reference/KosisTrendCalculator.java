package com.ganeum.source.service.reference;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.reference.ReferenceScope;
import com.ganeum.source.reference.TrendPoint;
import com.ganeum.source.reference.TrendSeries;
import com.ganeum.source.reference.TrendSource;
import com.ganeum.source.repository.query.TrendSampleQueryRepository;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class KosisTrendCalculator implements TrendCalculator {

    private final TrendSampleQueryRepository trendSampleQueryRepository;
    private final String tableId;

    KosisTrendCalculator(
            TrendSampleQueryRepository trendSampleQueryRepository, @Value("${ganeum.kosis.table-id}") String tableId) {
        this.trendSampleQueryRepository = trendSampleQueryRepository;
        this.tableId = tableId;
    }

    @Override
    public boolean dependsOn(FetchSource fetchSource) {
        return fetchSource == FetchSource.KOSIS_INDEX || fetchSource == FetchSource.KAMIS_RETAIL;
    }

    @Override
    public TrendSeries calculate(ReferenceScope changed) {
        List<TrendPoint> points = trendSampleQueryRepository.findKosisIndexes(changed, tableId);
        Set<Long> itemIds = points.stream().map(TrendPoint::itemId).collect(Collectors.toSet());
        return TrendSeries.ofWholePeriod(TrendSource.KOSIS, itemIds, points);
    }
}

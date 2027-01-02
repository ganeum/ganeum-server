package com.ganeum.source.service.reference;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.reference.ReferenceScope;
import com.ganeum.source.reference.StorePriceIndex;
import com.ganeum.source.reference.StorePriceIndex.ProductPriceChange;
import com.ganeum.source.reference.TrendPoint;
import com.ganeum.source.reference.TrendSeries;
import com.ganeum.source.reference.TrendSource;
import com.ganeum.source.repository.query.StoreTrendQueryRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class ChamgagyeokTrendCalculator implements TrendCalculator {

    private final StoreTrendQueryRepository storeTrendQueryRepository;

    @Override
    public boolean dependsOn(FetchSource fetchSource) {
        return fetchSource == FetchSource.CHAMGAGYEOK_PRICE || fetchSource == FetchSource.CHAMGAGYEOK_CSV;
    }

    @Override
    public TrendSeries calculate(ReferenceScope changed) {
        Map<Long, List<ProductPriceChange>> changesByItem = findChanges(changed);
        List<TrendPoint> points = changesByItem.entrySet().stream()
                .flatMap(entry -> StorePriceIndex.calculate(entry.getKey(), entry.getValue()).stream())
                .toList();
        // 상품이 단종되어 계산하지 못한 품목도 넣어야 지난 추이가 지워진다.
        return TrendSeries.ofWholePeriod(
                TrendSource.CHAMGAGYEOK, storeTrendQueryRepository.findItemIds(changed), points);
    }

    private Map<Long, List<ProductPriceChange>> findChanges(ReferenceScope scope) {
        List<LocalDate> surveyDates = storeTrendQueryRepository.findSurveyDatesOfLastYear();
        Map<Long, List<ProductPriceChange>> changesByItem = new HashMap<>();
        for (int index = 1; index < surveyDates.size(); index++) {
            storeTrendQueryRepository
                    .findChanges(scope, surveyDates.get(index - 1), surveyDates.get(index))
                    .forEach((itemId, changes) -> changesByItem
                            .computeIfAbsent(itemId, key -> new ArrayList<>())
                            .addAll(changes));
        }
        return changesByItem;
    }
}

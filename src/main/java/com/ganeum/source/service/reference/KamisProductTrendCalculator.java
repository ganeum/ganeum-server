package com.ganeum.source.service.reference;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.reference.ProductTrend;
import com.ganeum.source.reference.ProductTrend.ProductUnitPrice;
import com.ganeum.source.reference.ReferenceScope;
import com.ganeum.source.reference.TrendPoint;
import com.ganeum.source.reference.TrendSeries;
import com.ganeum.source.reference.TrendSource;
import com.ganeum.source.repository.query.TrendSampleQueryRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class KamisProductTrendCalculator implements TrendCalculator {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final TrendSampleQueryRepository trendSampleQueryRepository;
    private final Clock clock;

    @Override
    public boolean dependsOn(FetchSource fetchSource) {
        return fetchSource == FetchSource.KAMIS_RETAIL;
    }

    // 새로 받은 며칠만 보면 가끔 조사하는 상품까지 뽑히므로 늘 1년을 함께 본다.
    @Override
    public TrendSeries calculate(ReferenceScope changed) {
        LocalDate oneYearAgo = LocalDate.now(clock.withZone(KOREA)).minusYears(1);
        Map<Long, List<ProductUnitPrice>> pricesByItem =
                trendSampleQueryRepository.findKamisProductPrices(changed, oneYearAgo);
        List<TrendPoint> points = pricesByItem.entrySet().stream()
                .flatMap(entry -> ProductTrend.average(entry.getKey(), entry.getValue()).stream())
                .toList();
        return TrendSeries.ofWholePeriod(TrendSource.KAMIS, pricesByItem.keySet(), points);
    }
}

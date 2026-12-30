package com.ganeum.source.service.reference;

import com.ganeum.global.region.Region;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.reference.ItemPrice;
import com.ganeum.source.reference.ReferenceScope;
import com.ganeum.source.reference.TrendPoint;
import com.ganeum.source.reference.TrendSeries;
import com.ganeum.source.reference.TrendSource;
import com.ganeum.source.repository.query.KamisItemQueryRepository;
import com.ganeum.source.repository.query.KamisItemQueryRepository.KamisItemLink;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class KamisItemTrendCalculator implements TrendCalculator {

    private final KamisItemQueryRepository kamisItemQueryRepository;
    private final KamisItemPriceCalculator kamisItemPriceCalculator;

    @Override
    public boolean dependsOn(FetchSource fetchSource) {
        return fetchSource == FetchSource.KAMIS_RETAIL;
    }

    @Override
    public TrendSeries calculate(ReferenceScope changed) {
        List<KamisItemLink> links = kamisItemQueryRepository.findTrendByItem(changed);
        Set<Long> itemIds = links.stream().map(KamisItemLink::itemId).collect(Collectors.toSet());
        List<TrendPoint> points = changed.splitByMonth().stream()
                .flatMap(month -> kamisItemPriceCalculator.calculate(links, month.from(), month.to()).stream())
                .filter(price -> price.region() == Region.NATIONAL)
                .map(KamisItemTrendCalculator::toPoint)
                .toList();
        return new TrendSeries(TrendSource.KAMIS, itemIds, changed.from(), changed.to(), points);
    }

    private static TrendPoint toPoint(ItemPrice price) {
        return new TrendPoint(price.itemId(), price.asOf(), price.unitPrice());
    }
}

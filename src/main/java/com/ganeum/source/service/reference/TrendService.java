package com.ganeum.source.service.reference;

import com.ganeum.catalog.ItemPricingChanged;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.reference.ReferenceScope;
import com.ganeum.source.reference.TrendSeries;
import com.ganeum.source.reference.TrendSource;
import com.ganeum.source.repository.bulk.TrendBulkRepository;
import com.ganeum.source.repository.query.KamisSampleQueryRepository;
import com.ganeum.source.service.PricesCollected;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Service
@RequiredArgsConstructor
public class TrendService {

    private static final int AFTER_REFERENCES = ReferenceService.EVENT_ORDER + 1;
    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final List<TrendCalculator> calculators;
    private final TrendBulkRepository trendBulkRepository;
    private final KamisSampleQueryRepository kamisSampleQueryRepository;
    private final Clock clock;
    private final ReentrantLock calculating = new ReentrantLock();

    @EventListener
    @Order(AFTER_REFERENCES)
    void recalculateAfterCollection(PricesCollected collected) {
        recalculate(
                collected.source(),
                collected.params().from(),
                collected.params().to());
    }

    @TransactionalEventListener
    @Order(AFTER_REFERENCES)
    void recalculateAfterItemChange(ItemPricingChanged changed) {
        calculating.lock();
        try {
            trendBulkRepository.replaceAfterItemChange(
                    changed.itemId(), calculate(calculators, scopeOfChangedItem(changed.itemId())));
        } catch (RuntimeException exception) {
            log.error("바뀐 품목의 추이를 계산하지 못했다: itemId={}", changed.itemId(), exception);
        } finally {
            calculating.unlock();
        }
    }

    public void recalculate(FetchSource fetchSource, LocalDate from, LocalDate to) {
        List<TrendCalculator> changedCalculators = calculators.stream()
                .filter(calculator -> calculator.dependsOn(fetchSource))
                .toList();
        if (changedCalculators.isEmpty()) {
            return;
        }
        calculating.lock();
        try {
            ReferenceScope scope = ReferenceScope.ofEveryItem(from, to);
            Optional<LocalDate> uncalculatedDate = findUncalculatedDate();
            if (uncalculatedDate.isPresent()) {
                scope = scope.widen(uncalculatedDate.get(), today());
            }
            List<TrendSeries> trends = calculate(changedCalculators, scope);
            trendBulkRepository.replace(trends);
            int savedCount =
                    trends.stream().mapToInt(series -> series.points().size()).sum();
            log.info("{}를 받고 추이를 계산했다: {}건", fetchSource, savedCount);
        } finally {
            calculating.unlock();
        }
    }

    private ReferenceScope scopeOfChangedItem(long itemId) {
        return findUncalculatedDate()
                .map(uncalculatedDate -> ReferenceScope.ofEveryItem(uncalculatedDate, today()))
                .orElseGet(() -> ReferenceScope.ofItems(
                        Set.of(itemId),
                        kamisSampleQueryRepository.findEarliestDate().orElse(today()),
                        today()));
    }

    private Optional<LocalDate> findUncalculatedDate() {
        return kamisSampleQueryRepository
                .findEarliestDate()
                .filter(earliestDate -> !trendBulkRepository.hasPointAt(TrendSource.KAMIS, earliestDate));
    }

    private static List<TrendSeries> calculate(List<TrendCalculator> targetCalculators, ReferenceScope scope) {
        return targetCalculators.stream()
                .map(calculator -> calculator.calculate(scope))
                .toList();
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(KOREA));
    }
}

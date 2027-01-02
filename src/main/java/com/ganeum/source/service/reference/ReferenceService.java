package com.ganeum.source.service.reference;

import com.ganeum.catalog.ItemPricingChanged;
import com.ganeum.catalog.ProductSource;
import com.ganeum.source.reference.ItemPrice;
import com.ganeum.source.reference.MeasuredBand;
import com.ganeum.source.reference.ProductReference;
import com.ganeum.source.reference.ReferenceScope;
import com.ganeum.source.repository.bulk.ReferenceBulkRepository;
import com.ganeum.source.repository.query.ChamgagyeokSampleQueryRepository;
import com.ganeum.source.service.PricesCollected;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Service
public class ReferenceService {

    static final int EVENT_ORDER = 1;

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final Map<ProductSource, ReferenceCalculator> calculators;
    private final ReferenceBulkRepository referenceBulkRepository;
    private final ChamgagyeokSampleQueryRepository chamgagyeokSampleQueryRepository;
    private final Clock clock;
    private final ReentrantLock calculating = new ReentrantLock();

    ReferenceService(
            List<ReferenceCalculator> calculators,
            ReferenceBulkRepository referenceBulkRepository,
            ChamgagyeokSampleQueryRepository chamgagyeokSampleQueryRepository,
            Clock clock) {
        // 온라인은 매장 기준가로 걸러 내므로 참가격을 먼저 계산해야 한다.
        this.calculators = calculators.stream()
                .collect(Collectors.toMap(
                        ReferenceCalculator::source,
                        Function.identity(),
                        (first, second) -> first,
                        () -> new EnumMap<>(ProductSource.class)));
        this.referenceBulkRepository = referenceBulkRepository;
        this.chamgagyeokSampleQueryRepository = chamgagyeokSampleQueryRepository;
        this.clock = clock;
    }

    @EventListener
    @Order(EVENT_ORDER)
    void recalculateAfterCollection(PricesCollected collected) {
        try {
            recalculateCollected(collected);
        } catch (RuntimeException exception) {
            // 여기서 던지면 뒤에 오는 추이 계산까지 건너뛴다.
            log.error("받은 가격으로 기준가를 계산하지 못했다: {}", collected, exception);
        }
    }

    private void recalculateCollected(PricesCollected collected) {
        LocalDate from = collected.params().from();
        LocalDate to = collected.params().to();
        switch (collected.source()) {
            case KAMIS_RETAIL -> recalculate(ProductSource.KAMIS, from, to);
            case CHAMGAGYEOK_PRICE -> recalculateStorePrices(from, to);
            case ONLINE_PRICE -> recalculate(ProductSource.ONLINE, from, to);
            case CHAMGAGYEOK_CSV ->
                chamgagyeokSampleQueryRepository
                        .findPeriod(collected.fetchId())
                        .ifPresent(period -> recalculateStorePrices(period.from(), period.to()));
            case CHAMGAGYEOK_GOOD, CHAMGAGYEOK_STORE, KOSIS_INDEX -> {}
        }
    }

    private void recalculateStorePrices(LocalDate from, LocalDate to) {
        recalculate(ProductSource.CHAMGAGYEOK, from, to);
        recalculate(ProductSource.ONLINE, ProductSource.ONLINE.findOldestUsableDate(today()), today());
    }

    @TransactionalEventListener
    @Order(EVENT_ORDER)
    void recalculateAfterItemChange(ItemPricingChanged changed) {
        calculators.keySet().forEach(source -> recalculateChangedItems(source, Set.of(changed.itemId())));
    }

    public void recalculate(ProductSource source, LocalDate from, LocalDate to) {
        ReferenceCalculator calculator = calculators.get(source);
        ReferenceScope scope = calculator.widen(ReferenceScope.ofEveryItem(from, to));
        Optional<LocalDate> uncalculatedDate = findUncalculatedDate(calculator);
        if (uncalculatedDate.isPresent()) {
            scope = scope.widen(uncalculatedDate.get(), today());
        }
        calculate(calculator, scope);
    }

    public void recalculateChangedItems(ProductSource source, Set<Long> itemIds) {
        if (itemIds.isEmpty()) {
            return;
        }
        ReferenceCalculator calculator = calculators.get(source);
        try {
            Optional<LocalDate> uncalculatedDate = findUncalculatedDate(calculator);
            if (uncalculatedDate.isPresent()) {
                calculate(calculator, ReferenceScope.ofEveryItem(uncalculatedDate.get(), today()));
                return;
            }
            findFirstDate(calculator)
                    .ifPresent(firstDate -> calculate(calculator, ReferenceScope.ofItems(itemIds, firstDate, today())));
        } catch (RuntimeException exception) {
            log.error("바뀐 품목의 기준가를 계산하지 못했다: source={}, itemIds={}", source, itemIds, exception);
        }
    }

    private Optional<LocalDate> findUncalculatedDate(ReferenceCalculator calculator) {
        return calculator
                .findEarliestDate()
                .filter(earliestDate -> !referenceBulkRepository.hasReferenceAt(calculator.source(), earliestDate));
    }

    private Optional<LocalDate> findFirstDate(ReferenceCalculator calculator) {
        return Stream.of(
                        calculator.findEarliestDate(),
                        referenceBulkRepository.findFirstReferenceDate(calculator.source()))
                .flatMap(Optional::stream)
                .min(Comparator.naturalOrder());
    }

    private void calculate(ReferenceCalculator calculator, ReferenceScope scope) {
        calculating.lock();
        try {
            int savedCount = 0;
            for (ReferenceScope month : scope.splitByMonth()) {
                List<ProductReference> references = calculator.calculateProducts(month);
                List<ItemPrice> itemPrices = calculator.calculateItems(month);
                referenceBulkRepository.replace(calculator.source(), month, references, itemPrices, clock.instant());
                savedCount += references.size() + itemPrices.size();
            }
            measureBands(calculator, scope.itemIds());
            log.info("{} 기준가를 계산했다: {}~{}, {}건", calculator.source(), scope.from(), scope.to(), savedCount);
        } finally {
            calculating.unlock();
        }
    }

    private void measureBands(ReferenceCalculator calculator, Set<Long> itemIds) {
        LocalDate today = today();
        ReferenceScope recent =
                new ReferenceScope(today.minusDays(calculator.bandRule().days()), today, itemIds);
        List<MeasuredBand> bands = MeasuredBand.measure(calculator.findPriceGaps(recent), calculator.bandRule());
        referenceBulkRepository.replaceBands(calculator.source(), recent, bands, clock.instant());
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(KOREA));
    }
}

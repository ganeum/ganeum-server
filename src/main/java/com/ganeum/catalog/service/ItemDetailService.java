package com.ganeum.catalog.service;

import com.ganeum.catalog.JudgeBand;
import com.ganeum.catalog.JudgeBands;
import com.ganeum.catalog.ProductSource;
import com.ganeum.catalog.Quantity;
import com.ganeum.catalog.SizeLabel;
import com.ganeum.catalog.dto.ItemDetailResponse;
import com.ganeum.catalog.dto.ItemDetailResponse.ItemSummary;
import com.ganeum.catalog.dto.ItemDetailResponse.Reference;
import com.ganeum.catalog.dto.ItemDetailResponse.Sample;
import com.ganeum.catalog.dto.ItemResponse;
import com.ganeum.catalog.dto.ReferenceKind;
import com.ganeum.catalog.dto.TrendKind;
import com.ganeum.catalog.repository.query.ItemQueryRepository;
import com.ganeum.catalog.repository.query.ItemReferenceQueryRepository;
import com.ganeum.catalog.repository.query.ItemReferenceQueryRepository.LatestReference;
import com.ganeum.catalog.repository.query.ItemReferenceQueryRepository.PricedItem;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ItemDetailService {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final ItemQueryRepository itemQueryRepository;
    private final ItemReferenceQueryRepository itemReferenceQueryRepository;
    private final JudgeBands judgeBands;
    private final Clock clock;

    @Transactional(readOnly = true)
    public ItemDetailResponse getItem(long itemId, String size) {
        ItemResponse item =
                itemQueryRepository.findItem(itemId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        PricedItem pricedItem = itemReferenceQueryRepository.findPricedItem(itemId);
        ShownUnit shownUnit = ShownUnit.of(pricedItem, size);
        return new ItemDetailResponse(
                ItemSummary.of(item, itemReferenceQueryRepository.findAliases(itemId)),
                findReference(itemId, pricedItem.judgeSource())
                        .map(reference -> toReference(itemId, reference, shownUnit))
                        .orElseGet(() -> noReference(pricedItem.judgeSource(), shownUnit)),
                findTrendKind(itemId, pricedItem.trendSource()));
    }

    private Optional<LatestReference> findReference(long itemId, ProductSource judgeSource) {
        return findLatest(itemId, ReferenceKind.PRICE, judgeSource)
                .or(() -> findLatest(itemId, ReferenceKind.RANGE, judgeSource))
                .or(() -> findLatest(itemId, ReferenceKind.RANGE, ProductSource.ONLINE));
    }

    private Optional<LatestReference> findLatest(long itemId, ReferenceKind kind, ProductSource source) {
        LocalDate today = LocalDate.now(clock.withZone(KOREA));
        return itemReferenceQueryRepository.findLatest(itemId, kind, source, source.findOldestUsableDate(today));
    }

    private Reference toReference(long itemId, LatestReference reference, ShownUnit shownUnit) {
        BigDecimal bandPercent = null;
        Long cheapAtMost = null;
        Long expensiveAtLeast = null;
        if (reference.kind() == ReferenceKind.PRICE) {
            JudgeBand band = judgeBands.find(itemId, reference.source());
            BigDecimal shownPrice = shownUnit.convertExactly(reference.unitPrice());
            bandPercent = band.percent();
            cheapAtMost = band.cheapAtMost(shownPrice);
            expensiveAtLeast = band.expensiveAtLeast(shownPrice);
        }
        return new Reference(
                reference.kind(),
                shownUnit.label(),
                shownUnit.convert(reference.unitPrice()),
                bandPercent,
                cheapAtMost,
                expensiveAtLeast,
                shownUnit.convert(reference.lowUnitPrice()),
                shownUnit.convert(reference.highUnitPrice()),
                reference.source().name(),
                reference.asOf(),
                Sample.of(reference.sampleKind(), reference.sampleCount()));
    }

    private static Reference noReference(ProductSource judgeSource, ShownUnit shownUnit) {
        return new Reference(
                ReferenceKind.NONE,
                shownUnit.label(),
                null,
                null,
                null,
                null,
                null,
                null,
                judgeSource.name(),
                null,
                null);
    }

    private TrendKind findTrendKind(long itemId, String trendSource) {
        if (!itemReferenceQueryRepository.hasTrend(itemId, trendSource)) {
            return TrendKind.NONE;
        }
        return switch (trendSource) {
            case "KAMIS" -> TrendKind.PRICE;
            case "KOSIS", "CHAMGAGYEOK" -> TrendKind.INDEX;
            default -> TrendKind.NONE;
        };
    }

    private record ShownUnit(Quantity compareBasis, Quantity shown, String label) {

        static ShownUnit of(PricedItem item, String size) {
            Quantity compareBasis = Quantity.of(item.compareAmount(), item.compareUnit());
            ShownUnit compareUnit = new ShownUnit(compareBasis, compareBasis, item.compareLabel() + "당");
            if (size == null) {
                return compareUnit;
            }
            RequestedSize requested = RequestedSize.parse(size);
            if (compareBasis.unitPrice(BigDecimal.ONE, requested.toQuantity()).isEmpty()) {
                return compareUnit;
            }
            String label =
                    SizeLabel.of(requested.amount(), requested.unit(), item.compareUnit(), item.compareLabel()) + "당";
            return new ShownUnit(compareBasis, requested.toQuantity(), label);
        }

        Long convert(BigDecimal unitPrice) {
            if (unitPrice == null) {
                return null;
            }
            return convertExactly(unitPrice).setScale(0, RoundingMode.HALF_UP).longValueExact();
        }

        BigDecimal convertExactly(BigDecimal unitPrice) {
            return compareBasis.exactUnitPrice(unitPrice, shown).orElseThrow();
        }
    }
}

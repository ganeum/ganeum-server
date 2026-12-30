package com.ganeum.source.service;

import com.ganeum.global.compare.ComparePeriod;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.ganeum.source.dto.ItemTrendResponse;
import com.ganeum.source.dto.ItemTrendResponse.Kind;
import com.ganeum.source.dto.ItemTrendResponse.Point;
import com.ganeum.source.reference.TrendPoint;
import com.ganeum.source.repository.query.ItemTrendQueryRepository;
import com.ganeum.source.repository.query.ItemTrendQueryRepository.TrendItem;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ItemTrendService {

    private static final BigDecimal PERCENT = BigDecimal.valueOf(100);
    private static final int RATIO_SCALE = 6;

    private final ItemTrendQueryRepository itemTrendQueryRepository;

    @Transactional(readOnly = true)
    public ItemTrendResponse getTrend(long itemId, String periodCode) {
        ComparePeriod period = ComparePeriod.ofCode(periodCode)
                .orElseThrow(() -> new ApiException(ErrorCode.VALIDATION, "선택할 수 없는 기간이에요."));
        TrendItem item =
                itemTrendQueryRepository.findItem(itemId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        return itemTrendQueryRepository
                .findLastDate(item)
                .map(lastDate -> itemTrendQueryRepository.findPoints(item, period.findFirstDate(lastDate)))
                .map(points -> toResponse(item, points))
                .orElseGet(() -> new ItemTrendResponse(Kind.NONE, priceTitleOf(item), null, null, List.of(), null));
    }

    private static ItemTrendResponse toResponse(TrendItem item, List<TrendPoint> points) {
        if (item.isIndex()) {
            return new ItemTrendResponse(
                    Kind.INDEX,
                    item.name() + " 물가 흐름",
                    null,
                    item.trendSource(),
                    points.stream()
                            .map(point -> new Point(point.date(), point.value()))
                            .toList(),
                    changePercentOf(points));
        }
        return new ItemTrendResponse(
                Kind.PRICE,
                priceTitleOf(item),
                item.compareLabel() + "당",
                item.trendSource(),
                points.stream()
                        .map(point -> new Point(point.date(), point.value().setScale(0, RoundingMode.HALF_UP)))
                        .toList(),
                changePercentOf(points));
    }

    private static String priceTitleOf(TrendItem item) {
        if (item.hasProducts()) {
            return item.name() + " 전체 가격 흐름";
        }
        return item.name() + " 가격 흐름";
    }

    private static BigDecimal changePercentOf(List<TrendPoint> points) {
        if (points.size() < 2) {
            return null;
        }
        BigDecimal first = points.getFirst().value();
        BigDecimal last = points.getLast().value();
        return last.subtract(first)
                .divide(first, RATIO_SCALE, RoundingMode.HALF_UP)
                .multiply(PERCENT)
                .setScale(1, RoundingMode.HALF_UP);
    }
}

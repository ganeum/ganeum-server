package com.ganeum.source.service;

import com.ganeum.global.compare.ComparePeriod;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.ganeum.source.dto.TrendResponse;
import com.ganeum.source.dto.TrendResponse.Point;
import com.ganeum.source.repository.query.ItemTrendQueryRepository;
import com.ganeum.source.repository.query.ItemTrendQueryRepository.TrendItem;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ItemTrendService {

    private final ItemTrendQueryRepository itemTrendQueryRepository;

    @Transactional(readOnly = true)
    public TrendResponse getTrend(long itemId, String periodCode) {
        ComparePeriod period = ComparePeriod.ofCode(periodCode)
                .orElseThrow(() -> new ApiException(ErrorCode.VALIDATION, "선택할 수 없는 기간이에요."));
        TrendItem item =
                itemTrendQueryRepository.findItem(itemId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        return itemTrendQueryRepository
                .findLastDate(item)
                .map(lastDate -> itemTrendQueryRepository.findPoints(item, period.findFirstDate(lastDate)))
                .map(points -> toResponse(item, points))
                .orElseGet(() -> TrendResponse.none(priceTitleOf(item)));
    }

    private TrendResponse toResponse(TrendItem item, List<Point> points) {
        if (item.isIndex()) {
            return TrendResponse.ofIndex(indexTitleOf(item, points), item.trendSource(), points);
        }
        return TrendResponse.ofPrices(priceTitleOf(item), item.compareLabel(), item.trendSource(), points);
    }

    private String indexTitleOf(TrendItem item, List<Point> points) {
        if (item.isStoreIndex()) {
            int productCount = itemTrendQueryRepository.countIndexedProducts(
                    item.id(), points.getFirst().date());
            return "%s 상품 %d개의 가격 변화".formatted(item.name(), productCount);
        }
        return item.name() + " 물가 흐름";
    }

    private static String priceTitleOf(TrendItem item) {
        if (item.hasProducts()) {
            return item.name() + " 전체 가격 흐름";
        }
        return item.name() + " 가격 흐름";
    }
}

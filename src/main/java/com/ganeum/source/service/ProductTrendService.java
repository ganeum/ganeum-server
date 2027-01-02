package com.ganeum.source.service;

import com.ganeum.catalog.ProductSource;
import com.ganeum.global.compare.ComparePeriod;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.ganeum.source.dto.TrendResponse;
import com.ganeum.source.repository.query.ProductTrendQueryRepository;
import com.ganeum.source.repository.query.ProductTrendQueryRepository.TrendProduct;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProductTrendService {

    private final ProductTrendQueryRepository productTrendQueryRepository;

    @Transactional(readOnly = true)
    public TrendResponse getTrend(long productId, String periodCode) {
        ComparePeriod period = ComparePeriod.ofCode(periodCode)
                .orElseThrow(() -> new ApiException(ErrorCode.VALIDATION, "선택할 수 없는 기간이에요."));
        TrendProduct product = productTrendQueryRepository
                .findProduct(productId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        return findTrend(product, product.judgeSource(), period)
                .or(() -> findTrend(product, ProductSource.ONLINE, period))
                .orElseGet(() -> TrendResponse.none(titleOf(product)));
    }

    private Optional<TrendResponse> findTrend(TrendProduct product, ProductSource source, ComparePeriod period) {
        return productTrendQueryRepository
                .findLastDate(product.id(), source)
                .map(lastDate ->
                        productTrendQueryRepository.findPoints(product.id(), source, period.findFirstDate(lastDate)))
                .map(points -> TrendResponse.ofPrices(titleOf(product), product.compareLabel(), source.name(), points));
    }

    private static String titleOf(TrendProduct product) {
        return product.name() + " 가격 흐름";
    }
}

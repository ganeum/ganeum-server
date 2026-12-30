package com.ganeum.catalog.service;

import com.ganeum.catalog.ProductSource;
import com.ganeum.catalog.dto.ProductDetailResponse;
import com.ganeum.catalog.dto.ProductListResponse;
import com.ganeum.catalog.dto.ProductPriceResponse;
import com.ganeum.catalog.dto.ProductSort;
import com.ganeum.catalog.repository.query.ItemReferenceQueryRepository;
import com.ganeum.catalog.repository.query.ProductPriceQueryRepository;
import com.ganeum.catalog.repository.query.ProductPriceQueryRepository.PriceSources;
import com.ganeum.catalog.repository.query.ProductPriceQueryRepository.ProductPrice;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.ganeum.global.pagination.SortValueCursor;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProductPriceService {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private static final Set<String> STORE_SAMPLE_KINDS = Set.of("STORES", "MARKETS");

    private final ItemReferenceQueryRepository itemReferenceQueryRepository;
    private final ProductPriceQueryRepository productPriceQueryRepository;
    private final Clock clock;

    // 한 개 더 읽어서 다음 페이지가 있는지 안다.
    @Transactional(readOnly = true)
    public ProductListResponse getProducts(long itemId, ProductSort sort, String cursor, int limit) {
        Optional<SortValueCursor> lastRow = SortValueCursor.decode(cursor, sort.name());
        ProductSource judgeSource = itemReferenceQueryRepository
                .findJudgeSource(itemId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        List<ProductPrice> fetchedProducts =
                productPriceQueryRepository.findPage(itemId, priceSourcesOf(judgeSource), sort, lastRow, limit + 1);
        if (fetchedProducts.size() <= limit) {
            return new ProductListResponse(toResponses(fetchedProducts), null);
        }
        List<ProductPrice> pageProducts = fetchedProducts.subList(0, limit);
        ProductPrice lastProduct = pageProducts.getLast();
        return new ProductListResponse(
                toResponses(pageProducts),
                new SortValueCursor(sort.name(), lastProduct.sortValue(), lastProduct.id()).encode());
    }

    @Transactional(readOnly = true)
    public ProductDetailResponse getProduct(long productId) {
        return productPriceQueryRepository
                .findJudgeSource(productId)
                .flatMap(judgeSource -> productPriceQueryRepository.findProduct(productId, priceSourcesOf(judgeSource)))
                .map(product -> new ProductDetailResponse(
                        toResponse(product), product.itemId(), product.minPrice(), product.maxPrice()))
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
    }

    private PriceSources priceSourcesOf(ProductSource judgeSource) {
        LocalDate today = LocalDate.now(clock.withZone(KOREA));
        return new PriceSources(
                judgeSource, judgeSource.findOldestUsableDate(today), ProductSource.ONLINE.findOldestUsableDate(today));
    }

    private static List<ProductPriceResponse> toResponses(List<ProductPrice> products) {
        return products.stream().map(ProductPriceService::toResponse).toList();
    }

    private static ProductPriceResponse toResponse(ProductPrice product) {
        return new ProductPriceResponse(
                product.id(),
                product.name(),
                product.specLabel(),
                toWon(product.unitPrice()),
                product.price(),
                storeCountOf(product),
                Boolean.TRUE.equals(product.fewSamples()),
                sourcesOf(product),
                product.asOf());
    }

    private static Integer toWon(BigDecimal unitPrice) {
        if (unitPrice == null) {
            return null;
        }
        return unitPrice.setScale(0, RoundingMode.HALF_UP).intValueExact();
    }

    private static Integer storeCountOf(ProductPrice product) {
        if (product.sampleKind() != null && STORE_SAMPLE_KINDS.contains(product.sampleKind())) {
            return product.sampleCount();
        }
        return null;
    }

    private static List<String> sourcesOf(ProductPrice product) {
        return Stream.of(product.storeSource(), product.onlineSource())
                .filter(Objects::nonNull)
                .toList();
    }
}

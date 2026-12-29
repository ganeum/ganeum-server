package com.ganeum.catalog.service;

import com.ganeum.catalog.ProductDetails;
import com.ganeum.catalog.ProductEditor;
import com.ganeum.catalog.ProductRegistry;
import com.ganeum.catalog.ProductSource;
import com.ganeum.catalog.entity.Product;
import com.ganeum.catalog.entity.ProductOrigin;
import com.ganeum.catalog.entity.ProductSourceCode;
import com.ganeum.catalog.repository.command.ProductRepository;
import com.ganeum.catalog.repository.command.ProductSourceCodeRepository;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
class ProductRegistryService implements ProductRegistry {

    private static final double MAX_RETIRED_RATIO = 0.2;

    private final CatalogLock catalogLock;
    private final CatalogVersionService catalogVersionService;
    private final ProductRepository productRepository;
    private final ProductSourceCodeRepository productSourceCodeRepository;
    private final Clock clock;

    @Override
    @Transactional
    public void change(Consumer<ProductEditor> changes) {
        catalogLock.acquire();
        TrackingEditor editor = new TrackingEditor();
        changes.accept(editor);
        // 바뀐 것이 없는데 버전을 올리면 모든 앱이 카탈로그를 다시 받는다.
        if (editor.changed) {
            catalogVersionService.raise();
        }
    }

    private class TrackingEditor implements ProductEditor {

        private boolean changed;

        @Override
        public long saveOnlineProduct(String sourceKey, ProductDetails details) {
            return save(ProductOrigin.ONLINE, sourceKey, details).id();
        }

        @Override
        public void retireUnlinkedOnlineProduct(String sourceKey) {
            productRepository
                    .findBySourceKey(sourceKey)
                    .filter(product -> !productSourceCodeRepository.existsByProductId(product.getId()))
                    .ifPresent(product -> {
                        product.retire();
                        changed = true;
                    });
        }

        @Override
        public SavedProduct saveCatalogProduct(String sourceKey, ProductDetails details) {
            return save(ProductOrigin.CATALOG, sourceKey, details);
        }

        private SavedProduct save(ProductOrigin origin, String sourceKey, ProductDetails details) {
            Optional<Product> existing = productRepository.findBySourceKey(sourceKey);
            if (existing.isEmpty()) {
                return new SavedProduct(add(origin, sourceKey, details), true);
            }
            boolean updated = existing.get().update(details);
            if (updated) {
                changed = true;
            }
            return new SavedProduct(existing.get().getId(), updated);
        }

        @Override
        public void retireUnlistedProducts(String sourceKeyPrefix, Set<String> listedSourceKeys) {
            List<Product> activeProducts =
                    productRepository.findBySourceKeyStartingWithAndRetiredFalse(sourceKeyPrefix);
            List<Product> unlistedProducts = activeProducts.stream()
                    .filter(product -> !listedSourceKeys.contains(product.getSourceKey()))
                    .toList();
            if (unlistedProducts.size() > activeProducts.size() * MAX_RETIRED_RATIO) {
                log.error(
                        "{} 상품 {}개 가운데 {}개가 한꺼번에 사라져서 사용을 중지하지 않았다",
                        sourceKeyPrefix,
                        activeProducts.size(),
                        unlistedProducts.size());
                return;
            }
            for (Product product : unlistedProducts) {
                product.retire();
                changed = true;
            }
        }

        private long add(ProductOrigin origin, String sourceKey, ProductDetails details) {
            long productId = nextId(origin);
            productRepository.save(Product.create(productId, origin, sourceKey, details, clock.instant()));
            changed = true;
            return productId;
        }

        // 상품은 지우지 않으므로 가장 큰 번호 다음은 쓴 적 없는 번호다.
        private long nextId(ProductOrigin origin) {
            return productRepository
                    .findFirstByOriginOrderByIdDesc(origin)
                    .map(lastProduct -> lastProduct.getId() + 1)
                    .orElse(origin.getFirstId());
        }

        @Override
        public void link(long productId, ProductSource source, String code, String grade) {
            if (productSourceCodeRepository.existsByProductIdAndSourceAndCodeAndGrade(productId, source, code, grade)) {
                return;
            }
            productSourceCodeRepository.save(ProductSourceCode.create(productId, source, code, grade));
            changed = true;
        }

        @Override
        public void unlink(ProductSource source, String code) {
            List<ProductSourceCode> links = productSourceCodeRepository.findBySourceAndCode(source, code);
            if (!links.isEmpty()) {
                productSourceCodeRepository.deleteAll(links);
                changed = true;
            }
        }
    }
}

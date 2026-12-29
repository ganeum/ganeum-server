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
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
class ProductRegistryService implements ProductRegistry {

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
        public long addOnlineProduct(String sourceKey, ProductDetails details) {
            return add(ProductOrigin.ONLINE, sourceKey, details);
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
    }
}

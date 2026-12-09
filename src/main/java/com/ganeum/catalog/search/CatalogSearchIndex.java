package com.ganeum.catalog.search;

import com.ganeum.catalog.repository.query.CatalogImportQueryRepository;
import com.ganeum.catalog.repository.query.CatalogSearchQueryRepository;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class CatalogSearchIndex {

    private final CatalogSearchQueryRepository catalogSearchQueryRepository;
    private final CatalogImportQueryRepository catalogImportQueryRepository;
    private final AtomicReference<IndexSnapshot> currentSnapshot =
            new AtomicReference<>(IndexSnapshot.build(null, List.of(), List.of()));

    @EventListener(ApplicationReadyEvent.class)
    public void buildOnStartup() {
        rebuild();
    }

    @Scheduled(initialDelay = 1, fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    public void rebuildIfCatalogChanged() {
        String latestVersion = catalogImportQueryRepository.findLatestVersion().orElse(null);
        if (!Objects.equals(currentSnapshot.get().catalogVersion(), latestVersion)) {
            rebuild();
        }
    }

    public synchronized void rebuild() {
        long startedAt = System.nanoTime();
        String catalogVersion = catalogImportQueryRepository.findLatestVersion().orElse(null);
        List<SearchableItem> items = catalogSearchQueryRepository.findActiveItems();
        List<SearchableProduct> products = catalogSearchQueryRepository.findActiveProducts();
        currentSnapshot
                .getAndSet(IndexSnapshot.build(catalogVersion, items, products))
                .release();
        log.info(
                "검색 인덱스를 만들었다: 카탈로그 {}, 품목 {}개, 상품 {}개, {}ms",
                catalogVersion,
                items.size(),
                products.size(),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt));
    }

    public List<SearchResult> search(String query, Long categoryId, int limit) {
        IndexSnapshot snapshot = retainCurrentSnapshot();
        try {
            return snapshot.search(query, categoryId, limit);
        } finally {
            snapshot.release();
        }
    }

    // 교체된 스냅숏은 진행 중인 검색이 모두 놓을 때 닫힌다.
    private IndexSnapshot retainCurrentSnapshot() {
        while (true) {
            IndexSnapshot snapshot = currentSnapshot.get();
            if (snapshot.tryRetain()) {
                return snapshot;
            }
        }
    }
}

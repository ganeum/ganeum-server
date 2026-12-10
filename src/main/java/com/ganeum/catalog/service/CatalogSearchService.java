package com.ganeum.catalog.service;

import com.ganeum.catalog.dto.SearchResponse;
import com.ganeum.catalog.repository.query.CatalogSearchQueryRepository;
import com.ganeum.catalog.repository.query.CatalogVersionQueryRepository;
import com.ganeum.catalog.search.SearchIndexSnapshot;
import com.ganeum.catalog.search.SearchableItem;
import com.ganeum.catalog.search.SearchableProduct;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class CatalogSearchService {

    private final CatalogSearchQueryRepository catalogSearchQueryRepository;
    private final CatalogVersionQueryRepository catalogVersionQueryRepository;
    private final AtomicReference<SearchIndexSnapshot> currentSnapshot =
            new AtomicReference<>(SearchIndexSnapshot.build(null, List.of(), List.of()));

    public SearchResponse search(String query, Long categoryId, int limit) {
        SearchIndexSnapshot snapshot = retainCurrentSnapshot();
        try {
            return new SearchResponse(snapshot.search(query, categoryId, limit));
        } finally {
            snapshot.release();
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void rebuildOnStartup() {
        rebuild();
    }

    @Scheduled(initialDelay = 1, fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    public void rebuildIfCatalogChanged() {
        String latestVersion = catalogVersionQueryRepository.findLatestVersion().orElse(null);
        if (!Objects.equals(currentSnapshot.get().catalogVersion(), latestVersion)) {
            rebuild();
        }
    }

    public synchronized void rebuild() {
        long startedAt = System.nanoTime();
        String catalogVersion =
                catalogVersionQueryRepository.findLatestVersion().orElse(null);
        List<SearchableItem> items = catalogSearchQueryRepository.findActiveItems();
        List<SearchableProduct> products = catalogSearchQueryRepository.findActiveProducts();
        currentSnapshot
                .getAndSet(SearchIndexSnapshot.build(catalogVersion, items, products))
                .release();
        log.info(
                "검색 인덱스를 만들었다: 카탈로그 {}, 품목 {}개, 상품 {}개, {}ms",
                catalogVersion,
                items.size(),
                products.size(),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt));
    }

    // 교체된 스냅숏은 진행 중인 검색이 모두 놓을 때 닫힌다.
    private SearchIndexSnapshot retainCurrentSnapshot() {
        while (true) {
            SearchIndexSnapshot snapshot = currentSnapshot.get();
            if (snapshot.tryRetain()) {
                return snapshot;
            }
        }
    }
}

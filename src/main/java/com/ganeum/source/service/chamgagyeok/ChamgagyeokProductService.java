package com.ganeum.source.service.chamgagyeok;

import com.ganeum.catalog.AmountUnit;
import com.ganeum.catalog.ProductDetails;
import com.ganeum.catalog.ProductEditor;
import com.ganeum.catalog.ProductEditor.SavedProduct;
import com.ganeum.catalog.ProductName;
import com.ganeum.catalog.ProductRegistry;
import com.ganeum.catalog.ProductSource;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.repository.bulk.OnlineGroupBulkRepository;
import com.ganeum.source.repository.query.ChamgagyeokQueryRepository;
import com.ganeum.source.repository.query.ChamgagyeokQueryRepository.ListedProduct;
import com.ganeum.source.repository.query.SourceItemQueryRepository;
import com.ganeum.source.repository.query.SourceItemQueryRepository.SourceItem;
import com.ganeum.source.service.SourceCollected;
import com.ganeum.source.service.online.OnlineGroupService;
import com.ganeum.source.service.reference.ReferenceService;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChamgagyeokProductService {

    private static final String SOURCE_KEY_PREFIX = "참가격:";
    private static final String NO_GRADE = "";

    // 마리, 단처럼 신선식품에만 쓰는 단위는 KAMIS로 판정하는 품목이라 넣지 않는다.
    private static final Map<String, AmountUnit> AMOUNT_UNITS = Map.of(
            "G", AmountUnit.G,
            "ML", AmountUnit.ML,
            "EA", AmountUnit.EA,
            "ME", AmountUnit.EA,
            "LO", AmountUnit.EA,
            "M0", AmountUnit.M);

    private final ChamgagyeokQueryRepository chamgagyeokQueryRepository;
    private final SourceItemQueryRepository sourceItemQueryRepository;
    private final OnlineGroupBulkRepository onlineGroupBulkRepository;
    private final OnlineGroupService onlineGroupService;
    private final ReferenceService referenceService;
    private final ProductRegistry productRegistry;

    @EventListener
    void syncAfterCollection(SourceCollected collected) {
        if (collected.source() == FetchSource.CHAMGAGYEOK_GOOD) {
            syncProducts();
        }
    }

    public void syncProducts() {
        Set<Long> changedItemIds = new TreeSet<>();
        productRegistry.change(editor -> syncProducts(editor, changedItemIds));
        referenceService.recalculateChangedItems(ProductSource.CHAMGAGYEOK, changedItemIds);
        // 다음 온라인 수집까지 미루면 승인할 묶음이 하루 동안 목록에서 사라진다.
        onlineGroupService.checkGroups();
    }

    private void syncProducts(ProductEditor editor, Set<Long> changedItemIds) {
        List<ListedProduct> listedProducts = chamgagyeokQueryRepository.findListedProducts();
        Map<String, List<SourceItem>> itemsByCode = sourceItemQueryRepository.findItemsByChamgagyeokCode();
        Set<String> savedSourceKeys = new HashSet<>();
        for (ListedProduct listedProduct : listedProducts) {
            Optional<SourceItem> item = findItem(listedProduct, itemsByCode);
            Optional<ProductDetails> details = item.flatMap(foundItem -> toDetails(listedProduct, foundItem));
            if (details.isPresent()) {
                SavedProduct product = editor.saveCatalogProduct(sourceKey(listedProduct), details.get());
                editor.link(product.id(), ProductSource.CHAMGAGYEOK, String.valueOf(listedProduct.goodId()), NO_GRADE);
                savedSourceKeys.add(sourceKey(listedProduct));
                if (product.changed()) {
                    changedItemIds.add(details.get().itemId());
                }
            }
        }
        // 품목과 이어지지 않은 상품을 남기면 관리자가 연결을 끊은 품목에 계속 보인다.
        editor.retireUnlistedProducts(SOURCE_KEY_PREFIX, savedSourceKeys);
        onlineGroupBulkRepository.recheckWaitingGroups(changedItemIds);
        log.info("참가격 상품 {}개를 카탈로그에 맞췄다: 상품이 바뀐 품목 {}개", savedSourceKeys.size(), changedItemIds.size());
    }

    private static Optional<SourceItem> findItem(
            ListedProduct listedProduct, Map<String, List<SourceItem>> itemsByCode) {
        List<SourceItem> items = itemsByCode.getOrDefault(listedProduct.subClassCode(), List.of());
        if (items.size() == 1) {
            return Optional.of(items.getFirst());
        }
        // 발효유는 g이면 떠먹는 요구르트, ml이면 마시는 요구르트다.
        Optional<SourceItem> itemOfSameUnit = items.stream()
                .filter(item -> item.compareUnit().equals(listedProduct.amountUnit()))
                .findFirst();
        if (!items.isEmpty() && itemOfSameUnit.isEmpty()) {
            log.warn("참가격 상품의 품목을 정하지 못했다: goodId={}, 단위={}", listedProduct.goodId(), listedProduct.amountUnit());
        }
        return itemOfSameUnit;
    }

    private static Optional<ProductDetails> toDetails(ListedProduct listedProduct, SourceItem item) {
        AmountUnit amountUnit = AMOUNT_UNITS.get(listedProduct.amountUnit());
        if (amountUnit == null) {
            log.warn("참가격에 모르는 용량 단위가 있다: goodId={}, 단위={}", listedProduct.goodId(), listedProduct.amountUnit());
            return Optional.empty();
        }
        ProductName productName = ProductName.of(listedProduct.name());
        return Optional.of(new ProductDetails(
                item.id(),
                listedProduct.name(),
                specLabelOf(productName, listedProduct, amountUnit),
                listedProduct.amount(),
                amountUnit,
                productName.packCount()));
    }

    // 「농심 육개장 사발면」처럼 이름에 규격이 없는 상품이 있다.
    private static String specLabelOf(ProductName productName, ListedProduct listedProduct, AmountUnit amountUnit) {
        if (productName.specLabel().isEmpty()) {
            return amountUnit.label(listedProduct.amount());
        }
        return productName.specLabel();
    }

    private static String sourceKey(ListedProduct listedProduct) {
        return SOURCE_KEY_PREFIX + listedProduct.goodId();
    }
}

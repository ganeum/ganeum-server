package com.ganeum.source.service.kamis;

import com.ganeum.catalog.ProductDetails;
import com.ganeum.catalog.ProductEditor;
import com.ganeum.catalog.ProductRegistry;
import com.ganeum.catalog.ProductSource;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.repository.query.KamisProductQueryRepository;
import com.ganeum.source.repository.query.KamisProductQueryRepository.KamisItemCode;
import com.ganeum.source.repository.query.KamisProductQueryRepository.KamisVariety;
import com.ganeum.source.repository.query.KamisProductQueryRepository.LinkedVariety;
import com.ganeum.source.service.SourceCollected;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/** 사람이 다듬은 이름은 고치지 않고, 철이 지나면 조사하지 않는 상품이 있어서 중지하지도 않는다. */
@Service
@RequiredArgsConstructor
public class KamisProductService {

    private static final String SOURCE_KEY_PREFIX = "KAMIS:";

    private final KamisProductQueryRepository kamisProductQueryRepository;
    private final ProductRegistry productRegistry;

    @EventListener
    void createAfterCollection(SourceCollected collected) {
        if (collected.source() == FetchSource.KAMIS_RETAIL) {
            createProducts();
        }
    }

    public void createProducts() {
        productRegistry.change(this::createProducts);
    }

    private void createProducts(ProductEditor editor) {
        List<KamisItemCode> itemCodes = kamisProductQueryRepository.findItemCodes();
        List<String> kamisItemCodes = itemCodes.stream()
                .map(itemCode -> itemCode.code().split("-")[1])
                .distinct()
                .toList();
        Map<String, Long> productIds = kamisProductQueryRepository.findProductIdsBySourceKey(SOURCE_KEY_PREFIX);
        Set<LinkedVariety> linkedVarieties = new HashSet<>(kamisProductQueryRepository.findLinkedVarieties());
        for (KamisVariety variety : kamisProductQueryRepository.findVarieties(kamisItemCodes)) {
            // KAMIS가 코드는 두고 품종 이름만 바꿀 때가 있어서, 이름으로 찾으면 같은 상품이 또 생긴다.
            if (linkedVarieties.contains(new LinkedVariety(codeOf(variety), gradeOf(variety)))) {
                continue;
            }
            itemCodes.stream().filter(itemCode -> includes(itemCode, variety)).forEach(itemCode -> {
                save(editor, productIds, itemCode, variety);
                linkedVarieties.add(new LinkedVariety(codeOf(variety), gradeOf(variety)));
            });
        }
    }

    private static boolean includes(KamisItemCode itemCode, KamisVariety variety) {
        String varietyCode = codeOf(variety);
        boolean isLinked = varietyCode.equals(itemCode.code()) || varietyCode.startsWith(itemCode.code() + "-");
        String excludedVarieties = Objects.requireNonNullElse(itemCode.excludedVarieties(), "");
        return isLinked && !Arrays.asList(excludedVarieties.split(";")).contains(variety.varietyName());
    }

    private static void save(
            ProductEditor editor, Map<String, Long> productIds, KamisItemCode itemCode, KamisVariety variety) {
        ProductRule rule = ProductRule.valueOf(itemCode.rule());
        String sourceKey = "%s%s-%s:%s"
                .formatted(SOURCE_KEY_PREFIX, variety.categoryCode(), variety.itemCode(), rule.labelOf(variety));
        // 등급만으로 나누는 품목은 품종이 달라도 한 상품이다.
        long productId = productIds.computeIfAbsent(
                sourceKey,
                key -> editor.saveCatalogProduct(key, toDetails(itemCode, variety, rule))
                        .id());
        editor.link(productId, ProductSource.KAMIS, codeOf(variety), gradeOf(variety));
    }

    private static ProductDetails toDetails(KamisItemCode itemCode, KamisVariety variety, ProductRule rule) {
        return new ProductDetails(
                itemCode.itemId(),
                rule.nameOf(itemCode.itemName(), variety),
                variety.unitSize().stripTrailingZeros().toPlainString() + variety.unit(),
                null,
                null,
                1);
    }

    private static String codeOf(KamisVariety variety) {
        return String.join("-", variety.categoryCode(), variety.itemCode(), variety.varietyCode());
    }

    private static String gradeOf(KamisVariety variety) {
        if (variety.gradeName().equals(KamisProductName.NO_GRADE)) {
            return "";
        }
        return variety.gradeName();
    }

    /** 이름은 item.kamis_product_rule의 CHECK와 같아야 한다. */
    private enum ProductRule {
        VARIETY {
            @Override
            Stream<String> parts(KamisVariety variety) {
                return Stream.of(variety.varietyName());
            }

            @Override
            String nameOf(String itemName, KamisVariety variety) {
                return KamisProductName.of(itemName, variety.varietyName(), KamisProductName.NO_GRADE);
            }
        },
        GRADE {
            @Override
            Stream<String> parts(KamisVariety variety) {
                return Stream.of(variety.gradeName());
            }

            @Override
            String nameOf(String itemName, KamisVariety variety) {
                return KamisProductName.of(itemName, "", variety.gradeName());
            }
        },
        VARIETY_GRADE {
            @Override
            Stream<String> parts(KamisVariety variety) {
                return Stream.of(variety.varietyName(), variety.gradeName());
            }

            @Override
            String nameOf(String itemName, KamisVariety variety) {
                return KamisProductName.of(itemName, variety.varietyName(), variety.gradeName());
            }
        };

        abstract Stream<String> parts(KamisVariety variety);

        abstract String nameOf(String itemName, KamisVariety variety);

        // 이관한 상품의 원천 키(KAMIS:500-4301:등심 1++등급)와 모양이 같아야 번호가 유지된다.
        String labelOf(KamisVariety variety) {
            return parts(variety)
                    .filter(part -> !part.equals(KamisProductName.NO_GRADE))
                    .distinct()
                    .collect(Collectors.joining(" "));
        }
    }
}

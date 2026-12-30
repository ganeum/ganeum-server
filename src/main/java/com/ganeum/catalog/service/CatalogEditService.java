package com.ganeum.catalog.service;

import com.ganeum.catalog.ItemPricingChanged;
import com.ganeum.catalog.dto.AdminCategoryResponse;
import com.ganeum.catalog.dto.AdminItemResponse;
import com.ganeum.catalog.dto.CategoryCreateRequest;
import com.ganeum.catalog.dto.CategoryUpdateRequest;
import com.ganeum.catalog.dto.CompareBasis;
import com.ganeum.catalog.dto.ItemAliasRequest;
import com.ganeum.catalog.dto.ItemCreateRequest;
import com.ganeum.catalog.dto.ItemSourceCodeCreateRequest;
import com.ganeum.catalog.dto.ItemSourceCodeUpdateRequest;
import com.ganeum.catalog.dto.ItemUpdateRequest;
import com.ganeum.catalog.entity.CatalogTargetType;
import com.ganeum.catalog.entity.Category;
import com.ganeum.catalog.entity.Item;
import com.ganeum.catalog.entity.ItemAlias;
import com.ganeum.catalog.entity.ItemSource;
import com.ganeum.catalog.entity.ItemSourceCode;
import com.ganeum.catalog.repository.command.CategoryRepository;
import com.ganeum.catalog.repository.command.ItemAliasRepository;
import com.ganeum.catalog.repository.command.ItemRepository;
import com.ganeum.catalog.repository.command.ItemSourceCodeRepository;
import com.ganeum.catalog.repository.query.AdminItemQueryRepository;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CatalogEditService {

    private final CatalogLock catalogLock;
    private final CategoryRepository categoryRepository;
    private final ItemRepository itemRepository;
    private final ItemAliasRepository itemAliasRepository;
    private final ItemSourceCodeRepository itemSourceCodeRepository;
    private final AdminItemQueryRepository adminItemQueryRepository;
    private final CatalogChangeRecorder catalogChangeRecorder;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public AdminItemResponse getItem(long itemId) {
        return adminItemQueryRepository.findItem(itemId).orElseThrow(CatalogEditService::notFound);
    }

    @Transactional
    public AdminCategoryResponse addCategory(long adminId, CategoryCreateRequest request) {
        catalogLock.acquire();
        long categoryId = nextId(categoryRepository.findFirstByOrderByIdDesc().map(Category::getId));
        Category category = categoryRepository.save(
                Category.create(categoryId, request.name(), request.order(), request.judgeSource()));
        catalogChangeRecorder.recordCreate(adminId, CatalogTargetType.CATEGORY, categoryId, category);
        return AdminCategoryResponse.from(category);
    }

    @Transactional
    public AdminCategoryResponse updateCategory(long adminId, long categoryId, CategoryUpdateRequest request) {
        catalogLock.acquire();
        Category category = categoryRepository.findById(categoryId).orElseThrow(CatalogEditService::notFound);
        String beforeValue = catalogChangeRecorder.snapshot(category);
        Optional.ofNullable(request.name()).ifPresent(category::rename);
        Optional.ofNullable(request.order()).ifPresent(category::changeChipOrder);
        Optional.ofNullable(request.retired()).ifPresent(category::changeRetired);
        catalogChangeRecorder.recordUpdate(adminId, CatalogTargetType.CATEGORY, categoryId, beforeValue, category);
        return AdminCategoryResponse.from(category);
    }

    @Transactional
    public AdminItemResponse addItem(long adminId, ItemCreateRequest request) {
        catalogLock.acquire();
        categoryRepository
                .findById(request.categoryId())
                .filter(category -> !category.isRetired())
                .orElseThrow(() -> new ApiException(ErrorCode.VALIDATION, "사용 중인 카테고리를 골라 주세요."));
        if (itemRepository.existsBySourceName(request.sourceName())) {
            throw new ApiException(ErrorCode.CONFLICT, "원본 이름이 같은 품목이 이미 있어요.");
        }
        long itemId = nextId(itemRepository.findFirstByOrderByIdDesc().map(Item::getId));
        Item newItem = Item.create(
                itemId,
                request.categoryId(),
                request.sourceName(),
                request.name(),
                request.judgeSource(),
                request.standardPack(),
                request.iconKey(),
                request.trendSource());
        changeCompareBasis(newItem, request.compare());
        Item item = itemRepository.save(newItem);
        catalogChangeRecorder.recordCreate(adminId, CatalogTargetType.ITEM, itemId, item);
        return getItem(itemId);
    }

    @Transactional
    public AdminItemResponse updateItem(long adminId, long itemId, ItemUpdateRequest request) {
        catalogLock.acquire();
        Item item = itemRepository.findById(itemId).orElseThrow(CatalogEditService::notFound);
        String beforeValue = catalogChangeRecorder.snapshot(item);
        Optional.ofNullable(request.name()).ifPresent(item::rename);
        Optional.ofNullable(request.compare()).ifPresent(compare -> changeCompareBasis(item, compare));
        Optional.ofNullable(request.iconKey()).ifPresent(item::changeIconKey);
        Optional.ofNullable(request.trendSource()).ifPresent(item::changeTrendSource);
        Optional.ofNullable(request.retired()).ifPresent(item::changeRetired);
        catalogChangeRecorder.recordUpdate(adminId, CatalogTargetType.ITEM, itemId, beforeValue, item);
        if (request.changesPricing()) {
            eventPublisher.publishEvent(new ItemPricingChanged(itemId));
        }
        return getItem(itemId);
    }

    @Transactional
    public AdminItemResponse addAlias(long adminId, long itemId, ItemAliasRequest request) {
        catalogLock.acquire();
        requireItem(itemId);
        if (itemAliasRepository.existsByItemIdAndAlias(itemId, request.alias())) {
            throw new ApiException(ErrorCode.CONFLICT, "이 품목에 이미 있는 별칭이에요.");
        }
        ItemAlias alias = itemAliasRepository.save(ItemAlias.create(itemId, request.alias()));
        catalogChangeRecorder.recordCreate(adminId, CatalogTargetType.ITEM_ALIAS, alias.getId(), alias);
        return getItem(itemId);
    }

    @Transactional
    public void deleteAlias(long adminId, long itemId, long aliasId) {
        catalogLock.acquire();
        ItemAlias alias =
                itemAliasRepository.findByIdAndItemId(aliasId, itemId).orElseThrow(CatalogEditService::notFound);
        itemAliasRepository.delete(alias);
        catalogChangeRecorder.recordDelete(adminId, CatalogTargetType.ITEM_ALIAS, aliasId, alias);
    }

    @Transactional
    public AdminItemResponse addSourceCode(long adminId, long itemId, ItemSourceCodeCreateRequest request) {
        catalogLock.acquire();
        requireItem(itemId);
        requireValidCode(request.source(), request.code());
        if (itemSourceCodeRepository
                .findByItemIdAndSourceAndCode(itemId, request.source(), request.code())
                .isPresent()) {
            throw duplicateSourceCode();
        }
        ItemSourceCode sourceCode = itemSourceCodeRepository.save(ItemSourceCode.create(
                itemId, request.source(), request.code(), request.note(), request.excludedVarieties()));
        catalogChangeRecorder.recordCreate(adminId, CatalogTargetType.ITEM_SOURCE_CODE, sourceCode.getId(), sourceCode);
        eventPublisher.publishEvent(new ItemPricingChanged(itemId));
        return getItem(itemId);
    }

    @Transactional
    public AdminItemResponse updateSourceCode(
            long adminId, long itemId, long sourceCodeId, ItemSourceCodeUpdateRequest request) {
        catalogLock.acquire();
        ItemSourceCode sourceCode = itemSourceCodeRepository
                .findByIdAndItemId(sourceCodeId, itemId)
                .orElseThrow(CatalogEditService::notFound);
        if (request.code() != null) {
            requireValidCode(sourceCode.getSource(), request.code());
            itemSourceCodeRepository
                    .findByItemIdAndSourceAndCode(itemId, sourceCode.getSource(), request.code())
                    .filter(sameCode -> !sameCode.getId().equals(sourceCodeId))
                    .ifPresent(sameCode -> {
                        throw duplicateSourceCode();
                    });
        }
        String beforeValue = catalogChangeRecorder.snapshot(sourceCode);
        Optional.ofNullable(request.code()).ifPresent(sourceCode::changeCode);
        Optional.ofNullable(request.note()).ifPresent(sourceCode::changeNote);
        Optional.ofNullable(request.excludedVarieties()).ifPresent(sourceCode::changeExcludedVarieties);
        catalogChangeRecorder.recordUpdate(
                adminId, CatalogTargetType.ITEM_SOURCE_CODE, sourceCodeId, beforeValue, sourceCode);
        eventPublisher.publishEvent(new ItemPricingChanged(itemId));
        return getItem(itemId);
    }

    // 지우지 않고 사용만 중지하므로 가장 큰 번호 다음은 쓴 적 없는 번호다.
    private static long nextId(Optional<Long> lastId) {
        return lastId.orElse(0L) + 1;
    }

    private static void changeCompareBasis(Item item, CompareBasis compare) {
        item.changeCompareBasis(compare.amount(), compare.unit(), compare.label());
    }

    private void requireItem(long itemId) {
        if (!itemRepository.existsById(itemId)) {
            throw notFound();
        }
    }

    private static void requireValidCode(ItemSource source, String code) {
        if (!source.isValidCode(code)) {
            throw new ApiException(ErrorCode.VALIDATION, "KAMIS 코드는 200-211이나 200-211-02처럼 적어 주세요.");
        }
    }

    private static ApiException notFound() {
        return new ApiException(ErrorCode.NOT_FOUND);
    }

    private static ApiException duplicateSourceCode() {
        return new ApiException(ErrorCode.CONFLICT, "이 품목에 이미 있는 원천 코드예요.");
    }
}

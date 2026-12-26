package com.ganeum.catalog.service;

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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CatalogEditService {

    private final CategoryRepository categoryRepository;
    private final ItemRepository itemRepository;
    private final ItemAliasRepository itemAliasRepository;
    private final ItemSourceCodeRepository itemSourceCodeRepository;
    private final AdminItemQueryRepository adminItemQueryRepository;
    private final CatalogChangeRecorder catalogChangeRecorder;

    @Transactional(readOnly = true)
    public AdminItemResponse getItem(long itemId) {
        return adminItemQueryRepository.findItem(itemId).orElseThrow(CatalogEditService::notFound);
    }

    @Transactional
    public AdminCategoryResponse addCategory(long adminId, CategoryCreateRequest request) {
        lockCatalog();
        long categoryId = nextId(categoryRepository.findFirstByOrderByIdDesc().map(Category::getId));
        Category category = categoryRepository.save(
                Category.create(categoryId, request.name(), request.order(), request.judgeSource()));
        catalogChangeRecorder.recordCreate(adminId, CatalogTargetType.CATEGORY, categoryId, category);
        return AdminCategoryResponse.from(category);
    }

    @Transactional
    public AdminCategoryResponse updateCategory(long adminId, long categoryId, CategoryUpdateRequest request) {
        lockCatalog();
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
        lockCatalog();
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
        lockCatalog();
        Item item = itemRepository.findById(itemId).orElseThrow(CatalogEditService::notFound);
        String beforeValue = catalogChangeRecorder.snapshot(item);
        Optional.ofNullable(request.name()).ifPresent(item::rename);
        Optional.ofNullable(request.compare()).ifPresent(compare -> changeCompareBasis(item, compare));
        Optional.ofNullable(request.iconKey()).ifPresent(item::changeIconKey);
        Optional.ofNullable(request.trendSource()).ifPresent(item::changeTrendSource);
        Optional.ofNullable(request.retired()).ifPresent(item::changeRetired);
        catalogChangeRecorder.recordUpdate(adminId, CatalogTargetType.ITEM, itemId, beforeValue, item);
        return getItem(itemId);
    }

    @Transactional
    public AdminItemResponse addAlias(long adminId, long itemId, ItemAliasRequest request) {
        lockCatalog();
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
        lockCatalog();
        ItemAlias alias =
                itemAliasRepository.findByIdAndItemId(aliasId, itemId).orElseThrow(CatalogEditService::notFound);
        itemAliasRepository.delete(alias);
        catalogChangeRecorder.recordDelete(adminId, CatalogTargetType.ITEM_ALIAS, aliasId, alias);
    }

    @Transactional
    public AdminItemResponse addSourceCode(long adminId, long itemId, ItemSourceCodeCreateRequest request) {
        lockCatalog();
        requireItem(itemId);
        if (itemSourceCodeRepository
                .findByItemIdAndSourceAndCode(itemId, request.source(), request.code())
                .isPresent()) {
            throw duplicateSourceCode();
        }
        ItemSourceCode sourceCode = itemSourceCodeRepository.save(ItemSourceCode.create(
                itemId, request.source(), request.code(), request.note(), request.excludedVarieties()));
        catalogChangeRecorder.recordCreate(adminId, CatalogTargetType.ITEM_SOURCE_CODE, sourceCode.getId(), sourceCode);
        return getItem(itemId);
    }

    @Transactional
    public AdminItemResponse updateSourceCode(
            long adminId, long itemId, long sourceCodeId, ItemSourceCodeUpdateRequest request) {
        lockCatalog();
        ItemSourceCode sourceCode = itemSourceCodeRepository
                .findByIdAndItemId(sourceCodeId, itemId)
                .orElseThrow(CatalogEditService::notFound);
        if (request.code() != null) {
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
        return getItem(itemId);
    }

    // 카탈로그 수정을 한 번에 하나씩만 처리한다. 동시에 처리하면 새 번호가 겹치고 변경 기록의 바꾸기 전 값이 틀릴 수 있다.
    // 첫 카테고리는 지워지지 않으므로 이 행을 잠근다. catalog_version은 UPDATE 권한을 회수할 표라서 잠글 수 없다.
    // 잠그기 전에 다른 조회를 하면 그 시점의 값을 계속 읽게 되므로, 트랜잭션에서 가장 먼저 불러야 한다.
    private void lockCatalog() {
        categoryRepository
                .findFirstByOrderById()
                .orElseThrow(() -> new ApiException(ErrorCode.DATA_UNAVAILABLE, "카탈로그를 먼저 이관해 주세요."));
    }

    // 품목과 카테고리는 지우지 않고 사용을 중지하므로, 가장 큰 번호 다음은 한 번도 쓰지 않은 번호다.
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

    private static ApiException notFound() {
        return new ApiException(ErrorCode.NOT_FOUND);
    }

    private static ApiException duplicateSourceCode() {
        return new ApiException(ErrorCode.CONFLICT, "이 품목에 이미 있는 원천 코드예요.");
    }
}

package com.ganeum.bookmark.service;

import com.ganeum.bookmark.dto.BookmarkAddResult;
import com.ganeum.bookmark.dto.BookmarkItemRequest;
import com.ganeum.bookmark.dto.BookmarkProductRequest;
import com.ganeum.bookmark.dto.BookmarkResponse;
import com.ganeum.bookmark.dto.BookmarkSize;
import com.ganeum.bookmark.dto.BookmarkType;
import com.ganeum.bookmark.entity.BookmarkItem;
import com.ganeum.bookmark.entity.BookmarkProduct;
import com.ganeum.bookmark.repository.command.BookmarkItemRepository;
import com.ganeum.bookmark.repository.command.BookmarkProductRepository;
import com.ganeum.bookmark.repository.query.BookmarkItemTarget;
import com.ganeum.bookmark.repository.query.BookmarkProductTarget;
import com.ganeum.bookmark.repository.query.BookmarkTargetQueryRepository;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

// 트랜잭션으로 묶지 않는다. 묶으면 유일 키 위반 뒤의 재조회가 500이 되고, 다른 요청이 방금 커밋한 행도 못 읽는다.
@Service
@RequiredArgsConstructor
public class BookmarkService {

    private final BookmarkTargetQueryRepository bookmarkTargetQueryRepository;
    private final BookmarkItemRepository bookmarkItemRepository;
    private final BookmarkProductRepository bookmarkProductRepository;
    private final Clock clock;

    public BookmarkAddResult addItem(long accountId, BookmarkItemRequest request) {
        BookmarkItemTarget item = bookmarkTargetQueryRepository
                .findActiveItem(request.itemId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        BookmarkSize size = request.size();
        int quantity = request.quantityOrDefault();
        try {
            BookmarkItem saved = bookmarkItemRepository.save(
                    BookmarkItem.create(accountId, item.id(), size.amount(), size.unit(), quantity, now()));
            return new BookmarkAddResult(true, itemResponse(saved, item));
        } catch (DataIntegrityViolationException exception) {
            BookmarkItem existing = bookmarkItemRepository
                    .findByAccountIdAndItemIdAndSizeAmountAndSizeUnitAndQuantity(
                            accountId, item.id(), size.amount(), size.unit(), quantity)
                    .orElseThrow(() -> exception);
            return new BookmarkAddResult(false, itemResponse(existing, item));
        }
    }

    public BookmarkAddResult addProduct(long accountId, BookmarkProductRequest request) {
        BookmarkProductTarget product = bookmarkTargetQueryRepository
                .findActiveProduct(request.productId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        int quantity = request.quantityOrDefault();
        try {
            BookmarkProduct saved =
                    bookmarkProductRepository.save(BookmarkProduct.create(accountId, product.id(), quantity, now()));
            return new BookmarkAddResult(true, productResponse(saved, product));
        } catch (DataIntegrityViolationException exception) {
            BookmarkProduct existing = bookmarkProductRepository
                    .findByAccountIdAndProductIdAndQuantity(accountId, product.id(), quantity)
                    .orElseThrow(() -> exception);
            return new BookmarkAddResult(false, productResponse(existing, product));
        }
    }

    // DATETIME(3)이 밀리초 아래를 반올림해서, 미리 잘라야 응답 값과 저장된 값이 같다.
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    private static BookmarkResponse itemResponse(BookmarkItem bookmark, BookmarkItemTarget item) {
        return new BookmarkResponse(
                BookmarkType.ITEM,
                bookmark.getId(),
                BookmarkLabel.ofItem(
                        item.name(),
                        item.compareUnit(),
                        item.compareLabel(),
                        bookmark.getSizeAmount(),
                        bookmark.getSizeUnit(),
                        bookmark.getQuantity()),
                new BookmarkResponse.ItemSummary(item.id(), item.name(), item.iconKey()),
                null,
                BookmarkSize.of(bookmark.getSizeAmount(), bookmark.getSizeUnit()),
                bookmark.getQuantity(),
                false,
                bookmark.getCreatedAt());
    }

    private static BookmarkResponse productResponse(BookmarkProduct bookmark, BookmarkProductTarget product) {
        return new BookmarkResponse(
                BookmarkType.PRODUCT,
                bookmark.getId(),
                BookmarkLabel.ofProduct(product.name(), bookmark.getQuantity()),
                new BookmarkResponse.ItemSummary(product.itemId(), product.itemName(), product.itemIconKey()),
                new BookmarkResponse.ProductSummary(product.id(), product.name()),
                productSize(product),
                bookmark.getQuantity(),
                false,
                bookmark.getCreatedAt());
    }

    private static BookmarkSize productSize(BookmarkProductTarget product) {
        if (product.amount() == null) {
            return null;
        }
        return BookmarkSize.of(product.amount(), product.amountUnit());
    }
}

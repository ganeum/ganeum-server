package com.ganeum.bookmark.service;

import com.ganeum.bookmark.dto.BookmarkAddResult;
import com.ganeum.bookmark.dto.BookmarkCursor;
import com.ganeum.bookmark.dto.BookmarkItemRequest;
import com.ganeum.bookmark.dto.BookmarkListResponse;
import com.ganeum.bookmark.dto.BookmarkProductRequest;
import com.ganeum.bookmark.dto.BookmarkResponse;
import com.ganeum.bookmark.dto.BookmarkSize;
import com.ganeum.bookmark.dto.BookmarkType;
import com.ganeum.bookmark.entity.BookmarkItem;
import com.ganeum.bookmark.entity.BookmarkProduct;
import com.ganeum.bookmark.repository.command.BookmarkItemRepository;
import com.ganeum.bookmark.repository.command.BookmarkProductRepository;
import com.ganeum.bookmark.repository.query.BookmarkDetail;
import com.ganeum.bookmark.repository.query.BookmarkItemTarget;
import com.ganeum.bookmark.repository.query.BookmarkProductTarget;
import com.ganeum.bookmark.repository.query.BookmarkQueryRepository;
import com.ganeum.bookmark.repository.query.BookmarkTargetQueryRepository;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

// 트랜잭션으로 묶지 않는다. 묶으면 유일 키 위반 뒤의 재조회가 500이 되고, 다른 요청이 방금 커밋한 행도 못 읽는다.
@Service
@RequiredArgsConstructor
public class BookmarkService {

    private final BookmarkTargetQueryRepository bookmarkTargetQueryRepository;
    private final BookmarkQueryRepository bookmarkQueryRepository;
    private final BookmarkItemRepository bookmarkItemRepository;
    private final BookmarkProductRepository bookmarkProductRepository;
    private final Clock clock;

    // 한 개 더 읽어서 다음 페이지가 있는지 안다.
    public BookmarkListResponse getBookmarks(long accountId, String cursor, int limit) {
        List<BookmarkDetail> fetchedBookmarks =
                bookmarkQueryRepository.findPage(accountId, BookmarkCursor.decode(cursor), limit + 1);
        if (fetchedBookmarks.size() <= limit) {
            return new BookmarkListResponse(toResponses(fetchedBookmarks), null);
        }
        List<BookmarkDetail> pageBookmarks = fetchedBookmarks.subList(0, limit);
        BookmarkDetail lastBookmark = pageBookmarks.getLast();
        BookmarkCursor nextCursor =
                new BookmarkCursor(lastBookmark.createdAt(), lastBookmark.type(), lastBookmark.id());
        return new BookmarkListResponse(toResponses(pageBookmarks), nextCursor.encode());
    }

    public BookmarkAddResult addItem(long accountId, BookmarkItemRequest request) {
        BookmarkItemTarget item = bookmarkTargetQueryRepository
                .findActiveItem(request.itemId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        BookmarkSize size = request.size();
        int quantity = request.quantityOrDefault();
        try {
            BookmarkItem saved = bookmarkItemRepository.save(
                    BookmarkItem.create(accountId, item.id(), size.amount(), size.unit(), quantity, now()));
            return new BookmarkAddResult(true, toResponse(itemDetail(saved, item)));
        } catch (DataIntegrityViolationException exception) {
            BookmarkItem existing = bookmarkItemRepository
                    .findByAccountIdAndItemIdAndSizeAmountAndSizeUnitAndQuantity(
                            accountId, item.id(), size.amount(), size.unit(), quantity)
                    .orElseThrow(() -> exception);
            return new BookmarkAddResult(false, toResponse(itemDetail(existing, item)));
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
            return new BookmarkAddResult(true, toResponse(productDetail(saved, product)));
        } catch (DataIntegrityViolationException exception) {
            BookmarkProduct existing = bookmarkProductRepository
                    .findByAccountIdAndProductIdAndQuantity(accountId, product.id(), quantity)
                    .orElseThrow(() -> exception);
            return new BookmarkAddResult(false, toResponse(productDetail(existing, product)));
        }
    }

    public void deleteItem(long accountId, long bookmarkId) {
        BookmarkItem bookmark =
                bookmarkItemRepository.findById(bookmarkId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (!bookmark.isOwnedBy(accountId)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        bookmarkItemRepository.delete(bookmark);
    }

    public void deleteProduct(long accountId, long bookmarkId) {
        BookmarkProduct bookmark =
                bookmarkProductRepository.findById(bookmarkId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (!bookmark.isOwnedBy(accountId)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        bookmarkProductRepository.delete(bookmark);
    }

    // DATETIME(3)이 밀리초 아래를 반올림해서, 미리 잘라야 응답 값과 저장된 값이 같다.
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    private static BookmarkDetail itemDetail(BookmarkItem bookmark, BookmarkItemTarget item) {
        return new BookmarkDetail(
                BookmarkType.ITEM,
                bookmark.getId(),
                item.id(),
                item.name(),
                item.iconKey(),
                item.compareUnit(),
                item.compareLabel(),
                null,
                null,
                bookmark.getSizeAmount(),
                bookmark.getSizeUnit(),
                bookmark.getQuantity(),
                false,
                bookmark.getCreatedAt());
    }

    private static BookmarkDetail productDetail(BookmarkProduct bookmark, BookmarkProductTarget product) {
        return new BookmarkDetail(
                BookmarkType.PRODUCT,
                bookmark.getId(),
                product.itemId(),
                product.itemName(),
                product.itemIconKey(),
                null,
                null,
                product.id(),
                product.name(),
                product.amount(),
                product.amountUnit(),
                bookmark.getQuantity(),
                false,
                bookmark.getCreatedAt());
    }

    private static List<BookmarkResponse> toResponses(List<BookmarkDetail> bookmarks) {
        return bookmarks.stream().map(BookmarkService::toResponse).toList();
    }

    private static BookmarkResponse toResponse(BookmarkDetail bookmark) {
        BookmarkResponse.ItemSummary item =
                new BookmarkResponse.ItemSummary(bookmark.itemId(), bookmark.itemName(), bookmark.itemIconKey());
        if (bookmark.type() == BookmarkType.ITEM) {
            return new BookmarkResponse(
                    BookmarkType.ITEM,
                    bookmark.id(),
                    BookmarkLabel.ofItem(
                            bookmark.itemName(),
                            bookmark.compareUnit(),
                            bookmark.compareLabel(),
                            bookmark.sizeAmount(),
                            bookmark.sizeUnit(),
                            bookmark.quantity()),
                    item,
                    null,
                    BookmarkSize.of(bookmark.sizeAmount(), bookmark.sizeUnit()),
                    bookmark.quantity(),
                    bookmark.retired(),
                    bookmark.createdAt());
        }
        return new BookmarkResponse(
                BookmarkType.PRODUCT,
                bookmark.id(),
                BookmarkLabel.ofProduct(bookmark.productName(), bookmark.quantity()),
                item,
                new BookmarkResponse.ProductSummary(bookmark.productId(), bookmark.productName()),
                productSize(bookmark),
                bookmark.quantity(),
                bookmark.retired(),
                bookmark.createdAt());
    }

    private static BookmarkSize productSize(BookmarkDetail bookmark) {
        if (bookmark.sizeAmount() == null) {
            return null;
        }
        return BookmarkSize.of(bookmark.sizeAmount(), bookmark.sizeUnit());
    }
}

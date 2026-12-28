package com.ganeum.bookmark.service;

import com.ganeum.bookmark.dto.BookmarkAddResult;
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
import com.ganeum.bookmark.repository.query.BookmarkItemDetail;
import com.ganeum.bookmark.repository.query.BookmarkItemTarget;
import com.ganeum.bookmark.repository.query.BookmarkProductDetail;
import com.ganeum.bookmark.repository.query.BookmarkProductTarget;
import com.ganeum.bookmark.repository.query.BookmarkQueryRepository;
import com.ganeum.bookmark.repository.query.BookmarkTargetQueryRepository;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.ganeum.global.pagination.IdCursor;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.resilience.annotation.Retryable;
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

    public BookmarkListResponse getItems(long accountId, String cursor, int limit) {
        List<BookmarkResponse> fetchedBookmarks =
                bookmarkQueryRepository.findItems(accountId, IdCursor.decode(cursor), limit + 1).stream()
                        .map(BookmarkService::toResponse)
                        .toList();
        return toListResponse(fetchedBookmarks, limit);
    }

    public BookmarkListResponse getProducts(long accountId, String cursor, int limit) {
        List<BookmarkResponse> fetchedBookmarks =
                bookmarkQueryRepository.findProducts(accountId, IdCursor.decode(cursor), limit + 1).stream()
                        .map(BookmarkService::toResponse)
                        .toList();
        return toListResponse(fetchedBookmarks, limit);
    }

    // 북마크를 지운 직후 같은 북마크를 추가하는 요청이 동시에 오면, 유일 키를 검사하며 건 잠금끼리 서로를 기다리다 교착이 난다.
    // 취소된 요청을 다시 실행하면 먼저 추가된 북마크를 찾아 돌려준다.
    @Retryable(includes = PessimisticLockingFailureException.class, delay = 50, jitter = 25)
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

    // addItem과 같은 이유로 다시 실행한다.
    @Retryable(includes = PessimisticLockingFailureException.class, delay = 50, jitter = 25)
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
        bookmarkItemRepository.deleteByIdAndAccountId(bookmarkId, accountId);
    }

    public void deleteProduct(long accountId, long bookmarkId) {
        BookmarkProduct bookmark =
                bookmarkProductRepository.findById(bookmarkId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (!bookmark.isOwnedBy(accountId)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        bookmarkProductRepository.deleteByIdAndAccountId(bookmarkId, accountId);
    }

    // DATETIME(3)이 밀리초 아래를 반올림해서, 미리 잘라야 응답 값과 저장된 값이 같다.
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    // 한 개 더 읽어 와서 다음 페이지가 있는지 안다.
    private static BookmarkListResponse toListResponse(List<BookmarkResponse> fetchedBookmarks, int limit) {
        if (fetchedBookmarks.size() <= limit) {
            return new BookmarkListResponse(fetchedBookmarks, null);
        }
        List<BookmarkResponse> pageBookmarks = fetchedBookmarks.subList(0, limit);
        return new BookmarkListResponse(
                pageBookmarks, IdCursor.encode(pageBookmarks.getLast().id()));
    }

    private static BookmarkItemDetail itemDetail(BookmarkItem bookmark, BookmarkItemTarget item) {
        return new BookmarkItemDetail(
                bookmark.getId(),
                item.id(),
                item.name(),
                item.iconKey(),
                item.compareUnit(),
                item.compareLabel(),
                bookmark.getSizeAmount(),
                bookmark.getSizeUnit(),
                bookmark.getQuantity(),
                false,
                bookmark.getCreatedAt());
    }

    private static BookmarkProductDetail productDetail(BookmarkProduct bookmark, BookmarkProductTarget product) {
        return new BookmarkProductDetail(
                bookmark.getId(),
                product.id(),
                product.name(),
                product.amount(),
                product.amountUnit(),
                product.itemId(),
                product.itemName(),
                product.itemIconKey(),
                bookmark.getQuantity(),
                false,
                bookmark.getCreatedAt());
    }

    private static BookmarkResponse toResponse(BookmarkItemDetail bookmark) {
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
                new BookmarkResponse.ItemSummary(bookmark.itemId(), bookmark.itemName(), bookmark.itemIconKey()),
                null,
                BookmarkSize.of(bookmark.sizeAmount(), bookmark.sizeUnit()),
                bookmark.quantity(),
                bookmark.retired(),
                bookmark.createdAt());
    }

    private static BookmarkResponse toResponse(BookmarkProductDetail bookmark) {
        return new BookmarkResponse(
                BookmarkType.PRODUCT,
                bookmark.id(),
                BookmarkLabel.ofProduct(bookmark.productName(), bookmark.quantity()),
                new BookmarkResponse.ItemSummary(bookmark.itemId(), bookmark.itemName(), bookmark.itemIconKey()),
                new BookmarkResponse.ProductSummary(bookmark.productId(), bookmark.productName()),
                productSize(bookmark),
                bookmark.quantity(),
                bookmark.retired(),
                bookmark.createdAt());
    }

    private static BookmarkSize productSize(BookmarkProductDetail bookmark) {
        if (bookmark.amount() == null) {
            return null;
        }
        return BookmarkSize.of(bookmark.amount(), bookmark.amountUnit());
    }
}

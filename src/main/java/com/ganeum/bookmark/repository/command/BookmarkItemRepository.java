package com.ganeum.bookmark.repository.command;

import com.ganeum.bookmark.entity.BookmarkItem;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface BookmarkItemRepository extends JpaRepository<BookmarkItem, Long> {

    Optional<BookmarkItem> findByAccountIdAndItemIdAndSizeAmountAndSizeUnitAndQuantity(
            long accountId, long itemId, BigDecimal sizeAmount, String sizeUnit, int quantity);

    // @Query를 빼면 행을 읽어서 하나씩 지우므로, 같은 북마크를 동시에 지울 때 예외가 난다.
    @Transactional
    @Modifying
    @Query("DELETE FROM BookmarkItem bookmark WHERE bookmark.id = :id AND bookmark.accountId = :accountId")
    void deleteByIdAndAccountId(long id, long accountId);

    // 회원에게 이미 있는 북마크는 유일 키에 걸린다. IGNORE는 그 행만 건너뛰고 나머지를 옮긴다.
    // 건너뛴 행은 비회원 계정에 남으므로 이어서 deleteAllByAccountId로 지운다.
    @Modifying
    @Query(
            value = "UPDATE IGNORE bookmark_item SET account_id = :memberAccountId WHERE account_id = :guestAccountId",
            nativeQuery = true)
    void moveExceptDuplicates(long guestAccountId, long memberAccountId);

    @Modifying
    @Query("DELETE FROM BookmarkItem bookmark WHERE bookmark.accountId = :accountId")
    void deleteAllByAccountId(long accountId);
}

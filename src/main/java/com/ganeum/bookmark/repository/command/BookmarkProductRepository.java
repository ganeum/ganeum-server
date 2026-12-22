package com.ganeum.bookmark.repository.command;

import com.ganeum.bookmark.entity.BookmarkProduct;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface BookmarkProductRepository extends JpaRepository<BookmarkProduct, Long> {

    Optional<BookmarkProduct> findByAccountIdAndProductIdAndQuantity(long accountId, long productId, int quantity);

    // @Query를 빼면 행을 읽어서 하나씩 지우므로, 같은 북마크를 동시에 지울 때 예외가 난다.
    @Transactional
    @Modifying
    @Query("DELETE FROM BookmarkProduct bookmark WHERE bookmark.id = :id AND bookmark.accountId = :accountId")
    void deleteByIdAndAccountId(long id, long accountId);
}

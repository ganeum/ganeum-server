package com.ganeum.bookmark.repository.command;

import com.ganeum.bookmark.entity.BookmarkProduct;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookmarkProductRepository extends JpaRepository<BookmarkProduct, Long> {

    Optional<BookmarkProduct> findByAccountIdAndProductIdAndQuantity(long accountId, long productId, int quantity);
}

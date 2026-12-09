package com.ganeum.catalog.repository;

import com.ganeum.catalog.entity.Item;
import com.ganeum.catalog.repository.projection.ItemProductCount;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ItemRepository extends JpaRepository<Item, Long> {

    @Query("""
            select i from Item i
            where i.retired = false
              and i.id > :afterId
              and (:categoryId is null or i.categoryId = :categoryId)
            order by i.id
            """)
    List<Item> findPage(@Param("categoryId") Long categoryId, @Param("afterId") long afterId, Limit limit);

    // product 엔티티가 아직 없어서 SQL로 센다. 상품이 없는 품목은 행이 없다.
    @Query(value = """
            select p.item_id as itemId, count(*) as productCount
            from product p
            where not p.retired and p.item_id in (:itemIds)
            group by p.item_id
            """, nativeQuery = true)
    List<ItemProductCount> countProducts(@Param("itemIds") Collection<Long> itemIds);
}

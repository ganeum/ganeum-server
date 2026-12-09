package com.ganeum.catalog.repository;

import com.ganeum.catalog.entity.Category;
import com.ganeum.catalog.repository.projection.CategoryItemCount;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    @Query(value = """
            select c.id as id, c.name as name, c.chip_order as chipOrder, count(i.id) as itemCount
            from category c
              left join item i on i.category_id = c.id and not i.retired
            where not c.retired
            group by c.id, c.name, c.chip_order
            order by c.chip_order
            """, nativeQuery = true)
    List<CategoryItemCount> findActiveWithItemCount();
}

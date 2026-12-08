package com.ganeum.catalog.repository;

/** {@link CategoryRepository#findActiveWithItemCount()}의 한 행. 쿼리의 칼럼 별칭이 필드 이름과 같아야 한다. */
public record CategoryItemCount(long id, String name, int chipOrder, long itemCount) {}

package com.ganeum.catalog.service;

import com.ganeum.catalog.dto.CategoryListResponse;
import com.ganeum.catalog.repository.query.CategoryQueryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryQueryRepository categoryQueryRepository;

    @Transactional(readOnly = true)
    public CategoryListResponse getCategories() {
        return new CategoryListResponse(categoryQueryRepository.findActiveWithItemCount());
    }
}

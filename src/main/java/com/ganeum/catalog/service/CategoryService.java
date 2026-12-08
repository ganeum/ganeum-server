package com.ganeum.catalog.service;

import com.ganeum.catalog.dto.CategoryListResponse;
import com.ganeum.catalog.dto.CategoryResponse;
import com.ganeum.catalog.repository.CategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;

    @Transactional(readOnly = true)
    public CategoryListResponse getCategories() {
        return new CategoryListResponse(categoryRepository.findActiveWithItemCount().stream()
                .map(CategoryResponse::from)
                .toList());
    }
}

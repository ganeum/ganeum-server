package com.ganeum.catalog.service;

import com.ganeum.catalog.repository.command.CategoryRepository;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
class CatalogLock {

    private final CategoryRepository categoryRepository;

    // 카탈로그를 한 번에 하나씩만 고치게 한다. 트랜잭션에서 가장 먼저 불러야 최신 값을 읽는다.
    @Transactional(propagation = Propagation.MANDATORY)
    public void acquire() {
        categoryRepository
                .findFirstByOrderById()
                .orElseThrow(() -> new ApiException(ErrorCode.DATA_UNAVAILABLE, "카탈로그를 먼저 이관해 주세요."));
    }
}

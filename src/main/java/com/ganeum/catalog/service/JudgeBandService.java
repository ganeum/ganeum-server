package com.ganeum.catalog.service;

import com.ganeum.catalog.JudgeBand;
import com.ganeum.catalog.JudgeBands;
import com.ganeum.catalog.ProductSource;
import com.ganeum.catalog.repository.query.ItemReferenceQueryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
class JudgeBandService implements JudgeBands {

    private final ItemReferenceQueryRepository itemReferenceQueryRepository;

    @Override
    public JudgeBand find(long itemId, ProductSource source) {
        return new JudgeBand(
                itemReferenceQueryRepository.findBandPercent(itemId, source).orElse(source.getDefaultBandPercent()));
    }
}

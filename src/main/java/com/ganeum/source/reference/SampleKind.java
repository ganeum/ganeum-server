package com.ganeum.source.reference;

import lombok.RequiredArgsConstructor;

/** 이름은 product_reference와 item_reference의 sample_kind CHECK와 같아야 한다. */
@RequiredArgsConstructor
public enum SampleKind {
    STORES(30),
    POSTS(5),
    MARKETS(0),
    REGIONS(0);

    private final int enoughCount;

    public boolean isFew(int sampleCount) {
        return sampleCount < enoughCount;
    }
}

package com.ganeum.source.reference;

import lombok.RequiredArgsConstructor;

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

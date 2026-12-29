package com.ganeum.source.service;

import com.ganeum.source.entity.FetchSource;

public interface SourceCollector {

    FetchSource source();

    /** 같은 조건으로 여러 번 불러도 행이 늘지 않아야 한다. */
    void collect(FetchParams params, FetchProgress progress);
}

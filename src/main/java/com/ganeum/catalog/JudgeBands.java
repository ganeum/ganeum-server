package com.ganeum.catalog;

public interface JudgeBands {

    /** 품목에서 구한 폭이 없으면 출처의 기본 폭을 돌려준다. */
    JudgeBand find(long itemId, ProductSource source);
}

package com.ganeum.catalog.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ProductOrigin {
    CATALOG(1),
    ONLINE(1_000_000);

    private final long firstId;
}

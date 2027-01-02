package com.ganeum.account.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Plan {
    FREE(20),
    PREMIUM(200);

    private final int ganeumiTurnsPerDay;
}

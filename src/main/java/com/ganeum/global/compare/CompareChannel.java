package com.ganeum.global.compare;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 이름은 account.default_channel에 저장하는 값과 같아야 한다. */
@Getter
@RequiredArgsConstructor
public enum CompareChannel {
    OFFLINE("대형마트, 슈퍼"),
    ONLINE("온라인"),
    ALL("전체");

    private final String displayName;
}

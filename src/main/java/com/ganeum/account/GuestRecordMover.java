package com.ganeum.account;

/**
 * 비회원 때 남긴 기록을 회원 계정으로 옮긴다. 계정에 딸린 기록을 저장하는 모듈마다 하나씩 구현한다.
 * 구현을 빠뜨리면 비회원 계정만 지워지고 그 기록은 주인 없이 남는다.
 */
public interface GuestRecordMover {

    /** 비회원 계정을 지우는 트랜잭션 안에서 불린다. 끝나면 guestAccountId의 기록이 남아 있지 않아야 한다. */
    void moveGuestRecords(long guestAccountId, long memberAccountId);
}

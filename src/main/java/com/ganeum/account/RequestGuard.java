package com.ganeum.account;

public interface RequestGuard {

    void rejectDuplicate(long accountId, String idempotencyKey, String endpoint);

    int countUse(long accountId, UsageKind kind, int dailyLimit);
}

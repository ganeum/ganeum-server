package com.ganeum.account.repository.command;

import com.ganeum.account.UsageKind;
import com.ganeum.account.entity.DailyUsage;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface DailyUsageRepository extends JpaRepository<DailyUsage, Long> {

    @Modifying
    @Query(
            nativeQuery = true,
            value = "INSERT INTO daily_usage (account_id, usage_date, kind, used)"
                    + " VALUES (:accountId, :usageDate, :#{#kind.name()}, 1) ON DUPLICATE KEY UPDATE used = used + 1")
    void increase(long accountId, LocalDate usageDate, UsageKind kind);

    @Query("SELECT usage.used FROM DailyUsage usage"
            + " WHERE usage.accountId = :accountId AND usage.usageDate = :usageDate AND usage.kind = :kind")
    int findUsed(long accountId, LocalDate usageDate, UsageKind kind);
}

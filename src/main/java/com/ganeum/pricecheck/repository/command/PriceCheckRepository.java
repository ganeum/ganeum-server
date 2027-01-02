package com.ganeum.pricecheck.repository.command;

import com.ganeum.pricecheck.entity.PriceCheck;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PriceCheckRepository extends JpaRepository<PriceCheck, Long> {

    // deleteById는 그사이 지워진 행이면 실패한다.
    @Modifying
    @Query("DELETE FROM PriceCheck priceCheck WHERE priceCheck.id = :id")
    void deleteSavedCheck(long id);

    @Modifying
    @Query("DELETE FROM PriceCheck priceCheck WHERE priceCheck.accountId = :accountId")
    void deleteAllByAccountId(long accountId);
}

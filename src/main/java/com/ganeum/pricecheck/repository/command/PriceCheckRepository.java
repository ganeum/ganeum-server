package com.ganeum.pricecheck.repository.command;

import com.ganeum.pricecheck.entity.PriceCheck;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceCheckRepository extends JpaRepository<PriceCheck, Long> {}

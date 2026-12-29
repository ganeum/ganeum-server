package com.ganeum.source.online;

import com.ganeum.catalog.AmountUnit;
import java.math.BigDecimal;

/** @param amount 전체 용량이 아니라 한 개 용량 */
public record ListingName(String cleanName, String displayName, BigDecimal amount, AmountUnit unit, int packCount) {}

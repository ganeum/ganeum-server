package com.ganeum.catalog;

import java.math.BigDecimal;

/** @param amount 한 개 용량이 아니라 전체 용량 */
public record ProductDetails(
        long itemId, String name, String specLabel, BigDecimal amount, AmountUnit amountUnit, int packCount) {}

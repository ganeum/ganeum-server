package com.ganeum.pricecheck.service;

import com.ganeum.pricecheck.dto.PriceCheckRequest;
import com.ganeum.pricecheck.dto.PriceCheckResponse;
import java.math.BigDecimal;

record JudgedPrice(
        PriceCheckRequest request, PriceCheckResponse response, BigDecimal userUnitPrice, BigDecimal basisUnitPrice) {}

package com.ganeum.pricecheck.service;

import com.ganeum.pricecheck.dto.PriceCheckRequest;

public record ChoiceState(PriceCheckRequest request, Long referenceCheckId) {}

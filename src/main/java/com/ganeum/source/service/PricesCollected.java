package com.ganeum.source.service;

import com.ganeum.source.entity.FetchSource;

public record PricesCollected(FetchSource source, long fetchId, FetchParams params) {}

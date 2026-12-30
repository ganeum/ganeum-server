package com.ganeum.catalog.dto;

import java.time.LocalDate;
import java.util.List;

public record ProductPriceResponse(
        long id,
        String name,
        String size,
        Integer unitPrice,
        Integer price,
        Integer stores,
        boolean fewSamples,
        List<String> sources,
        LocalDate asOf) {}

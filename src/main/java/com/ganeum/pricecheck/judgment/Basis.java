package com.ganeum.pricecheck.judgment;

import com.ganeum.catalog.JudgeBand;
import com.ganeum.catalog.ProductSource;
import java.math.BigDecimal;
import java.time.LocalDate;

public sealed interface Basis {

    JudgmentSource source();

    SampleKind sampleKind();

    int sampleCount();

    boolean fewSamples();

    LocalDate asOf();

    record ReferencePrice(
            JudgmentSource source,
            BigDecimal unitPrice,
            JudgeBand band,
            SampleKind sampleKind,
            int sampleCount,
            boolean fewSamples,
            LocalDate asOf)
            implements Basis {}

    record ItemRange(
            ProductSource foundIn, BigDecimal lowUnitPrice, BigDecimal highUnitPrice, int productCount, LocalDate asOf)
            implements Basis {

        @Override
        public JudgmentSource source() {
            return JudgmentSource.ITEM_RANGE;
        }

        @Override
        public SampleKind sampleKind() {
            return SampleKind.PRODUCTS;
        }

        @Override
        public int sampleCount() {
            return productCount;
        }

        @Override
        public boolean fewSamples() {
            return false;
        }
    }
}

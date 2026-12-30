package com.ganeum.source.service.reference;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.reference.ReferenceScope;
import com.ganeum.source.reference.TrendSeries;

interface TrendCalculator {

    boolean dependsOn(FetchSource fetchSource);

    TrendSeries calculate(ReferenceScope changed);
}

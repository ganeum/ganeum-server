package com.ganeum.source.service;

import com.ganeum.source.entity.FetchSource;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("ganeum.source-guide")
public record SourceGuideProperties(List<SourceGuide> items) {

    public record SourceGuide(
            String source,
            FetchSource fetchSource,
            String name,
            String provider,
            String use,
            String refresh,
            String attribution,
            Duration delayedAfter) {}
}

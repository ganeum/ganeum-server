package com.ganeum.source.service;

import com.ganeum.source.dto.SourceGuideResponse;
import com.ganeum.source.dto.SourceGuideResponse.Source;
import com.ganeum.source.repository.query.LatestReferenceDateQueryRepository;
import com.ganeum.source.service.SourceGuideProperties.SourceGuide;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SourceGuideService {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final SourceGuideProperties sourceGuideProperties;
    private final LatestReferenceDateQueryRepository latestReferenceDateQueryRepository;
    private final Clock clock;

    public SourceGuideResponse getSources() {
        return new SourceGuideResponse(
                sourceGuideProperties.items().stream().map(this::toSource).toList());
    }

    private Source toSource(SourceGuide guide) {
        LocalDate latestDate =
                latestReferenceDateQueryRepository.find(guide.source()).orElse(null);
        return new Source(
                guide.source(),
                guide.name(),
                guide.provider(),
                guide.use(),
                guide.refresh(),
                latestDate,
                isDelayed(guide, latestDate),
                guide.attribution());
    }

    private boolean isDelayed(SourceGuide guide, LocalDate latestDate) {
        if (latestDate == null) {
            return true;
        }
        LocalDate today = LocalDate.now(clock.withZone(KOREA));
        return latestDate.isBefore(today.minusDays(guide.delayedAfter().toDays()));
    }
}

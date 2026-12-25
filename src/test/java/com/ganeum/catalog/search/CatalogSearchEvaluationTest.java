package com.ganeum.catalog.search;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.catalog.CatalogFixture;
import com.ganeum.catalog.service.CatalogSearchService;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CatalogSearchEvaluationTest extends IntegrationTestSupport {

    private static final int CANDIDATE_COUNT = 20;
    // 12-09 측정값은 재현율 1.000, 1위 비율 0.958(48건). 한두 건 흔들림까지만 허용한다.
    private static final double MINIMUM_RECALL = 0.95;
    private static final double MINIMUM_TOP_ONE_RATE = 0.9;

    @Autowired
    CatalogSearchService catalogSearchService;

    @Test
    void recallOnTheEvaluationSetStaysAboveTheBaseline() throws IOException {
        // given
        CatalogFixture.load(dslContext);
        catalogSearchService.rebuild();

        // when
        Map<String, GroupResult> resultsByGroup = new LinkedHashMap<>();
        List<String> misses = new ArrayList<>();
        for (EvaluationCase evaluationCase : readEvaluationSet()) {
            List<SearchResult> results = catalogSearchService
                    .search(evaluationCase.query(), null, CANDIDATE_COUNT)
                    .items();
            int rank = rankOfFirstTarget(results, evaluationCase.targets());
            resultsByGroup
                    .computeIfAbsent(evaluationCase.group(), group -> new GroupResult())
                    .add(rank);
            if (rank != 1) {
                misses.add(describeMiss(evaluationCase, rank, results));
            }
        }

        // then: 기준을 넘더라도 고치기 전과 비교할 수 있게 결과를 출력한다
        GroupResult total = new GroupResult();
        resultsByGroup.values().forEach(total::addAll);
        StringBuilder report = new StringBuilder();
        report.append("%n검색 평가: %d건, 상위 %d개까지 봄%n".formatted(total.caseCount, CANDIDATE_COUNT));
        resultsByGroup.forEach((group, groupResult) -> report.append(groupResult.line(group)));
        report.append(total.line("전체"));
        if (!misses.isEmpty()) {
            report.append("%n1위가 아닌 검색어 %d건%n".formatted(misses.size()));
            misses.forEach(report::append);
        }
        System.out.print(report);

        assertThat(total.recall()).isGreaterThanOrEqualTo(MINIMUM_RECALL);
        assertThat(total.topOneRate()).isGreaterThanOrEqualTo(MINIMUM_TOP_ONE_RATE);
    }

    private static int rankOfFirstTarget(List<SearchResult> results, Set<String> targets) {
        for (int index = 0; index < results.size(); index++) {
            if (targets.contains(key(results.get(index)))) {
                return index + 1;
            }
        }
        return -1;
    }

    private static String key(SearchResult result) {
        if (result.product() == null) {
            return "ITEM:" + result.item().id();
        }
        return "PRODUCT:" + result.product().id();
    }

    private static String describeMiss(EvaluationCase evaluationCase, int rank, List<SearchResult> results) {
        StringBuilder miss = new StringBuilder();
        miss.append("  「%s」 %s (%s)%n".formatted(evaluationCase.query(), rankText(rank), evaluationCase.group()));
        for (int index = 0; index < Math.min(3, results.size()); index++) {
            miss.append(describeResult(index + 1, results.get(index), evaluationCase.targets()));
        }
        if (rank > 3) {
            miss.append("      ...%n".formatted());
            miss.append(describeResult(rank, results.get(rank - 1), evaluationCase.targets()));
        }
        return miss.toString();
    }

    private static String rankText(int rank) {
        if (rank < 0) {
            return "상위 %d개 안에 없음".formatted(CANDIDATE_COUNT);
        }
        return "%d위".formatted(rank);
    }

    private static String describeResult(int rank, SearchResult result, Set<String> targets) {
        String marker = "";
        if (targets.contains(key(result))) {
            marker = "  ← 찾을 것";
        }
        return "    %2d. %.3f %-6s %s%s%n".formatted(rank, result.score(), result.match(), resultName(result), marker);
    }

    private static String resultName(SearchResult result) {
        if (result.product() == null) {
            return "[품목] " + result.item().name();
        }
        return "[상품] %s %s (품목 %s)"
                .formatted(
                        result.product().name(),
                        result.product().size(),
                        result.item().name());
    }

    private static List<EvaluationCase> readEvaluationSet() throws IOException {
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(
                CatalogSearchEvaluationTest.class.getResourceAsStream("/search/eval-set.tsv"),
                StandardCharsets.UTF_8))) {
            return lines.lines()
                    .skip(1)
                    .map(line -> line.split("\t"))
                    .map(columns -> new EvaluationCase(
                            columns[0], columns[1], Set.copyOf(Arrays.asList(columns[2].split("\\|")))))
                    .toList();
        }
    }

    private record EvaluationCase(String group, String query, Set<String> targets) {}

    private static final class GroupResult {

        private int caseCount;
        private int topOneCount;
        private int foundCount;

        void add(int rank) {
            caseCount++;
            if (rank == 1) {
                topOneCount++;
            }
            if (rank >= 1) {
                foundCount++;
            }
        }

        void addAll(GroupResult other) {
            caseCount += other.caseCount;
            topOneCount += other.topOneCount;
            foundCount += other.foundCount;
        }

        double recall() {
            return (double) foundCount / caseCount;
        }

        double topOneRate() {
            return (double) topOneCount / caseCount;
        }

        String line(String label) {
            return "  1위 %2d/%2d (%.3f)   상위 %d개 안 %2d/%2d (%.3f)   %s%n"
                    .formatted(
                            topOneCount,
                            caseCount,
                            topOneRate(),
                            CANDIDATE_COUNT,
                            foundCount,
                            caseCount,
                            recall(),
                            label);
        }
    }
}

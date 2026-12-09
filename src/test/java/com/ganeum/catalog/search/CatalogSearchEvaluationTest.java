package com.ganeum.catalog.search;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.catalog.CatalogFixture;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CatalogSearchEvaluationTest extends IntegrationTestSupport {

    private static final int CANDIDATE_COUNT = 20;
    // 12-09 측정값은 재현율 1.000, 1위 비율 0.958(48건). 한두 건 흔들림까지만 허용한다.
    private static final double MINIMUM_RECALL = 0.95;
    private static final double MINIMUM_TOP_ONE_RATE = 0.9;

    @Autowired
    CatalogSearchIndex catalogSearchIndex;

    @Test
    void recallOnTheEvaluationSetStaysAboveTheBaseline() throws IOException {
        CatalogFixture.load(dslContext);
        catalogSearchIndex.rebuild();

        Map<String, GroupResult> resultsByGroup = new LinkedHashMap<>();
        for (EvaluationCase evaluationCase : readEvaluationSet()) {
            List<SearchResult> results = catalogSearchIndex.search(evaluationCase.query(), null, CANDIDATE_COUNT);
            int rank = rankOfFirstTarget(results, evaluationCase.targets());
            resultsByGroup
                    .computeIfAbsent(evaluationCase.group(), group -> new GroupResult())
                    .add(rank);
            if (rank != 1) {
                System.out.printf("1위 아님: %s → 순위 %d, 상위 3개 %s%n", evaluationCase.query(), rank, describe(results));
            }
        }

        GroupResult total = new GroupResult();
        resultsByGroup.forEach((group, groupResult) -> {
            System.out.printf("%s: %s%n", group, groupResult);
            total.addAll(groupResult);
        });
        System.out.printf("전체: %s%n", total);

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

    private static String describe(List<SearchResult> results) {
        return results.stream().limit(3).map(CatalogSearchEvaluationTest::key).collect(Collectors.joining(", "));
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

        @Override
        public String toString() {
            return "%d건, 1위 %d(%.3f), 상위 %d개 안 %d(%.3f)"
                    .formatted(caseCount, topOneCount, topOneRate(), CANDIDATE_COUNT, foundCount, recall());
        }
    }
}

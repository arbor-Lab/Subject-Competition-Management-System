package com.example.subject_competition_management_system.evaluation;

import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.evaluation.RecommendationOfflineEvaluator.*;
import com.example.subject_competition_management_system.service.RecommendationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for IR/RecSys evaluation metrics, RecommendationService formula parity,
 * and execution of the deterministic SCMS offline recommendation benchmark.
 */
class RecommendationEvaluationBenchmarkTest {

    private final RecommendationService recommendationService = new RecommendationService();
    private final RecommendationOfflineEvaluator evaluator = new RecommendationOfflineEvaluator(recommendationService);

    @Test
    void irMetricsMatchKnownAnalyticalValues() {
        // Ranked list: [u1 (grade 0), u2 (grade 3), u3 (grade 2), u4 (grade 1), u5 (grade 0)]
        // Unranked pool also has u6 (grade 2) -> total relevant (grade >= 2) = 3
        List<String> ranked = List.of("u1", "u2", "u3", "u4", "u5");
        Map<String, Integer> grades = Map.of(
                "u1", 0,
                "u2", 3,
                "u3", 2,
                "u4", 1,
                "u5", 0,
                "u6", 2
        );

        // Precision@5: 2 relevant (u2, u3) out of 5 = 0.4
        assertEquals(0.4, RecommendationOfflineEvaluator.precisionAtK(ranked, grades, 5), 1e-9);
        // Recall@10: 2 relevant retrieved out of 3 total relevant = 2/3
        assertEquals(2.0 / 3.0, RecommendationOfflineEvaluator.recallAtK(ranked, grades, 10), 1e-9);
        // MRR: first item with grade >= 2 is u2 at rank 2 -> 0.5
        assertEquals(0.5, RecommendationOfflineEvaluator.mrr(ranked, grades), 1e-9);

        // NDCG@5:
        // DCG@5 = (2^3 - 1)/log2(3) + (2^2 - 1)/log2(4) + (2^1 - 1)/log2(5)
        //       = 7/log2(3) + 3/2 + 1/log2(5)
        // Ideal top-5 grades: [3, 2, 2, 1, 0]
        // IDCG@5 = 7/log2(2) + 3/log2(3) + 3/log2(4) + 1/log2(5)
        double log2 = Math.log(2.0);
        double dcg5 = 7.0 / (Math.log(3.0) / log2) + 3.0 / 2.0 + 1.0 / (Math.log(5.0) / log2);
        double idcg5 = 7.0 / 1.0 + 3.0 / (Math.log(3.0) / log2) + 3.0 / 2.0 + 1.0 / (Math.log(5.0) / log2);
        assertEquals(dcg5 / idcg5, RecommendationOfflineEvaluator.ndcgAtK(ranked, grades, 5), 1e-9);

        // Perfect ranking gives NDCG = 1.0 and MRR = 1.0
        List<String> idealRanked = List.of("u2", "u3", "u6", "u4", "u1");
        assertEquals(1.0, RecommendationOfflineEvaluator.ndcgAtK(idealRanked, grades, 5), 1e-9);
        assertEquals(1.0, RecommendationOfflineEvaluator.mrr(idealRanked, grades), 1e-9);
    }

    @Test
    void pairedBootstrapComparisonIsDeterministicAndHandlesZeroDiff() {
        double[] a = {0.80, 0.75, 0.90, 0.65, 0.85, 0.70, 0.95, 0.60};
        double[] b = {0.50, 0.55, 0.60, 0.45, 0.50, 0.55, 0.65, 0.40};

        PairedComparisonResult r1 = RecommendationOfflineEvaluator.pairedBootstrapComparison(
                "A", "B", "NDCG@10", a, b, 2_000, 42L);
        PairedComparisonResult r2 = RecommendationOfflineEvaluator.pairedBootstrapComparison(
                "A", "B", "NDCG@10", a, b, 2_000, 42L);

        assertEquals(r1, r2);
        assertTrue(r1.meanDiff() > 0.0);
        assertTrue(r1.ciLow() > 0.0);
        assertTrue(r1.ciLow() <= r1.meanDiff() && r1.meanDiff() <= r1.ciHigh());
        assertTrue(r1.twoSidedPValue() < 0.01);

        // All-zero difference edge case
        PairedComparisonResult zero = RecommendationOfflineEvaluator.pairedBootstrapComparison(
                "A", "A", "NDCG@10", a, a, 500, 42L);
        assertEquals(0.0, zero.meanDiff(), 1e-9);
        assertEquals(0.0, zero.ciLow(), 1e-9);
        assertEquals(0.0, zero.ciHigh(), 1e-9);
        assertEquals(0.0, zero.cohensD(), 1e-9);
        assertEquals(1.0, zero.twoSidedPValue(), 1e-9);
    }

    @Test
    void scmsFullMatchesRecommendationServiceFormulaDirectly() {
        // 1. Direct parity on xpToStarLevel & star weights (3 / 5 / 10)
        assertEquals(1, recommendationService.xpToStarLevel(60));
        assertEquals(2, recommendationService.xpToStarLevel(250));
        assertEquals(3, recommendationService.xpToStarLevel(500));
        assertEquals(3.0, evaluator.xpToScmsWeight(60), 1e-9);
        assertEquals(5.0, evaluator.xpToScmsWeight(250), 1e-9);
        assertEquals(10.0, evaluator.xpToScmsWeight(500), 1e-9);

        // 2. Direct parity on calculateAwardXP with time decay 0.8^years
        HistoricalAward award0 = new HistoricalAward("a0", null, "national", "一等奖", 0, Set.of("AI与算法"), Set.of("深度学习"));
        HistoricalAward award2 = new HistoricalAward("a2", null, "national", "一等奖", 2, Set.of("AI与算法"), Set.of("深度学习"));
        Competition comp = new Competition();
        comp.setLevel("national");
        int directXp0 = recommendationService.calculateAwardXP(comp, "一等奖", LocalDateTime.now().minusDays(10));
        int directXp2 = recommendationService.calculateAwardXP(comp, "一等奖", LocalDateTime.now().minusYears(2).minusDays(10));
        assertEquals(120, directXp0); // 60 * 2.0
        assertEquals(77, directXp2);  // round(120 * 0.8^2 = 76.8)
        assertEquals(directXp0, evaluator.computeAwardXpViaService(award0));
        assertEquals(directXp2, evaluator.computeAwardXpViaService(award2));

        // 3. Team vector & gap-filler 1.2x parity check
        Taxonomy taxonomy = RecommendationOfflineEvaluator.buildDefaultTaxonomy();
        Set<String> requiredTags = Set.of("Java", "Vue3");
        Set<String> teamSkills = Set.of("Java"); // Java covered (0.8), Vue3 missing (1.5)
        Map<String, Double> teamVec = evaluator.buildScmsTeamVector(requiredTags, teamSkills, taxonomy);
        assertEquals(0.8, teamVec.get("Java"), 1e-9);
        assertEquals(1.5, teamVec.get("Vue3"), 1e-9);
        assertEquals(0.4, teamVec.get("后端工程"), 1e-9);   // 0.8 * 0.5
        assertEquals(0.75, teamVec.get("前端与交互"), 1e-9); // 1.5 * 0.5

        // Candidate covering missing skill Vue3 must rank ahead of identical-XP candidate covering already-owned Java
        StudentCandidate gapCand = new StudentCandidate("cand_vue", "前端与交互", "后端工程", true,
                Set.of("Vue3"), Map.of("Vue3", 0.8), List.of());
        StudentCandidate dupCand = new StudentCandidate("cand_java", "后端工程", "前端与交互", true,
                Set.of("Java"), Map.of("Java", 0.8), List.of());

        EvaluationQuery query = new EvaluationQuery(
                "Q_PARITY", Protocol.PROTOCOL_B_GAP_FILL, false, null, null,
                Set.of("owner"), teamSkills, requiredTags, Set.of("Vue3"),
                Map.of("cand_vue", 3, "cand_java", 1)
        );
        List<String> ranked = evaluator.rankScmsFull(List.of(dupCand, gapCand), query, taxonomy);
        assertEquals(List.of("cand_vue", "cand_java"), ranked);
    }

    @Test
    void runFullOfflineBenchmarkAndGenerateReports() throws Exception {
        BenchmarkReport report = evaluator.runFullBenchmark(
                RecommendationOfflineEvaluator.DEFAULT_SEED,
                RecommendationOfflineEvaluator.DEFAULT_BOOTSTRAP_SAMPLES
        );

        // Verify dataset structure
        assertEquals(200, report.totalCandidates());
        assertEquals(50, report.coldStartCandidates());
        assertEquals(100, report.totalQueries());
        assertEquals(60, report.protocolAQueries());
        assertEquals(40, report.protocolBQueries());
        assertEquals(6, report.domainCount());
        assertEquals(30, report.skillCount());
        assertEquals(RecommendationOfflineEvaluator.MODEL_ORDER.size(), report.overall().size());
        assertEquals(3, report.pairedTests().size());

        // Sanity checks: SCMS-Full must outperform Random and Popularity baselines on overall NDCG@10
        AggregatedMetrics randomMetrics = report.overall().get("Random");
        AggregatedMetrics popMetrics = report.overall().get("Popularity");
        AggregatedMetrics scmsMetrics = report.overall().get("SCMS-Full");

        assertTrue(scmsMetrics.ndcgAt10() > randomMetrics.ndcgAt10(),
                () -> "Expected SCMS-Full NDCG@10 (" + scmsMetrics.ndcgAt10() + ") > Random (" + randomMetrics.ndcgAt10() + ")");
        assertTrue(scmsMetrics.ndcgAt10() > popMetrics.ndcgAt10(),
                () -> "Expected SCMS-Full NDCG@10 (" + scmsMetrics.ndcgAt10() + ") > Popularity (" + popMetrics.ndcgAt10() + ")");

        // Determinism check (quick 200-sample bootstrap check on identical dataset)
        BenchmarkReport secondRun = evaluator.runFullBenchmark(RecommendationOfflineEvaluator.DEFAULT_SEED, 200);
        assertEquals(report.overall(), secondRun.overall());
        assertEquals(report.protocolA(), secondRun.protocolA());
        assertEquals(report.protocolB(), secondRun.protocolB());

        // Write reproducible JSON and Markdown reports under docs/
        Path docsDir = Path.of("docs");
        Files.createDirectories(docsDir);

        ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
        Path jsonPath = docsDir.resolve("recommendation_evaluation.json");
        Files.writeString(jsonPath, mapper.writeValueAsString(report) + "\n", StandardCharsets.UTF_8);

        Path mdPath = docsDir.resolve("recommendation_evaluation.md");
        String markdown = RecommendationOfflineEvaluator.renderMarkdownReport(report);
        Files.writeString(mdPath, markdown, StandardCharsets.UTF_8);

        assertTrue(Files.exists(jsonPath) && Files.size(jsonPath) > 500);
        assertTrue(Files.exists(mdPath) && Files.size(mdPath) > 500);
    }
}

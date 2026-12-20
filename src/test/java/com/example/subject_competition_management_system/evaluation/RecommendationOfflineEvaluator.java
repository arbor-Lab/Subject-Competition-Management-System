package com.example.subject_competition_management_system.evaluation;

import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.service.RecommendationService;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Pure-Java, zero-external-dependency offline IR/RecSys evaluation engine for SCMS teammate recommendation.
 *
 * <p>Mirrors {@link RecommendationService}'s exact teammate scoring formula (taxonomy expansion,
 * XP star thresholds, award time-decay {@code 0.8^years}, team gap vector {@code 1.5/0.8}, and
 * {@code 1.2x} gap-filler boost) while comparing against 5 baselines/ablations under both
 * Leave-One-Member-Out (LOMO) team reconstruction and decoupled latent-competence gap-filling.</p>
 */
public class RecommendationOfflineEvaluator {

    public static final long DEFAULT_SEED = 42L;
    public static final int DEFAULT_BOOTSTRAP_SAMPLES = 10_000;
    public static final int TOP_K = 10;

    public static final List<String> MODEL_ORDER = List.of(
            "Random",
            "Popularity",
            "Jaccard",
            "PlainCosine",
            "Cosine+Taxonomy",
            "SCMS-Full"
    );

    private static final List<String> AWARD_LEVELS = List.of("international", "national", "provincial", "school");
    private static final List<String> AWARD_TIERS = List.of("特等奖", "一等奖", "二等奖", "三等奖");

    private final RecommendationService recommendationService;

    public RecommendationOfflineEvaluator() {
        this(new RecommendationService());
    }

    public RecommendationOfflineEvaluator(RecommendationService recommendationService) {
        this.recommendationService = Objects.requireNonNull(recommendationService);
    }

    // -------------------------------------------------------------------------
    // Domain Models
    // -------------------------------------------------------------------------

    public record Taxonomy(
            List<String> domains,
            Map<String, List<String>> domainToSkills,
            Map<String, Set<String>> skillToDomains,
            List<String> allSkills
    ) {
        public Set<String> expandToCapabilities(Collection<String> tags) {
            Set<String> caps = new LinkedHashSet<>();
            for (String tag : tags) {
                List<String> children = domainToSkills.get(tag);
                if (children != null) {
                    caps.addAll(children);
                } else {
                    caps.add(tag);
                }
            }
            return caps;
        }
    }

    public record HistoricalAward(
            String awardId,
            String sourceTeamId,
            String competitionLevel,
            String awardTier,
            int yearsAgo,
            Set<String> domainTags,
            Set<String> capabilityTags
    ) {
    }

    public record StudentCandidate(
            String uid,
            String primaryDomain,
            String secondaryDomain,
            boolean coldStart,
            Set<String> explicitSkills,
            Map<String, Double> trueProficiency,
            List<HistoricalAward> awards
    ) {
    }

    public enum Protocol {
        PROTOCOL_A_LOMO,
        PROTOCOL_B_GAP_FILL
    }

    public record EvaluationQuery(
            String queryId,
            Protocol protocol,
            boolean coldStartSlice,
            String excludedTeamAwardId,
            String heldOutUid,
            Set<String> currentTeamMemberIds,
            Set<String> teamSkills,
            Set<String> requiredTags,
            Set<String> missingCapabilities,
            Map<String, Integer> relevanceGrades
    ) {
    }

    public record BenchmarkDataset(
            long seed,
            Taxonomy taxonomy,
            List<StudentCandidate> candidates,
            List<EvaluationQuery> queries
    ) {
    }

    public record QueryMetricRow(
            String queryId,
            double precisionAt5,
            double recallAt10,
            double mrr,
            double ndcgAt5,
            double ndcgAt10,
            double gapCoverageAt5,
            Double lomoHitAt5,
            Double lomoHitAt10
    ) {
    }

    public record AggregatedMetrics(
            int nQueries,
            double precisionAt5,
            double recallAt10,
            double mrr,
            double ndcgAt5,
            double ndcgAt10,
            double gapCoverageAt5,
            Double lomoHitAt5,
            Double lomoHitAt10
    ) {
    }

    public record PairedComparisonResult(
            String modelA,
            String modelB,
            String metric,
            int nPairs,
            double meanA,
            double meanB,
            double meanDiff,
            double ciLow,
            double ciHigh,
            double twoSidedPValue,
            double cohensD,
            double tStatistic,
            int bootstrapSamples,
            long seed
    ) {
    }

    public record BenchmarkReport(
            long seed,
            int totalCandidates,
            int coldStartCandidates,
            int totalQueries,
            int protocolAQueries,
            int protocolBQueries,
            int coldStartSliceQueries,
            int warmSliceQueries,
            int domainCount,
            int skillCount,
            Map<String, AggregatedMetrics> overall,
            Map<String, AggregatedMetrics> protocolA,
            Map<String, AggregatedMetrics> protocolB,
            Map<String, AggregatedMetrics> coldStartSlice,
            Map<String, AggregatedMetrics> warmSlice,
            List<PairedComparisonResult> pairedTests
    ) {
    }

    // -------------------------------------------------------------------------
    // 1. Taxonomy & Deterministic Synthetic Dataset Construction (seed = 42)
    // -------------------------------------------------------------------------

    public static Taxonomy buildDefaultTaxonomy() {
        Map<String, List<String>> d2s = new LinkedHashMap<>();
        d2s.put("AI与算法", List.of("深度学习", "机器学习", "计算机视觉", "自然语言处理", "PyTorch"));
        d2s.put("后端工程", List.of("Java", "Spring Boot", "MySQL", "Redis", "微服务"));
        d2s.put("前端与交互", List.of("Vue3", "React", "TypeScript", "UI设计", "原型设计"));
        d2s.put("嵌入式与硬件", List.of("STM32", "FPGA", "嵌入式C", "电路设计", "PCB设计"));
        d2s.put("数据与数学建模", List.of("数学建模", "数据分析", "MATLAB", "时间序列分析", "组合优化"));
        d2s.put("产品与商业", List.of("产品策划", "需求分析", "商业计划书", "市场调研", "路演汇报"));

        Map<String, Set<String>> s2d = new LinkedHashMap<>();
        List<String> allSkills = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : d2s.entrySet()) {
            String domain = entry.getKey();
            for (String skill : entry.getValue()) {
                allSkills.add(skill);
                s2d.computeIfAbsent(skill, k -> new LinkedHashSet<>()).add(domain);
            }
        }
        return new Taxonomy(List.copyOf(d2s.keySet()), d2s, s2d, List.copyOf(allSkills));
    }

    public BenchmarkDataset generateDataset(long seed) {
        Random rng = new Random(seed);
        Taxonomy taxonomy = buildDefaultTaxonomy();
        List<StudentCandidate> candidates = generateCandidates(taxonomy, 200, rng);
        List<EvaluationQuery> protocolA = generateProtocolALomoQueries(taxonomy, candidates, 60, rng);
        List<EvaluationQuery> protocolB = generateProtocolBGapFillQueries(taxonomy, candidates, 40, rng);

        List<EvaluationQuery> allQueries = new ArrayList<>(protocolA.size() + protocolB.size());
        allQueries.addAll(protocolA);
        allQueries.addAll(protocolB);
        return new BenchmarkDataset(seed, taxonomy, candidates, allQueries);
    }

    private List<StudentCandidate> generateCandidates(Taxonomy taxonomy, int count, Random rng) {
        List<String> domains = taxonomy.domains();
        List<StudentCandidate> students = new ArrayList<>(count);

        // Power-law sampling weights within each domain's 5 skills (popular head + niche tail)
        double[] skillZipfWeights = {0.34, 0.25, 0.18, 0.13, 0.10};

        for (int i = 0; i < count; i++) {
            String uid = String.format(Locale.ROOT, "stu_%03d", i + 1);
            boolean coldStart = (i % 4 == 0); // Exact 25% (50 / 200) cold-start cohort
            String primaryDomain = domains.get(i % domains.size());
            String secondaryDomain = domains.get((i + 1 + rng.nextInt(domains.size() - 1)) % domains.size());

            // Base innate competence: both warm and cold-start include talented and average students
            double talentBase = coldStart
                    ? clamp(0.45 + rng.nextGaussian() * 0.22, 0.18, 0.96)
                    : clamp(0.55 + rng.nextGaussian() * 0.20, 0.20, 0.98);

            List<String> primarySkills = taxonomy.domainToSkills().get(primaryDomain);
            List<String> secondarySkills = taxonomy.domainToSkills().get(secondaryDomain);

            Map<String, Double> trueProf = new LinkedHashMap<>();
            Set<String> explicitSkills = new LinkedHashSet<>();

            if (coldStart) {
                // Cold-start students have 0 awards and only 1-2 explicit tags
                int numExplicit = 1 + rng.nextInt(2);
                Set<String> chosen = sampleWeightedDistinct(primarySkills, skillZipfWeights, numExplicit, rng);
                for (String skill : chosen) {
                    explicitSkills.add(skill);
                    trueProf.put(skill, clamp(talentBase + rng.nextGaussian() * 0.08, 0.20, 0.98));
                }
                // Mild latent familiarity with 1 sibling skill not yet tagged on profile
                for (String s : primarySkills) {
                    if (!trueProf.containsKey(s) && rng.nextDouble() < 0.30) {
                        trueProf.put(s, clamp(talentBase * 0.65, 0.15, 0.70));
                        break;
                    }
                }
                students.add(new StudentCandidate(uid, primaryDomain, secondaryDomain, true,
                        Collections.unmodifiableSet(explicitSkills),
                        Collections.unmodifiableMap(trueProf),
                        List.of()));
            } else {
                // Warm students: 2-4 primary skills + 0-2 secondary skills
                int numPrimary = 2 + rng.nextInt(3);
                Set<String> chosenPrimary = sampleWeightedDistinct(primarySkills, skillZipfWeights, numPrimary, rng);
                for (String skill : chosenPrimary) {
                    double prof = clamp(talentBase + rng.nextGaussian() * 0.10, 0.20, 0.99);
                    trueProf.put(skill, prof);
                    // ~85% of true skills are explicitly listed; ~15% only evidenced via awards
                    if (rng.nextDouble() < 0.85 || explicitSkills.isEmpty()) {
                        explicitSkills.add(skill);
                    }
                }
                int numSecondary = rng.nextInt(3); // 0, 1, or 2
                if (numSecondary > 0) {
                    Set<String> chosenSec = sampleWeightedDistinct(secondarySkills, skillZipfWeights, numSecondary, rng);
                    for (String skill : chosenSec) {
                        double prof = clamp(talentBase * 0.78 + rng.nextGaussian() * 0.10, 0.15, 0.92);
                        trueProf.put(skill, prof);
                        if (rng.nextDouble() < 0.80) {
                            explicitSkills.add(skill);
                        }
                    }
                }
                // Occasional noisy self-tag with weak actual mastery (tests over-claiming vs verified XP)
                if (rng.nextDouble() < 0.25) {
                    String noisyDomain = domains.get(rng.nextInt(domains.size()));
                    List<String> pool = taxonomy.domainToSkills().get(noisyDomain);
                    String noisySkill = pool.get(rng.nextInt(pool.size()));
                    if (!trueProf.containsKey(noisySkill)) {
                        explicitSkills.add(noisySkill);
                        trueProf.put(noisySkill, clamp(0.12 + rng.nextDouble() * 0.15, 0.10, 0.28));
                    }
                }

                // Generate 1-5 historical competition awards correlated with latent competence
                int awardCount = 1 + (int) Math.round(talentBase * 3.2) + rng.nextInt(2);
                awardCount = Math.max(1, Math.min(5, awardCount));
                List<HistoricalAward> awards = new ArrayList<>(awardCount);
                List<String> studentPrimarySkills = new ArrayList<>(chosenPrimary);

                for (int a = 0; a < awardCount; a++) {
                    boolean usePrimary = (a == 0 || rng.nextDouble() < 0.78);
                    String dom = usePrimary ? primaryDomain : secondaryDomain;
                    List<String> domSkills = taxonomy.domainToSkills().get(dom);

                    Set<String> capTags = new LinkedHashSet<>();
                    if (usePrimary && !studentPrimarySkills.isEmpty()) {
                        capTags.add(studentPrimarySkills.get(rng.nextInt(studentPrimarySkills.size())));
                        if (studentPrimarySkills.size() > 1 && rng.nextDouble() < 0.6) {
                            capTags.add(studentPrimarySkills.get(rng.nextInt(studentPrimarySkills.size())));
                        }
                    } else {
                        capTags.add(domSkills.get(rng.nextInt(domSkills.size())));
                    }

                    double perfDraw = talentBase + rng.nextGaussian() * 0.18;
                    String level;
                    if (perfDraw >= 0.88) {
                        level = AWARD_LEVELS.get(0); // international
                    } else if (perfDraw >= 0.68) {
                        level = AWARD_LEVELS.get(1); // national
                    } else if (perfDraw >= 0.48) {
                        level = AWARD_LEVELS.get(2); // provincial
                    } else {
                        level = AWARD_LEVELS.get(3); // school
                    }

                    String tier;
                    double tierDraw = talentBase + rng.nextGaussian() * 0.20;
                    if (tierDraw >= 0.88) {
                        tier = AWARD_TIERS.get(0); // 特等奖
                    } else if (tierDraw >= 0.66) {
                        tier = AWARD_TIERS.get(1); // 一等奖
                    } else if (tierDraw >= 0.45) {
                        tier = AWARD_TIERS.get(2); // 二等奖
                    } else {
                        tier = AWARD_TIERS.get(3); // 三等奖
                    }

                    int yearsAgo = rng.nextInt(5); // 0..4 years ago for time-decay testing
                    String awardId = String.format(Locale.ROOT, "aw_%s_%02d", uid, a + 1);
                    awards.add(new HistoricalAward(
                            awardId,
                            null,
                            level,
                            tier,
                            yearsAgo,
                            Set.of(dom),
                            Collections.unmodifiableSet(capTags)
                    ));
                }

                students.add(new StudentCandidate(uid, primaryDomain, secondaryDomain, false,
                        Collections.unmodifiableSet(explicitSkills),
                        Collections.unmodifiableMap(trueProf),
                        Collections.unmodifiableList(awards)));
            }
        }
        return students;
    }

    /**
     * Protocol A: Leave-One-Member-Out (LOMO) Team Reconstruction (n = 60 historical winning teams).
     *
     * <p>Note on leakage prevention: historical team formation never injects the held-out team's
     * own competition award into candidate histories, so models must reconstruct the missing
     * teammate solely from prior profile/award signals.</p>
     */
    private List<EvaluationQuery> generateProtocolALomoQueries(
            Taxonomy taxonomy,
            List<StudentCandidate> candidates,
            int nQueries,
            Random rng
    ) {
        List<String> domains = taxonomy.domains();
        List<EvaluationQuery> queries = new ArrayList<>(nQueries);

        // Multi-disciplinary competition templates (3-4 complementary roles per team)
        int[][] domainTemplates = {
                {0, 1, 2, 5}, // AI + Backend + Frontend + Product
                {0, 4, 1},    // AI + Data/Modeling + Backend
                {3, 1, 4},    // Embedded + Backend + Data
                {1, 2, 5},    // Backend + Frontend + Product
                {3, 0, 2, 5}, // Embedded + AI + Frontend + Product
                {4, 5, 2}     // Data/Modeling + Product + Frontend
        };

        for (int q = 0; q < nQueries; q++) {
            int[] template = domainTemplates[q % domainTemplates.length];
            int teamSize = template.length; // 3 or 4 members

            // Choose which role slot is held out (rotating across roles)
            int heldOutSlot = (q / domainTemplates.length) % teamSize;
            boolean wantColdStartTarget = (q % 5 == 0); // 12 / 60 LOMO queries hold out a cold-start teammate

            List<String> roleDomains = new ArrayList<>(teamSize);
            List<String> roleCoreSkills = new ArrayList<>(teamSize);
            for (int r = 0; r < teamSize; r++) {
                String dom = domains.get(template[r]);
                List<String> skills = taxonomy.domainToSkills().get(dom);
                String coreSkill = skills.get((q + r) % skills.size());
                roleDomains.add(dom);
                roleCoreSkills.add(coreSkill);
            }

            // Pick actual team members with strong true proficiency in each role
            Set<String> usedUids = new LinkedHashSet<>();
            List<StudentCandidate> teamMembers = new ArrayList<>(teamSize);
            for (int r = 0; r < teamSize; r++) {
                String targetDom = roleDomains.get(r);
                String targetSkill = roleCoreSkills.get(r);
                boolean requireCold = (r == heldOutSlot && wantColdStartTarget);

                StudentCandidate picked = pickHistoricalMember(candidates, usedUids, targetDom, targetSkill, requireCold, rng);
                usedUids.add(picked.uid());
                teamMembers.add(picked);
            }

            StudentCandidate heldOut = teamMembers.get(heldOutSlot);
            String missingDomain = roleDomains.get(heldOutSlot);
            String missingPrimarySkill = roleCoreSkills.get(heldOutSlot);

            // Remaining 2-3 members form the recruiting team
            Set<String> remainingIds = new LinkedHashSet<>();
            Set<String> teamSkills = new LinkedHashSet<>();
            for (int r = 0; r < teamSize; r++) {
                if (r == heldOutSlot) {
                    continue;
                }
                StudentCandidate member = teamMembers.get(r);
                remainingIds.add(member.uid());
                teamSkills.addAll(member.explicitSkills());
                for (HistoricalAward aw : member.awards()) {
                    teamSkills.addAll(aw.capabilityTags());
                    teamSkills.addAll(aw.domainTags());
                }
            }

            // Determine missing capabilities covered by heldOut and absent from remaining team
            Set<String> missingCaps = new LinkedHashSet<>();
            if (!teamSkills.contains(missingPrimarySkill)) {
                missingCaps.add(missingPrimarySkill);
            }
            for (String skill : taxonomy.domainToSkills().get(missingDomain)) {
                if (heldOut.trueProficiency().getOrDefault(skill, 0.0) >= 0.45 && !teamSkills.contains(skill)) {
                    missingCaps.add(skill);
                    if (missingCaps.size() >= 2) {
                        break;
                    }
                }
            }
            if (missingCaps.isEmpty()) {
                missingCaps.add(missingPrimarySkill);
            }

            // Construct recruitment requiredTags:
            // - 1-2 skills already covered by remaining team (tests 0.8 vs 1.5 gap weighting)
            // - Missing role tags: 50% express at domain-level or sibling-skill level (tests taxonomy expansion)
            Set<String> requiredTags = new LinkedHashSet<>();
            for (int r = 0; r < teamSize; r++) {
                if (r != heldOutSlot) {
                    requiredTags.add(roleCoreSkills.get(r));
                    if (requiredTags.size() >= 2) {
                        break;
                    }
                }
            }

            boolean useDomainOrSiblingTag = (q % 2 == 0);
            if (useDomainOrSiblingTag) {
                // Express requirement at domain level (and optionally one specific missing skill)
                requiredTags.add(missingDomain);
                if (q % 4 == 0) {
                    // Pure domain-level + sibling skill requirement to strongly test taxonomy expansion
                    List<String> domSkills = taxonomy.domainToSkills().get(missingDomain);
                    for (String s : domSkills) {
                        if (!missingCaps.contains(s)) {
                            requiredTags.add(s);
                            break;
                        }
                    }
                } else {
                    requiredTags.add(missingCaps.iterator().next());
                }
            } else {
                requiredTags.addAll(missingCaps);
            }

            // Ground-truth relevance grades for all non-remaining candidates
            Map<String, Integer> grades = new LinkedHashMap<>();
            for (StudentCandidate cand : candidates) {
                if (remainingIds.contains(cand.uid())) {
                    continue;
                }
                if (cand.uid().equals(heldOut.uid())) {
                    grades.put(cand.uid(), 3);
                    continue;
                }

                double missingSkillMastery = bestSkillProficiency(cand, missingCaps);
                double missingDomainMastery = bestSkillProficiency(cand, taxonomy.domainToSkills().get(missingDomain));
                double recencyTrack = computeDecoupledRecencyScore(cand, Set.of(missingDomain));

                boolean coversMissingExplicitOrProven = missingCaps.stream()
                        .anyMatch(s -> cand.trueProficiency().getOrDefault(s, 0.0) >= 0.62);

                if (coversMissingExplicitOrProven && (missingSkillMastery >= 0.72 || (missingSkillMastery >= 0.62 && recencyTrack >= 0.45))) {
                    grades.put(cand.uid(), 2);
                } else if (missingSkillMastery >= 0.35 || missingDomainMastery >= 0.55) {
                    grades.put(cand.uid(), 1);
                } else {
                    grades.put(cand.uid(), 0);
                }
            }

            queries.add(new EvaluationQuery(
                    String.format(Locale.ROOT, "LOMO_%03d", q + 1),
                    Protocol.PROTOCOL_A_LOMO,
                    wantColdStartTarget,
                    null,
                    heldOut.uid(),
                    Collections.unmodifiableSet(remainingIds),
                    Collections.unmodifiableSet(teamSkills),
                    Collections.unmodifiableSet(requiredTags),
                    Collections.unmodifiableSet(missingCaps),
                    Collections.unmodifiableMap(grades)
            ));
        }

        return queries;
    }

    /**
     * Protocol B: Complementary Gap-Filling Recruitment (n = 40 active recruitments, 20 cold-start-heavy).
     *
     * <p>Ground-truth grades (0..3) are generated by a continuous latent-competence utility function
     * that is explicitly decoupled from SCMS's discrete star-level (3/5/10), gap (0.8/1.5), and
     * multiplier (1.2x) heuristics.</p>
     */
    private List<EvaluationQuery> generateProtocolBGapFillQueries(
            Taxonomy taxonomy,
            List<StudentCandidate> candidates,
            int nQueries,
            Random rng
    ) {
        List<String> domains = taxonomy.domains();
        List<EvaluationQuery> queries = new ArrayList<>(nQueries);

        for (int q = 0; q < nQueries; q++) {
            boolean coldStartHeavy = (q >= nQueries / 2); // First 20 warm, last 20 cold-start-heavy
            String existingDomain = domains.get(q % domains.size());
            String missingDomain = domains.get((q + 2 + (q / domains.size())) % domains.size());
            if (missingDomain.equals(existingDomain)) {
                missingDomain = domains.get((q + 1) % domains.size());
            }

            List<String> existingDomainSkills = taxonomy.domainToSkills().get(existingDomain);
            List<String> missingDomainSkills = taxonomy.domainToSkills().get(missingDomain);

            // Pick 2 existing team members from existingDomain
            Set<String> teamIds = new LinkedHashSet<>();
            Set<String> teamSkills = new LinkedHashSet<>();
            for (int m = 0; m < 2; m++) {
                String skill = existingDomainSkills.get((q + m) % existingDomainSkills.size());
                StudentCandidate member = pickHistoricalMember(candidates, teamIds, existingDomain, skill, false, rng);
                teamIds.add(member.uid());
                teamSkills.addAll(member.explicitSkills());
                for (HistoricalAward aw : member.awards()) {
                    teamSkills.addAll(aw.capabilityTags());
                }
            }

            // Target 2 missing skills from missingDomain (excluding any already held by team)
            Set<String> missingCaps = new LinkedHashSet<>();
            for (int offset = 0; offset < missingDomainSkills.size() && missingCaps.size() < 2; offset++) {
                String candidateSkill = missingDomainSkills.get((q + offset) % missingDomainSkills.size());
                if (!teamSkills.contains(candidateSkill)) {
                    missingCaps.add(candidateSkill);
                }
            }
            if (missingCaps.isEmpty()) {
                missingCaps.add(missingDomainSkills.get(0));
            }

            // Build requiredTags: 1-2 existing skills + missing skills (40% include domain-level tag)
            Set<String> requiredTags = new LinkedHashSet<>();
            requiredTags.add(existingDomainSkills.get(q % existingDomainSkills.size()));
            if (q % 5 < 2) {
                requiredTags.add(missingDomain);
                requiredTags.add(missingCaps.iterator().next());
            } else {
                requiredTags.addAll(missingCaps);
            }

            // Decoupled continuous latent true-competence utility
            Map<String, Double> utilities = new LinkedHashMap<>();
            for (StudentCandidate cand : candidates) {
                if (teamIds.contains(cand.uid())) {
                    continue;
                }
                double directMissing = meanSkillProficiency(cand, missingCaps);
                double maxMissing = bestSkillProficiency(cand, missingCaps);
                double domainAdjacent = bestSkillProficiency(cand, missingDomainSkills);
                double existingSkillOnly = bestSkillProficiency(cand, existingDomainSkills);
                double recency = computeDecoupledRecencyScore(cand, Set.of(missingDomain));

                double skillSignal = 0.55 * maxMissing + 0.25 * directMissing + 0.20 * domainAdjacent;
                double utility;
                if (coldStartHeavy) {
                    // Cold-start-heavy recruitment prioritizes raw latent gap-skill aptitude over award volume
                    double coldFitBonus = (cand.coldStart() && maxMissing >= 0.55) ? 0.14 : 0.0;
                    utility = 0.72 * skillSignal + 0.14 * recency + 0.04 * existingSkillOnly + coldFitBonus;
                } else {
                    // Warm recruitment blends latent gap-skill proficiency with continuous recency-weighted track record
                    utility = 0.58 * skillSignal + 0.34 * recency + 0.08 * existingSkillOnly;
                }
                // Penalize candidates who have zero capability in missingDomain at all
                if (domainAdjacent < 0.20) {
                    utility *= 0.25;
                }
                utilities.put(cand.uid(), utility);
            }

            // Assign graded relevance (3 = top ~3 ideal gap-fillers, 2 = strong gap-fillers, 1 = partial, 0 = unrelated)
            List<Map.Entry<String, Double>> sorted = utilities.entrySet().stream()
                    .sorted((a, b) -> {
                        int cmp = Double.compare(b.getValue(), a.getValue());
                        return cmp != 0 ? cmp : a.getKey().compareTo(b.getKey());
                    })
                    .toList();

            Map<String, Integer> grades = new LinkedHashMap<>();
            for (int idx = 0; idx < sorted.size(); idx++) {
                String uid = sorted.get(idx).getKey();
                double u = sorted.get(idx).getValue();
                int grade;
                if (idx < 3 && u >= 0.58) {
                    grade = 3;
                } else if (idx < 10 && u >= 0.44) {
                    grade = 2;
                } else if (u >= 0.25) {
                    grade = 1;
                } else {
                    grade = 0;
                }
                grades.put(uid, grade);
            }

            queries.add(new EvaluationQuery(
                    String.format(Locale.ROOT, "GAP_%03d", q + 1),
                    Protocol.PROTOCOL_B_GAP_FILL,
                    coldStartHeavy,
                    null,
                    null,
                    Collections.unmodifiableSet(teamIds),
                    Collections.unmodifiableSet(teamSkills),
                    Collections.unmodifiableSet(requiredTags),
                    Collections.unmodifiableSet(missingCaps),
                    Collections.unmodifiableMap(grades)
            ));
        }

        return queries;
    }

    private StudentCandidate pickHistoricalMember(
            List<StudentCandidate> candidates,
            Set<String> excludedUids,
            String domain,
            String coreSkill,
            boolean requireColdStart,
            Random rng
    ) {
        List<StudentCandidate> pool = candidates.stream()
                .filter(c -> !excludedUids.contains(c.uid()))
                .filter(c -> !requireColdStart || c.coldStart())
                .filter(c -> c.trueProficiency().getOrDefault(coreSkill, 0.0) >= 0.50)
                .sorted((a, b) -> Double.compare(
                        b.trueProficiency().getOrDefault(coreSkill, 0.0),
                        a.trueProficiency().getOrDefault(coreSkill, 0.0)))
                .toList();

        if (pool.isEmpty()) {
            pool = candidates.stream()
                    .filter(c -> !excludedUids.contains(c.uid()))
                    .filter(c -> !requireColdStart || c.coldStart())
                    .filter(c -> c.primaryDomain().equals(domain) || c.secondaryDomain().equals(domain))
                    .toList();
        }
        if (pool.isEmpty()) {
            pool = candidates.stream()
                    .filter(c -> !excludedUids.contains(c.uid()))
                    .toList();
        }
        int window = Math.min(pool.size(), 6);
        return pool.get(rng.nextInt(window));
    }

    private static double bestSkillProficiency(StudentCandidate cand, Collection<String> skills) {
        double best = 0.0;
        for (String skill : skills) {
            best = Math.max(best, cand.trueProficiency().getOrDefault(skill, 0.0));
        }
        return best;
    }

    private static double meanSkillProficiency(StudentCandidate cand, Collection<String> skills) {
        if (skills.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (String skill : skills) {
            sum += cand.trueProficiency().getOrDefault(skill, 0.0);
        }
        return sum / skills.size();
    }

    /**
     * Decoupled smooth exponential recency track record (uses {@code exp(-0.35 * years)} and
     * continuous saturation {@code 1 - exp(-x)}, intentionally different from SCMS's {@code 0.8^years}
     * and {@code 3/5/10} star step function).
     */
    private static double computeDecoupledRecencyScore(StudentCandidate cand, Set<String> targetDomains) {
        if (cand.awards().isEmpty()) {
            return 0.0;
        }
        double raw = 0.0;
        for (HistoricalAward aw : cand.awards()) {
            boolean domainMatch = aw.domainTags().stream().anyMatch(targetDomains::contains);
            double domainFactor = domainMatch ? 1.0 : 0.25;
            double levelScore = switch (aw.competitionLevel()) {
                case "international" -> 2.4;
                case "national" -> 1.7;
                case "provincial" -> 1.1;
                default -> 0.6;
            };
            double tierScore = switch (aw.awardTier()) {
                case "特等奖" -> 1.35;
                case "一等奖" -> 1.05;
                case "二等奖" -> 0.75;
                default -> 0.45;
            };
            double decay = Math.exp(-0.35 * aw.yearsAgo());
            raw += domainFactor * levelScore * tierScore * decay;
        }
        return 1.0 - Math.exp(-raw / 2.2);
    }

    private static Set<String> sampleWeightedDistinct(List<String> items, double[] weights, int k, Random rng) {
        Set<String> chosen = new LinkedHashSet<>();
        int target = Math.min(k, items.size());
        while (chosen.size() < target) {
            double r = rng.nextDouble();
            double cum = 0.0;
            int pickedIdx = items.size() - 1;
            for (int i = 0; i < items.size(); i++) {
                cum += weights[i];
                if (r <= cum) {
                    pickedIdx = i;
                    break;
                }
            }
            chosen.add(items.get(pickedIdx));
        }
        return chosen;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // -------------------------------------------------------------------------
    // 2. Six Ranking Models (Baselines + Ablations + Exact SCMS-Full)
    // -------------------------------------------------------------------------

    /**
     * Exact SCMS award XP calculation delegating directly to {@link RecommendationService#calculateAwardXP}.
     */
    public int computeAwardXpViaService(HistoricalAward award) {
        Competition comp = new Competition();
        comp.setLevel(award.competitionLevel());
        // Subtract extra 10 days so ChronoUnit.YEARS.between(earnedDate, LocalDateTime.now()) is strictly yearsAgo
        LocalDateTime earnedDate = LocalDateTime.now().minusYears(award.yearsAgo()).minusDays(10);
        return recommendationService.calculateAwardXP(comp, award.awardTier(), earnedDate);
    }

    /**
     * Exact SCMS star-level weight mapping delegating directly to {@link RecommendationService#xpToStarLevel}.
     */
    public double xpToScmsWeight(int xp) {
        int star = recommendationService.xpToStarLevel(xp);
        if (star == 1) {
            return 3.0;
        } else if (star == 2) {
            return 5.0;
        } else if (star == 3) {
            return 10.0;
        }
        return 1.0;
    }

    public List<String> rankCandidates(
            String modelName,
            EvaluationQuery query,
            BenchmarkDataset dataset,
            Random randomForRandomModel
    ) {
        List<StudentCandidate> eligible = dataset.candidates().stream()
                .filter(c -> !query.currentTeamMemberIds().contains(c.uid()))
                .toList();

        return switch (modelName) {
            case "Random" -> rankRandom(eligible, randomForRandomModel);
            case "Popularity" -> rankPopularity(eligible, query.excludedTeamAwardId());
            case "Jaccard" -> rankJaccard(eligible, query);
            case "PlainCosine" -> rankPlainCosine(eligible, query);
            case "Cosine+Taxonomy" -> rankCosineWithTaxonomy(eligible, query, dataset.taxonomy());
            case "SCMS-Full" -> rankScmsFull(eligible, query, dataset.taxonomy());
            default -> throw new IllegalArgumentException("Unknown model: " + modelName);
        };
    }

    private List<String> rankRandom(List<StudentCandidate> eligible, Random rng) {
        List<String> uids = eligible.stream().map(StudentCandidate::uid).collect(Collectors.toCollection(ArrayList::new));
        Collections.shuffle(uids, rng);
        return uids.subList(0, Math.min(TOP_K, uids.size()));
    }

    private List<String> rankPopularity(List<StudentCandidate> eligible, String excludedTeamAwardId) {
        Map<String, Double> scores = new LinkedHashMap<>();
        for (StudentCandidate cand : eligible) {
            int totalXp = 0;
            for (HistoricalAward aw : cand.awards()) {
                if (excludedTeamAwardId != null && excludedTeamAwardId.equals(aw.sourceTeamId())) {
                    continue;
                }
                totalXp += computeAwardXpViaService(aw);
            }
            scores.put(cand.uid(), (double) totalXp);
        }
        return topKByScore(scores, false);
    }

    private List<String> rankJaccard(List<StudentCandidate> eligible, EvaluationQuery query) {
        Set<String> req = query.requiredTags().stream()
                .map(recommendationService::normalizeTag)
                .collect(Collectors.toSet());
        Map<String, Double> scores = new LinkedHashMap<>();
        for (StudentCandidate cand : eligible) {
            Set<String> skills = cand.explicitSkills().stream()
                    .map(recommendationService::normalizeTag)
                    .collect(Collectors.toSet());
            if (req.isEmpty() || skills.isEmpty()) {
                continue;
            }
            int inter = 0;
            for (String s : req) {
                if (skills.contains(s)) {
                    inter++;
                }
            }
            if (inter == 0) {
                continue;
            }
            int union = req.size() + skills.size() - inter;
            scores.put(cand.uid(), (double) inter / union);
        }
        return topKByScore(scores, true);
    }

    private List<String> rankPlainCosine(List<StudentCandidate> eligible, EvaluationQuery query) {
        Map<String, Double> teamVec = new HashMap<>();
        for (String tag : query.requiredTags()) {
            teamVec.put(recommendationService.normalizeTag(tag), 1.0);
        }
        Map<String, Double> scores = new LinkedHashMap<>();
        for (StudentCandidate cand : eligible) {
            Map<String, Double> userVec = new HashMap<>();
            for (String skill : cand.explicitSkills()) {
                userVec.put(recommendationService.normalizeTag(skill), 1.0);
            }
            double sim = cosineSimilarity(teamVec, userVec);
            if (sim > 0.0) {
                scores.put(cand.uid(), sim);
            }
        }
        return topKByScore(scores, true);
    }

    private List<String> rankCosineWithTaxonomy(
            List<StudentCandidate> eligible,
            EvaluationQuery query,
            Taxonomy taxonomy
    ) {
        // Team vector with taxonomy expansion (0.5 skill->domain, 0.8 domain->skill), uniform baseWeight = 1.0
        Map<String, Double> teamVec = new HashMap<>();
        for (String tag : query.requiredTags()) {
            String nTag = recommendationService.normalizeTag(tag);
            double baseWeight = 1.0;
            teamVec.put(nTag, baseWeight);
            Set<String> domains = taxonomy.skillToDomains().get(nTag);
            if (domains != null) {
                for (String d : domains) {
                    teamVec.put(d, teamVec.getOrDefault(d, 0.0) + baseWeight * 0.5);
                }
            }
            List<String> subSkills = taxonomy.domainToSkills().get(nTag);
            if (subSkills != null) {
                for (String s : subSkills) {
                    teamVec.put(s, teamVec.getOrDefault(s, 0.0) + baseWeight * 0.8);
                }
            }
        }

        // User vector with taxonomy expansion (0.2 skill->domain), NO XP star weighting / decay / gap-filler boost
        Map<String, Double> scores = new LinkedHashMap<>();
        for (StudentCandidate cand : eligible) {
            Map<String, Double> userVec = new HashMap<>();
            for (String skill : cand.explicitSkills()) {
                String nSkill = recommendationService.normalizeTag(skill);
                double weight = 1.0;
                userVec.put(nSkill, userVec.getOrDefault(nSkill, 0.0) + weight);
                Set<String> domains = taxonomy.skillToDomains().get(nSkill);
                if (domains != null) {
                    for (String d : domains) {
                        userVec.put(d, userVec.getOrDefault(d, 0.0) + weight * 0.2);
                    }
                }
            }
            double sim = cosineSimilarity(teamVec, userVec);
            if (sim > 0.0) {
                scores.put(cand.uid(), sim);
            }
        }
        return topKByScore(scores, true);
    }

    /**
     * Exact mirror of {@link RecommendationService#getRecommendedTeammates(Long)}.
     */
    public List<String> rankScmsFull(
            List<StudentCandidate> eligible,
            EvaluationQuery query,
            Taxonomy taxonomy
    ) {
        Map<String, Double> teamVector = buildScmsTeamVector(query.requiredTags(), query.teamSkills(), taxonomy);
        Map<String, Double> scores = new LinkedHashMap<>();

        for (StudentCandidate cand : eligible) {
            Map<String, Double> userVector = buildScmsUserVector(cand, query.excludedTeamAwardId(), taxonomy);
            double similarity = cosineSimilarity(teamVector, userVector);
            if (similarity <= 0.0) {
                continue;
            }

            boolean isGapFiller = false;
            for (String reqTag : query.requiredTags()) {
                String nTag = recommendationService.normalizeTag(reqTag);
                if (!query.teamSkills().contains(nTag) && userVector.containsKey(nTag)) {
                    isGapFiller = true;
                    break;
                }
            }
            double finalScore = similarity * (isGapFiller ? 1.2 : 1.0) * 100.0;
            scores.put(cand.uid(), finalScore);
        }
        return topKByScore(scores, true);
    }

    public Map<String, Double> buildScmsTeamVector(
            Set<String> requiredTags,
            Set<String> teamSkills,
            Taxonomy taxonomy
    ) {
        Map<String, Double> teamVector = new HashMap<>();
        for (String tag : requiredTags) {
            String nTag = recommendationService.normalizeTag(tag);
            double baseWeight = teamSkills.contains(nTag) ? 0.8 : 1.5;
            teamVector.put(nTag, baseWeight);

            Set<String> domains = taxonomy.skillToDomains().get(nTag);
            if (domains != null) {
                for (String domain : domains) {
                    teamVector.put(domain, teamVector.getOrDefault(domain, 0.0) + baseWeight * 0.5);
                }
            }
            List<String> subSkills = taxonomy.domainToSkills().get(nTag);
            if (subSkills != null) {
                for (String skill : subSkills) {
                    teamVector.put(skill, teamVector.getOrDefault(skill, 0.0) + baseWeight * 0.8);
                }
            }
        }
        return teamVector;
    }

    public Map<String, Double> buildScmsUserVector(
            StudentCandidate cand,
            String excludedTeamAwardId,
            Taxonomy taxonomy
    ) {
        Map<String, Integer> tagXP = new LinkedHashMap<>();
        // Matches RecommendationService.loadCapabilityXpByUser: selected explicit tags start at 60 XP
        for (String skill : cand.explicitSkills()) {
            String nSkill = recommendationService.normalizeTag(skill);
            tagXP.merge(nSkill, 60, Math::max);
        }
        // Matches RecommendationService.calculateCapabilityVector: award XP added to domain & capability tags
        for (HistoricalAward aw : cand.awards()) {
            if (excludedTeamAwardId != null && excludedTeamAwardId.equals(aw.sourceTeamId())) {
                continue;
            }
            int grantedXP = computeAwardXpViaService(aw);
            for (String domainTag : aw.domainTags()) {
                String nDom = recommendationService.normalizeTag(domainTag);
                tagXP.put(nDom, tagXP.getOrDefault(nDom, 0) + grantedXP);
            }
            for (String capTag : aw.capabilityTags()) {
                String nCap = recommendationService.normalizeTag(capTag);
                tagXP.put(nCap, tagXP.getOrDefault(nCap, 0) + grantedXP);
            }
        }

        Map<String, Double> vector = new HashMap<>();
        for (Map.Entry<String, Integer> entry : tagXP.entrySet()) {
            String tag = entry.getKey();
            double weight = xpToScmsWeight(entry.getValue());
            vector.put(tag, vector.getOrDefault(tag, 0.0) + weight);

            Set<String> domains = taxonomy.skillToDomains().get(tag);
            if (domains != null) {
                for (String domain : domains) {
                    vector.put(domain, vector.getOrDefault(domain, 0.0) + (weight * 0.2));
                }
            }
        }
        return vector;
    }

    public static double cosineSimilarity(Map<String, Double> vec1, Map<String, Double> vec2) {
        if (vec1.isEmpty() || vec2.isEmpty()) {
            return 0.0;
        }
        double dot = 0.0;
        double norm1 = 0.0;
        double norm2 = 0.0;
        for (Map.Entry<String, Double> entry : vec1.entrySet()) {
            double v1 = entry.getValue();
            dot += v1 * vec2.getOrDefault(entry.getKey(), 0.0);
            norm1 += v1 * v1;
        }
        for (double v2 : vec2.values()) {
            norm2 += v2 * v2;
        }
        if (norm1 == 0.0 || norm2 == 0.0) {
            return 0.0;
        }
        return dot / (Math.sqrt(norm1) * Math.sqrt(norm2));
    }

    private static List<String> topKByScore(Map<String, Double> scores, boolean positiveOnly) {
        return scores.entrySet().stream()
                .filter(e -> !positiveOnly || e.getValue() > 0.0)
                .sorted((a, b) -> {
                    int cmp = Double.compare(b.getValue(), a.getValue());
                    return cmp != 0 ? cmp : a.getKey().compareTo(b.getKey());
                })
                .limit(TOP_K)
                .map(Map.Entry::getKey)
                .toList();
    }

    // -------------------------------------------------------------------------
    // 3. IR Metrics & Paired Bootstrap Statistical Testing
    // -------------------------------------------------------------------------

    public static double precisionAtK(List<String> rankedIds, Map<String, Integer> grades, int k) {
        if (k <= 0) {
            return 0.0;
        }
        int hits = 0;
        int limit = Math.min(k, rankedIds.size());
        for (int i = 0; i < limit; i++) {
            if (grades.getOrDefault(rankedIds.get(i), 0) >= 2) {
                hits++;
            }
        }
        return (double) hits / k;
    }

    public static double recallAtK(List<String> rankedIds, Map<String, Integer> grades, int k) {
        long totalRelevant = grades.values().stream().filter(g -> g >= 2).count();
        if (totalRelevant == 0 || k <= 0) {
            return 0.0;
        }
        int hits = 0;
        int limit = Math.min(k, rankedIds.size());
        for (int i = 0; i < limit; i++) {
            if (grades.getOrDefault(rankedIds.get(i), 0) >= 2) {
                hits++;
            }
        }
        return (double) hits / totalRelevant;
    }

    public static double mrr(List<String> rankedIds, Map<String, Integer> grades) {
        for (int i = 0; i < rankedIds.size(); i++) {
            if (grades.getOrDefault(rankedIds.get(i), 0) >= 2) {
                return 1.0 / (i + 1);
            }
        }
        return 0.0;
    }

    public static double ndcgAtK(List<String> rankedIds, Map<String, Integer> grades, int k) {
        if (k <= 0) {
            return 0.0;
        }
        double dcg = 0.0;
        int limit = Math.min(k, rankedIds.size());
        for (int i = 0; i < limit; i++) {
            int rel = grades.getOrDefault(rankedIds.get(i), 0);
            if (rel > 0) {
                dcg += (Math.pow(2.0, rel) - 1.0) / log2(i + 2.0);
            }
        }
        List<Integer> ideal = grades.values().stream()
                .filter(g -> g > 0)
                .sorted(Comparator.reverseOrder())
                .limit(k)
                .toList();
        double idcg = 0.0;
        for (int i = 0; i < ideal.size(); i++) {
            idcg += (Math.pow(2.0, ideal.get(i)) - 1.0) / log2(i + 2.0);
        }
        if (idcg == 0.0) {
            return 0.0;
        }
        return dcg / idcg;
    }

    public static double gapCoverageAt5(
            List<String> rankedIds,
            Set<String> missingCapabilities,
            Map<String, StudentCandidate> candidateByUid
    ) {
        if (missingCapabilities.isEmpty()) {
            return 0.0;
        }
        int covered = 0;
        int limit = Math.min(5, rankedIds.size());
        for (int i = 0; i < limit; i++) {
            StudentCandidate cand = candidateByUid.get(rankedIds.get(i));
            if (cand == null) {
                continue;
            }
            boolean fillsGap = false;
            for (String missing : missingCapabilities) {
                if (cand.explicitSkills().contains(missing)) {
                    fillsGap = true;
                    break;
                }
                for (HistoricalAward aw : cand.awards()) {
                    if (aw.capabilityTags().contains(missing)) {
                        fillsGap = true;
                        break;
                    }
                }
                if (fillsGap) {
                    break;
                }
            }
            if (fillsGap) {
                covered++;
            }
        }
        return covered / 5.0;
    }

    public static PairedComparisonResult pairedBootstrapComparison(
            String modelA,
            String modelB,
            String metric,
            double[] scoresA,
            double[] scoresB,
            int bootstrapSamples,
            long seed
    ) {
        if (scoresA.length != scoresB.length || scoresA.length == 0) {
            throw new IllegalArgumentException("Paired arrays must be non-empty and have identical lengths.");
        }
        int n = scoresA.length;
        double[] diffs = new double[n];
        double sumA = 0.0;
        double sumB = 0.0;
        double sumD = 0.0;
        for (int i = 0; i < n; i++) {
            sumA += scoresA[i];
            sumB += scoresB[i];
            diffs[i] = scoresA[i] - scoresB[i];
            sumD += diffs[i];
        }
        double meanA = sumA / n;
        double meanB = sumB / n;
        double meanDiff = sumD / n;

        double varSum = 0.0;
        for (double d : diffs) {
            double delta = d - meanDiff;
            varSum += delta * delta;
        }
        double sd = n > 1 ? Math.sqrt(varSum / (n - 1)) : 0.0;
        double cohensD = sd > 1e-12 ? meanDiff / sd : 0.0;
        double tStat = sd > 1e-12 ? meanDiff / (sd / Math.sqrt(n)) : 0.0;

        Random rng = new Random(seed);
        double[] bootMeans = new double[bootstrapSamples];
        double[] centeredDiffs = new double[n];
        for (int i = 0; i < n; i++) {
            centeredDiffs[i] = diffs[i] - meanDiff;
        }

        int extremeCount = 0;
        double absObserved = Math.abs(meanDiff);
        for (int b = 0; b < bootstrapSamples; b++) {
            double sampleSum = 0.0;
            double nullSum = 0.0;
            for (int i = 0; i < n; i++) {
                int idx = rng.nextInt(n);
                sampleSum += diffs[idx];
                nullSum += centeredDiffs[idx];
            }
            bootMeans[b] = sampleSum / n;
            if (Math.abs(nullSum / n) >= absObserved - 1e-12) {
                extremeCount++;
            }
        }
        Arrays.sort(bootMeans);
        double ciLow = percentile(bootMeans, 2.5);
        double ciHigh = percentile(bootMeans, 97.5);
        double pValue = absObserved <= 1e-12
                ? 1.0
                : (extremeCount + 1.0) / (bootstrapSamples + 1.0);

        return new PairedComparisonResult(
                modelA,
                modelB,
                metric,
                n,
                round4(meanA),
                round4(meanB),
                round4(meanDiff),
                round4(ciLow),
                round4(ciHigh),
                round6(pValue),
                round4(cohensD),
                round4(tStat),
                bootstrapSamples,
                seed
        );
    }

    private static double percentile(double[] sorted, double pct) {
        if (sorted.length == 0) {
            return 0.0;
        }
        double pos = (pct / 100.0) * (sorted.length - 1);
        int lo = (int) Math.floor(pos);
        int hi = Math.min(lo + 1, sorted.length - 1);
        double frac = pos - lo;
        return sorted[lo] * (1.0 - frac) + sorted[hi] * frac;
    }

    private static double log2(double x) {
        return Math.log(x) / Math.log(2.0);
    }

    private static double round4(double v) {
        return Math.round(v * 10_000.0) / 10_000.0;
    }

    private static double round6(double v) {
        return Math.round(v * 1_000_000.0) / 1_000_000.0;
    }

    // -------------------------------------------------------------------------
    // 4. Full Benchmark Runner & Markdown Report Formatter
    // -------------------------------------------------------------------------

    public BenchmarkReport runFullBenchmark(long seed, int bootstrapSamples) {
        BenchmarkDataset dataset = generateDataset(seed);
        Map<String, StudentCandidate> candidateByUid = dataset.candidates().stream()
                .collect(Collectors.toMap(StudentCandidate::uid, c -> c));

        Map<String, List<QueryMetricRow>> rowsByModel = new LinkedHashMap<>();
        for (String model : MODEL_ORDER) {
            rowsByModel.put(model, evaluateModel(model, dataset, candidateByUid));
        }

        Map<String, AggregatedMetrics> overall = new LinkedHashMap<>();
        Map<String, AggregatedMetrics> protocolA = new LinkedHashMap<>();
        Map<String, AggregatedMetrics> protocolB = new LinkedHashMap<>();
        Map<String, AggregatedMetrics> coldSlice = new LinkedHashMap<>();
        Map<String, AggregatedMetrics> warmSlice = new LinkedHashMap<>();

        List<EvaluationQuery> queries = dataset.queries();
        for (String model : MODEL_ORDER) {
            List<QueryMetricRow> rows = rowsByModel.get(model);
            overall.put(model, aggregateRows(rows, queries, q -> true));
            protocolA.put(model, aggregateRows(rows, queries, q -> q.protocol() == Protocol.PROTOCOL_A_LOMO));
            protocolB.put(model, aggregateRows(rows, queries, q -> q.protocol() == Protocol.PROTOCOL_B_GAP_FILL));
            coldSlice.put(model, aggregateRows(rows, queries, EvaluationQuery::coldStartSlice));
            warmSlice.put(model, aggregateRows(rows, queries, q -> !q.coldStartSlice()));
        }

        double[] scmsNdcg10 = extractNdcg10(rowsByModel.get("SCMS-Full"));
        List<PairedComparisonResult> pairedTests = List.of(
                pairedBootstrapComparison("SCMS-Full", "Jaccard", "NDCG@10",
                        scmsNdcg10, extractNdcg10(rowsByModel.get("Jaccard")), bootstrapSamples, seed),
                pairedBootstrapComparison("SCMS-Full", "PlainCosine", "NDCG@10",
                        scmsNdcg10, extractNdcg10(rowsByModel.get("PlainCosine")), bootstrapSamples, seed),
                pairedBootstrapComparison("SCMS-Full", "Cosine+Taxonomy", "NDCG@10",
                        scmsNdcg10, extractNdcg10(rowsByModel.get("Cosine+Taxonomy")), bootstrapSamples, seed)
        );

        int coldCandidates = (int) dataset.candidates().stream().filter(StudentCandidate::coldStart).count();
        int protoACount = (int) queries.stream().filter(q -> q.protocol() == Protocol.PROTOCOL_A_LOMO).count();
        int protoBCount = (int) queries.stream().filter(q -> q.protocol() == Protocol.PROTOCOL_B_GAP_FILL).count();
        int coldQCount = (int) queries.stream().filter(EvaluationQuery::coldStartSlice).count();

        return new BenchmarkReport(
                seed,
                dataset.candidates().size(),
                coldCandidates,
                queries.size(),
                protoACount,
                protoBCount,
                coldQCount,
                queries.size() - coldQCount,
                dataset.taxonomy().domains().size(),
                dataset.taxonomy().allSkills().size(),
                overall,
                protocolA,
                protocolB,
                coldSlice,
                warmSlice,
                pairedTests
        );
    }

    private List<QueryMetricRow> evaluateModel(
            String modelName,
            BenchmarkDataset dataset,
            Map<String, StudentCandidate> candidateByUid
    ) {
        List<QueryMetricRow> rows = new ArrayList<>(dataset.queries().size());
        for (int qi = 0; qi < dataset.queries().size(); qi++) {
            EvaluationQuery query = dataset.queries().get(qi);
            if ("Random".equals(modelName)) {
                // Average Random baseline across 10 deterministic seeds (42..51)
                double p5 = 0.0, r10 = 0.0, mrrSum = 0.0, n5 = 0.0, n10 = 0.0, gap5 = 0.0;
                double hit5 = 0.0, hit10 = 0.0;
                for (long s = 42L; s <= 51L; s++) {
                    Random rng = new Random(s * 1009L + qi);
                    List<String> ranked = rankCandidates(modelName, query, dataset, rng);
                    p5 += precisionAtK(ranked, query.relevanceGrades(), 5);
                    r10 += recallAtK(ranked, query.relevanceGrades(), 10);
                    mrrSum += mrr(ranked, query.relevanceGrades());
                    n5 += ndcgAtK(ranked, query.relevanceGrades(), 5);
                    n10 += ndcgAtK(ranked, query.relevanceGrades(), 10);
                    gap5 += gapCoverageAt5(ranked, query.missingCapabilities(), candidateByUid);
                    if (query.heldOutUid() != null) {
                        hit5 += ranked.subList(0, Math.min(5, ranked.size())).contains(query.heldOutUid()) ? 1.0 : 0.0;
                        hit10 += ranked.contains(query.heldOutUid()) ? 1.0 : 0.0;
                    }
                }
                rows.add(new QueryMetricRow(
                        query.queryId(),
                        p5 / 10.0,
                        r10 / 10.0,
                        mrrSum / 10.0,
                        n5 / 10.0,
                        n10 / 10.0,
                        gap5 / 10.0,
                        query.heldOutUid() != null ? hit5 / 10.0 : null,
                        query.heldOutUid() != null ? hit10 / 10.0 : null
                ));
            } else {
                List<String> ranked = rankCandidates(modelName, query, dataset, null);
                Double hit5 = null;
                Double hit10 = null;
                if (query.heldOutUid() != null) {
                    hit5 = ranked.subList(0, Math.min(5, ranked.size())).contains(query.heldOutUid()) ? 1.0 : 0.0;
                    hit10 = ranked.contains(query.heldOutUid()) ? 1.0 : 0.0;
                }
                rows.add(new QueryMetricRow(
                        query.queryId(),
                        precisionAtK(ranked, query.relevanceGrades(), 5),
                        recallAtK(ranked, query.relevanceGrades(), 10),
                        mrr(ranked, query.relevanceGrades()),
                        ndcgAtK(ranked, query.relevanceGrades(), 5),
                        ndcgAtK(ranked, query.relevanceGrades(), 10),
                        gapCoverageAt5(ranked, query.missingCapabilities(), candidateByUid),
                        hit5,
                        hit10
                ));
            }
        }
        return rows;
    }

    private static AggregatedMetrics aggregateRows(
            List<QueryMetricRow> rows,
            List<EvaluationQuery> queries,
            java.util.function.Predicate<EvaluationQuery> filter
    ) {
        int count = 0;
        double p5 = 0.0, r10 = 0.0, mrrSum = 0.0, n5 = 0.0, n10 = 0.0, gap5 = 0.0;
        int lomoCount = 0;
        double hit5 = 0.0, hit10 = 0.0;
        for (int i = 0; i < queries.size(); i++) {
            if (!filter.test(queries.get(i))) {
                continue;
            }
            QueryMetricRow row = rows.get(i);
            count++;
            p5 += row.precisionAt5();
            r10 += row.recallAt10();
            mrrSum += row.mrr();
            n5 += row.ndcgAt5();
            n10 += row.ndcgAt10();
            gap5 += row.gapCoverageAt5();
            if (row.lomoHitAt5() != null) {
                lomoCount++;
                hit5 += row.lomoHitAt5();
                hit10 += row.lomoHitAt10();
            }
        }
        if (count == 0) {
            return new AggregatedMetrics(0, 0, 0, 0, 0, 0, 0, null, null);
        }
        return new AggregatedMetrics(
                count,
                round4(p5 / count),
                round4(r10 / count),
                round4(mrrSum / count),
                round4(n5 / count),
                round4(n10 / count),
                round4(gap5 / count),
                lomoCount > 0 ? round4(hit5 / lomoCount) : null,
                lomoCount > 0 ? round4(hit10 / lomoCount) : null
        );
    }

    private static double[] extractNdcg10(List<QueryMetricRow> rows) {
        double[] arr = new double[rows.size()];
        for (int i = 0; i < rows.size(); i++) {
            arr[i] = rows.get(i).ndcgAt10();
        }
        return arr;
    }

    public static String renderMarkdownReport(BenchmarkReport r) {
        StringBuilder sb = new StringBuilder();
        sb.append("# SCMS Teammate Recommendation Offline Evaluation & Ablation Report\n\n");
        sb.append("> Reproducible, zero-external-dependency offline IR/RecSys benchmark for `RecommendationService.getRecommendedTeammates` (`seed = ")
                .append(r.seed()).append("`, `Top-10` ranking).\n\n");

        sb.append("## 1. Experimental Protocol & Dataset\n\n");
        sb.append("- **Taxonomy**: ").append(r.domainCount()).append(" competition domains × ")
                .append(r.skillCount() / r.domainCount()).append(" capabilities = **").append(r.skillCount())
                .append(" skills** mirroring SCMS's `Domain <-> Capability` bipartite graph.\n");
        sb.append("- **Candidate Pool**: **").append(r.totalCandidates()).append(" synthetic students** (including **")
                .append(r.coldStartCandidates()).append("** cold-start newcomers = ")
                .append(String.format(Locale.ROOT, "%.0f%%", 100.0 * r.coldStartCandidates() / r.totalCandidates()))
                .append(" with 0 historical awards and 1–2 explicit tags).\n");
        sb.append("- **Evaluation Queries (`n = ").append(r.totalQueries()).append("`)**:\n");
        sb.append("  1. **Protocol A — Leave-One-Member-Out (LOMO) Team Reconstruction (`n = ").append(r.protocolAQueries())
                .append("`)**: Hold out 1 real member from each 3–4 member winning team; build recruitment requirements including domain-level/sibling tags; prevent target leakage by excluding the held-out team's own award from candidate histories. Ground truth: held-out teammate = grade `3`, strong exact gap-fillers = grade `2`, partial/adjacent = grade `1`, unrelated = grade `0`.\n");
        sb.append("  2. **Protocol B — Complementary Gap-Filling Recruitment (`n = ").append(r.protocolBQueries())
                .append("`, incl. 20 cold-start-heavy cases)**: Graded relevance (`0..3`) derived from a continuous latent-competence utility (latent skill mastery + smooth `exp(-0.35*years)` recency + team gap complementarity), intentionally decoupled from SCMS's discrete `3/5/10` star thresholds and `1.2x` boost.\n");
        sb.append("- **Cold-Start vs. Warm Slices**: Cold-Start slice = **").append(r.coldStartSliceQueries())
                .append(" queries** (LOMO cold-start targets + Protocol B cold-start-heavy recruitments); Warm slice = **")
                .append(r.warmSliceQueries()).append(" queries**.\n");
        sb.append("- **Six Models Compared**:\n");
        sb.append("  - `Random`: 10-seed average (`seeds 42..51`).\n");
        sb.append("  - `Popularity`: global historical award XP ranking (ignores recruitment tags).\n");
        sb.append("  - `Jaccard`: unweighted `|required ∩ explicit| / |required ∪ explicit|`.\n");
        sb.append("  - `PlainCosine`: binary cosine similarity on raw tags (no taxonomy, no XP/decay, no gap boost).\n");
        sb.append("  - `Cosine+Taxonomy`: adds SCMS `skillToDomain` (`0.5/0.2`) & `domainToSkill` (`0.8`) expansion without XP star weights or gap-filler boost.\n");
        sb.append("  - `SCMS-Full`: exact `RecommendationService.getRecommendedTeammates` scoring (taxonomy expansion + XP star weights `3/5/10` + `0.8^years` award decay + `1.5/0.8` team gap vector + `1.2x` gap-filler boost).\n\n");

        sb.append("## 2. Overall 6-Model Benchmark Comparison (`n = ").append(r.totalQueries()).append("`)\n\n");
        appendMetricTable(sb, r.overall(), false);

        sb.append("\n## 3. Protocol Breakdown: Protocol A (LOMO) vs. Protocol B (Gap-Fill)\n\n");
        sb.append("### 3.1 Protocol A — LOMO Team Reconstruction (`n = ").append(r.protocolAQueries()).append("`)\n\n");
        appendMetricTable(sb, r.protocolA(), true);

        sb.append("\n### 3.2 Protocol B — Complementary Gap-Filling (`n = ").append(r.protocolBQueries()).append("`)\n\n");
        appendMetricTable(sb, r.protocolB(), false);

        sb.append("\n## 4. Cold-Start vs. Warm Slice Analysis\n\n");
        sb.append("### 4.1 Cold-Start Slice (`n = ").append(r.coldStartSliceQueries()).append("`)\n\n");
        appendMetricTable(sb, r.coldStartSlice(), false);

        sb.append("\n### 4.2 Warm Slice (`n = ").append(r.warmSliceQueries()).append("`)\n\n");
        appendMetricTable(sb, r.warmSlice(), false);

        sb.append("\n## 5. Paired Statistical Significance on NDCG@10 (`B = ")
                .append(r.pairedTests().get(0).bootstrapSamples())
                .append("`, `seed = ").append(r.seed()).append("`)\n\n");
        sb.append("| Comparison | n | Mean A | Mean B | Mean Diff (A - B) | 95% Bootstrap CI | Two-Sided p-value | Paired Cohen's d | Paired t |\n");
        sb.append("|---|---:|---:|---:|---:|---|---:|---:|---:|\n");
        for (PairedComparisonResult p : r.pairedTests()) {
            sb.append(String.format(Locale.ROOT,
                    "| `%s` vs `%s` | %d | %.4f | %.4f | %+.4f | [%+.4f, %+.4f] | %.6f | %+.4f | %+.4f |\n",
                    p.modelA(), p.modelB(), p.nPairs(), p.meanA(), p.meanB(), p.meanDiff(),
                    p.ciLow(), p.ciHigh(), p.twoSidedPValue(), p.cohensD(), p.tStatistic()));
        }

        AggregatedMetrics plain = r.overall().get("PlainCosine");
        AggregatedMetrics tax = r.overall().get("Cosine+Taxonomy");
        AggregatedMetrics full = r.overall().get("SCMS-Full");
        AggregatedMetrics fullCold = r.coldStartSlice().get("SCMS-Full");
        AggregatedMetrics taxCold = r.coldStartSlice().get("Cosine+Taxonomy");
        AggregatedMetrics fullWarm = r.warmSlice().get("SCMS-Full");
        AggregatedMetrics taxWarm = r.warmSlice().get("Cosine+Taxonomy");

        sb.append("\n## 6. Key Ablation Insights\n\n");
        sb.append(String.format(Locale.ROOT,
                "1. **Taxonomy Expansion (`PlainCosine` → `Cosine+Taxonomy`)**: Adding bidirectional `Domain <-> Capability` expansion shifts overall NDCG@10 from `%.4f` to `%.4f` (`%+.4f`) and Recall@10 from `%.4f` to `%.4f`, recovering candidates whose profiles list specific skills while recruitments specify domain-level or sibling tags.\n",
                plain.ndcgAt10(), tax.ndcgAt10(), tax.ndcgAt10() - plain.ndcgAt10(),
                plain.recallAt10(), tax.recallAt10()));
        sb.append(String.format(Locale.ROOT,
                "2. **XP Star Weighting + Time Decay + Gap-Filler Boost (`Cosine+Taxonomy` → `SCMS-Full`)**: Overall NDCG@10 moves from `%.4f` to `%.4f` (`%+.4f`), Precision@5 from `%.4f` to `%.4f`, and Gap-Coverage@5 from `%.4f` to `%.4f`.\n",
                tax.ndcgAt10(), full.ndcgAt10(), full.ndcgAt10() - tax.ndcgAt10(),
                tax.precisionAt5(), full.precisionAt5(), tax.gapCoverageAt5(), full.gapCoverageAt5()));
        sb.append(String.format(Locale.ROOT,
                "3. **Warm vs. Cold-Start Trade-Off**: On the Warm slice (`n = %d`), `SCMS-Full` achieves NDCG@10 = `%.4f` vs `Cosine+Taxonomy` `%.4f` (`%+.4f`). On the Cold-Start slice (`n = %d`), `SCMS-Full` achieves NDCG@10 = `%.4f` vs `Cosine+Taxonomy` `%.4f` (`%+.4f`), illustrating how XP-heavy weighting (3/5/10) can favor award-rich veterans over 0-award newcomers when both match the required skill.\n",
                r.warmSliceQueries(), fullWarm.ndcgAt10(), taxWarm.ndcgAt10(), fullWarm.ndcgAt10() - taxWarm.ndcgAt10(),
                r.coldStartSliceQueries(), fullCold.ndcgAt10(), taxCold.ndcgAt10(), fullCold.ndcgAt10() - taxCold.ndcgAt10()));

        sb.append("\n## 7. Honest Limitations & Future Work\n\n");
        sb.append("1. **Synthetic Offline Benchmark vs. Real Online Logs**: Because SCMS has not yet accumulated production click/invitation-acceptance logs at scale, this harness evaluates on a deterministic synthetic cohort (`N = 200`, `100` queries). Offline metrics validate algorithmic soundness and ablation directionality, not live conversion rate.\n");
        sb.append("2. **Hand-Tuned Heuristic Weights**: Current constants (`1.5/0.8`, `0.5/0.8/0.2`, `3/5/10`, `0.8^years`, `1.2x`) are domain-engineered heuristics rather than learned parameters. Once real invitation/acceptance logs are collected, replacing the final scorer with a lightweight Learning-to-Rank model (e.g., GBDT/LambdaMART) using these features as inputs is a natural next step.\n");
        sb.append("3. **Cold-Start Popularity Bias**: Award XP boosts verified seniors (`weight = 10.0`) over 0-award newcomers (`weight = 3.0`), creating exposure bias against talented freshmen. Future work should introduce cold-start exploration (e.g., smooth log-XP scaling, course/project-verified skill priors, or ε-greedy / Thompson sampling slots in Top-10).\n");
        sb.append("4. **Multi-Objective Team Constraints**: Current scoring ranks candidates independently without modeling teammate availability, concurrent team load, or Top-K skill diversity across multiple open roles.\n");

        return sb.toString();
    }

    private static void appendMetricTable(
            StringBuilder sb,
            Map<String, AggregatedMetrics> map,
            boolean includeLomoHits
    ) {
        if (includeLomoHits) {
            sb.append("| Model | P@5 | R@10 | MRR | NDCG@5 | NDCG@10 | Gap-Cov@5 | LOMO Hit@5 | LOMO Hit@10 |\n");
            sb.append("|---|---:|---:|---:|---:|---:|---:|---:|---:|\n");
        } else {
            sb.append("| Model | P@5 | R@10 | MRR | NDCG@5 | NDCG@10 | Gap-Cov@5 |\n");
            sb.append("|---|---:|---:|---:|---:|---:|---:|\n");
        }
        for (String model : MODEL_ORDER) {
            AggregatedMetrics m = map.get(model);
            if (includeLomoHits) {
                sb.append(String.format(Locale.ROOT,
                        "| `%s` | %.4f | %.4f | %.4f | %.4f | %.4f | %.4f | %.4f | %.4f |\n",
                        model, m.precisionAt5(), m.recallAt10(), m.mrr(),
                        m.ndcgAt5(), m.ndcgAt10(), m.gapCoverageAt5(),
                        m.lomoHitAt5() != null ? m.lomoHitAt5() : 0.0,
                        m.lomoHitAt10() != null ? m.lomoHitAt10() : 0.0));
            } else {
                sb.append(String.format(Locale.ROOT,
                        "| `%s` | %.4f | %.4f | %.4f | %.4f | %.4f | %.4f |\n",
                        model, m.precisionAt5(), m.recallAt10(), m.mrr(),
                        m.ndcgAt5(), m.ndcgAt10(), m.gapCoverageAt5()));
            }
        }
    }
}

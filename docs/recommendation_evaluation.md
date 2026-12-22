# SCMS Teammate Recommendation Offline Evaluation & Ablation Report

> Reproducible, zero-external-dependency offline IR/RecSys benchmark for `RecommendationService.getRecommendedTeammates` (`seed = 42`, `Top-10` ranking).

## 1. Experimental Protocol & Dataset

- **Taxonomy**: 6 competition domains × 5 capabilities = **30 skills** mirroring SCMS's `Domain <-> Capability` bipartite graph.
- **Candidate Pool**: **200 synthetic students** (including **50** cold-start newcomers = 25% with 0 historical awards and 1–2 explicit tags).
- **Evaluation Queries (`n = 100`)**:
  1. **Protocol A — Leave-One-Member-Out (LOMO) Team Reconstruction (`n = 60`)**: Hold out 1 real member from each 3–4 member winning team; build recruitment requirements including domain-level/sibling tags; prevent target leakage by excluding the held-out team's own award from candidate histories. Ground truth: held-out teammate = grade `3`, strong exact gap-fillers = grade `2`, partial/adjacent = grade `1`, unrelated = grade `0`.
  2. **Protocol B — Complementary Gap-Filling Recruitment (`n = 40`, incl. 20 cold-start-heavy cases)**: Graded relevance (`0..3`) derived from a continuous latent-competence utility (latent skill mastery + smooth `exp(-0.35*years)` recency + team gap complementarity), intentionally decoupled from SCMS's discrete `3/5/10` star thresholds and `1.2x` boost.
- **Cold-Start vs. Warm Slices**: Cold-Start slice = **32 queries** (LOMO cold-start targets + Protocol B cold-start-heavy recruitments); Warm slice = **68 queries**.
- **Six Models Compared**:
  - `Random`: 10-seed average (`seeds 42..51`).
  - `Popularity`: global historical award XP ranking (ignores recruitment tags).
  - `Jaccard`: unweighted `|required ∩ explicit| / |required ∪ explicit|`.
  - `PlainCosine`: binary cosine similarity on raw tags (no taxonomy, no XP/decay, no gap boost).
  - `Cosine+Taxonomy`: adds SCMS `skillToDomain` (`0.5/0.2`) & `domainToSkill` (`0.8`) expansion without XP star weights or gap-filler boost.
  - `SCMS-Full`: exact `RecommendationService.getRecommendedTeammates` scoring (taxonomy expansion + XP star weights `3/5/10` + `0.8^years` award decay + `1.5/0.8` team gap vector + `1.2x` gap-filler boost).

## 2. Overall 6-Model Benchmark Comparison (`n = 100`)

| Model | P@5 | R@10 | MRR | NDCG@5 | NDCG@10 | Gap-Cov@5 |
|---|---:|---:|---:|---:|---:|---:|
| `Random` | 0.0412 | 0.0489 | 0.1137 | 0.0543 | 0.0693 | 0.1908 |
| `Popularity` | 0.2040 | 0.1916 | 0.4065 | 0.1957 | 0.2203 | 0.2820 |
| `Jaccard` | 0.2040 | 0.2311 | 0.4292 | 0.2653 | 0.3029 | 0.7460 |
| `PlainCosine` | 0.1980 | 0.2163 | 0.4004 | 0.2506 | 0.2868 | 0.7140 |
| `Cosine+Taxonomy` | 0.3360 | 0.3529 | 0.5539 | 0.3685 | 0.4387 | 0.9420 |
| `SCMS-Full` | 0.4180 | 0.4287 | 0.6028 | 0.4262 | 0.5009 | 0.9800 |

## 3. Protocol Breakdown: Protocol A (LOMO) vs. Protocol B (Gap-Fill)

### 3.1 Protocol A — LOMO Team Reconstruction (`n = 60`)

| Model | P@5 | R@10 | MRR | NDCG@5 | NDCG@10 | Gap-Cov@5 | LOMO Hit@5 | LOMO Hit@10 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| `Random` | 0.0413 | 0.0479 | 0.1083 | 0.0594 | 0.0746 | 0.1833 | 0.0300 | 0.0633 |
| `Popularity` | 0.2033 | 0.1892 | 0.3903 | 0.1862 | 0.2175 | 0.2767 | 0.0667 | 0.1500 |
| `Jaccard` | 0.1567 | 0.2247 | 0.3543 | 0.2511 | 0.3003 | 0.6633 | 0.2000 | 0.4167 |
| `PlainCosine` | 0.1467 | 0.1984 | 0.3543 | 0.2409 | 0.2824 | 0.6267 | 0.2000 | 0.3833 |
| `Cosine+Taxonomy` | 0.3033 | 0.3438 | 0.5067 | 0.3778 | 0.4518 | 0.9133 | 0.3167 | 0.5333 |
| `SCMS-Full` | 0.3767 | 0.4128 | 0.6304 | 0.4546 | 0.5254 | 0.9700 | 0.3667 | 0.6167 |

### 3.2 Protocol B — Complementary Gap-Filling (`n = 40`)

| Model | P@5 | R@10 | MRR | NDCG@5 | NDCG@10 | Gap-Cov@5 |
|---|---:|---:|---:|---:|---:|---:|
| `Random` | 0.0410 | 0.0504 | 0.1219 | 0.0465 | 0.0614 | 0.2020 |
| `Popularity` | 0.2050 | 0.1953 | 0.4307 | 0.2101 | 0.2245 | 0.2900 |
| `Jaccard` | 0.2750 | 0.2407 | 0.5415 | 0.2865 | 0.3069 | 0.8700 |
| `PlainCosine` | 0.2750 | 0.2432 | 0.4694 | 0.2650 | 0.2935 | 0.8450 |
| `Cosine+Taxonomy` | 0.3850 | 0.3665 | 0.6246 | 0.3544 | 0.4189 | 0.9850 |
| `SCMS-Full` | 0.4800 | 0.4525 | 0.5612 | 0.3836 | 0.4640 | 0.9950 |

## 4. Cold-Start vs. Warm Slice Analysis

### 4.1 Cold-Start Slice (`n = 32`)

| Model | P@5 | R@10 | MRR | NDCG@5 | NDCG@10 | Gap-Cov@5 |
|---|---:|---:|---:|---:|---:|---:|
| `Random` | 0.0388 | 0.0475 | 0.1035 | 0.0504 | 0.0635 | 0.1850 |
| `Popularity` | 0.1688 | 0.1696 | 0.3482 | 0.1652 | 0.1765 | 0.2438 |
| `Jaccard` | 0.2125 | 0.2738 | 0.4226 | 0.2540 | 0.3077 | 0.7688 |
| `PlainCosine` | 0.2000 | 0.2608 | 0.3529 | 0.2333 | 0.2920 | 0.7313 |
| `Cosine+Taxonomy` | 0.3188 | 0.3934 | 0.4781 | 0.3252 | 0.4158 | 0.9188 |
| `SCMS-Full` | 0.4063 | 0.4787 | 0.5138 | 0.3707 | 0.4643 | 0.9813 |

### 4.2 Warm Slice (`n = 68`)

| Model | P@5 | R@10 | MRR | NDCG@5 | NDCG@10 | Gap-Cov@5 |
|---|---:|---:|---:|---:|---:|---:|
| `Random` | 0.0424 | 0.0495 | 0.1185 | 0.0561 | 0.0721 | 0.1935 |
| `Popularity` | 0.2206 | 0.2020 | 0.4339 | 0.2101 | 0.2409 | 0.3000 |
| `Jaccard` | 0.2000 | 0.2110 | 0.4323 | 0.2706 | 0.3007 | 0.7353 |
| `PlainCosine` | 0.1971 | 0.1953 | 0.4227 | 0.2587 | 0.2843 | 0.7059 |
| `Cosine+Taxonomy` | 0.3441 | 0.3338 | 0.5895 | 0.3889 | 0.4494 | 0.9529 |
| `SCMS-Full` | 0.4235 | 0.4051 | 0.6446 | 0.4523 | 0.5181 | 0.9794 |

## 5. Paired Statistical Significance on NDCG@10 (`B = 10000`, `seed = 42`)

| Comparison | n | Mean A | Mean B | Mean Diff (A - B) | 95% Bootstrap CI | Two-Sided p-value | Paired Cohen's d | Paired t |
|---|---:|---:|---:|---:|---|---:|---:|---:|
| `SCMS-Full` vs `Jaccard` | 100 | 0.5009 | 0.3029 | +0.1979 | [+0.1604, +0.2347] | 0.000100 | +1.0431 | +10.4308 |
| `SCMS-Full` vs `PlainCosine` | 100 | 0.5009 | 0.2868 | +0.2141 | [+0.1779, +0.2498] | 0.000100 | +1.1641 | +11.6412 |
| `SCMS-Full` vs `Cosine+Taxonomy` | 100 | 0.5009 | 0.4387 | +0.0622 | [+0.0388, +0.0853] | 0.000100 | +0.5320 | +5.3203 |

## 6. Key Ablation Insights

1. **Taxonomy Expansion (`PlainCosine` → `Cosine+Taxonomy`)**: Adding bidirectional `Domain <-> Capability` expansion shifts overall NDCG@10 from `0.2868` to `0.4387` (`+0.1519`) and Recall@10 from `0.2163` to `0.3529`, recovering candidates whose profiles list specific skills while recruitments specify domain-level or sibling tags.
2. **XP Star Weighting + Time Decay + Gap-Filler Boost (`Cosine+Taxonomy` → `SCMS-Full`)**: Overall NDCG@10 moves from `0.4387` to `0.5009` (`+0.0622`), Precision@5 from `0.3360` to `0.4180`, and Gap-Coverage@5 from `0.9420` to `0.9800`.
3. **Warm vs. Cold-Start Trade-Off**: On the Warm slice (`n = 68`), `SCMS-Full` achieves NDCG@10 = `0.5181` vs `Cosine+Taxonomy` `0.4494` (`+0.0687`). On the Cold-Start slice (`n = 32`), `SCMS-Full` achieves NDCG@10 = `0.4643` vs `Cosine+Taxonomy` `0.4158` (`+0.0485`), illustrating how XP-heavy weighting (3/5/10) can favor award-rich veterans over 0-award newcomers when both match the required skill.

## 7. Honest Limitations & Future Work

1. **Synthetic Offline Benchmark vs. Real Online Logs**: Because SCMS has not yet accumulated production click/invitation-acceptance logs at scale, this harness evaluates on a deterministic synthetic cohort (`N = 200`, `100` queries). Offline metrics validate algorithmic soundness and ablation directionality, not live conversion rate.
2. **Hand-Tuned Heuristic Weights**: Current constants (`1.5/0.8`, `0.5/0.8/0.2`, `3/5/10`, `0.8^years`, `1.2x`) are domain-engineered heuristics rather than learned parameters. Once real invitation/acceptance logs are collected, replacing the final scorer with a lightweight Learning-to-Rank model (e.g., GBDT/LambdaMART) using these features as inputs is a natural next step.
3. **Cold-Start Popularity Bias**: Award XP boosts verified seniors (`weight = 10.0`) over 0-award newcomers (`weight = 3.0`), creating exposure bias against talented freshmen. Future work should introduce cold-start exploration (e.g., smooth log-XP scaling, course/project-verified skill priors, or ε-greedy / Thompson sampling slots in Top-10).
4. **Multi-Objective Team Constraints**: Current scoring ranks candidates independently without modeling teammate availability, concurrent team load, or Top-K skill diversity across multiple open roles.

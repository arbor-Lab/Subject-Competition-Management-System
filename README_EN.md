# Subject Competition Management System (SCMS)

[中文](README.md) | **English**

A university subject competition lifecycle management and intelligent team-matching platform built with Spring Boot 3.5 + Vue 3 + TypeScript + MySQL, covering competition publishing, team recruitment, submission version management, conflict-of-interest-avoiding review and appeal arbitration, real-time friend and group messaging, multi-dimensional capability profiling, and teammate/competition recommendations.

## Core Features

- **BCNF-Normalized Data Modeling**: Covers 44 business tables (`src/main/resources/sql/schema.sql`), enforcing business invariants at the database layer through foreign keys, `CHECK` constraints, and generated-column unique indexes (e.g., `captain_slot` enforcing a single captain per team).
- **Capability Profiling & Intelligent Recommendation**: Combines user skill tags, two-tier "domain–skill" mapping expansion, time-decayed historical award XP (`0.8^years`), and team skill-gap filling weights (gap demand weight `1.5` and `1.2×` gap-fill boost) to provide cosine-similarity matching recommendations for teammates, advisors, and competitions (`RecommendationService`); teammate endorsements (`EndorsementService`) are used for personal skill profiles and radar chart statistics, and do not directly participate in recommendation ranking weights.
- **Real-Time Messaging & Reminders**: Built on STOMP over WebSocket (SockJS-compatible) with connection-stage JWT authentication, supporting private chat, in-team group chat, and scheduled reminders for key competition milestones.
- **AI Assistant with Fallback & Automatic Tag Classification**: Supports rule-based Q&A, skill analysis, and team-building advice (`AiAssistantFacade`), as well as automatic text classification endpoints constrained by the ACTIVE tag catalog, confidence thresholds, and resource ownership verification (`POST /api/tags/auto-classify`, `/apply`, `TagAutoClassifyService`; see [docs/tag_auto_classify_migration.md](docs/tag_auto_classify_migration.md) for database migration notes), with integrated fallback handling and Micrometer metrics instrumentation.
- **RBAC Security & Authentication**: Stateless authentication with Spring Security + JWT, separating permission boundaries across students, teachers, experts, department administrators, and system administrators.

## Tech Stack

| Layer | Stack |
|---|---|
| Backend Framework | Java 17, Spring Boot 3.5.11, Spring Data JPA, Spring Security, Spring WebSocket |
| Data Storage & Caching | MySQL 8, Redis (configurable), H2 (integration tests) |
| Frontend Framework | Vue 3, TypeScript, Vite, Pinia, Vue Router, Element Plus, Tailwind CSS, vue-i18n |
| Real-Time Communication | STOMP (`@stomp/stompjs`) + SockJS |

## Quick Start

### 1. Initialize the Database

Create the MySQL database `scms`, then import the schema and sample data scripts in order:

```bash
mysql -u root -p scms < src/main/resources/sql/schema.sql
mysql -u root -p scms < src/main/resources/sql/data.sql
```

### 2. Configure Environment Variables & Start the Backend

Set the environment variables by referring to `src/main/resources/application-example.properties`:

```bash
export SCMS_DB_USER=root
export SCMS_DB_PASSWORD=your_password
export SCMS_JWT_SECRET=your_strong_jwt_secret

./mvnw spring-boot:run
```

The backend listens on `http://localhost:8081` by default.

### 3. Start the Frontend

```bash
cd frontend
npm install
npm run dev
```

## Testing & Build

```bash
# Backend unit and integration tests (using H2 in-memory database)
./mvnw test

# Frontend TypeScript type check and production build
cd frontend && npm run build
```

## Benchmarks & Evaluation Reports

This project includes 3 reproducible reports covering engineering optimization, recommendation evaluation, and concurrency/indexing benchmarks:

1. **[SCMS Backend Performance Optimization & Load Testing Report](docs/performance_benchmark.md)**
   - **N+1 Query Elimination in Recommendations**: Teammate recommendation SQL queries reduced from `348 → 16` (-95.4%) for 40 candidates and `665 → 11` (-98.3%) for 80 candidates, improving scaling from O(N) to O(1); advisor recommendation SQL queries remain constant at `9` across 20 → 40 candidates.
   - **Redis Cache-Aside**: `GET /api/competitions?page=0&size=20` at 50 concurrency increased QPS from `177.52 → 818.97~1840.32` (conservative 4.6×), reduced P99 latency from `515.80ms → 107.81~199.52ms`, with a `99.92%` hit rate; `GET /api/recommendations/teammates/1` at 50 concurrency increased QPS from `344.20 → 1158.91~2013.68` (conservative 3.37×), with a `≈100%` hit rate.
   - **Concurrency Oversell Prevention Verification**: `@Version` + `OPTIMISTIC_FORCE_INCREMENT`; 50 threads competing for the last 1 slot → 1 succeeded / 40 rejected as full / 9 optimistic lock conflicts / final member count 3.
2. **[SCMS Teammate Recommendation Offline Evaluation & Ablation Report](docs/recommendation_evaluation.md)**
   - **6-Model Offline Ablation Evaluation** (deterministic synthetic dataset `seed = 42`, 200 candidate students including 50 cold-start newcomers, 100 queries = 60 LOMO + 40 gap-filling, Top-10 ranking): `SCMS-Full` achieves overall `NDCG@10 = 0.5009`, `P@5 = 0.4180`, `R@10 = 0.4287`, `MRR = 0.6028`, and `Gap-Cov@5 = 0.9800`.
   - **Statistical Significance & Limitations**: Outperforms `PlainCosine` (`0.2868`), `Jaccard` (`0.3029`), and `Cosine+Taxonomy` (`0.4387`) with paired Bootstrap tests (`B = 10000`, `p = 0.000100`); the report also discloses the synthetic evaluation protocol and cold-start exposure bias limitations.
3. **[SCMS Concurrency Control & 20k-Row Index `EXPLAIN ANALYZE` Benchmark](docs/concurrency_and_index_benchmark.md)**
   - **Comparison of 4 Concurrency Control Strategies** (50 concurrency × single-slot / 5-slot tiers, 3 runs per tier, including the production path `SCMS-Prod-Optimistic`): All strategies maintain `oversell = 0`; under the single-slot tier, `SCMS-Prod-Optimistic` achieves 561.9 ops/s vs `Atomic-Conditional-SQL` at 17725.4 ops/s; under the 5-slot tier, `Optimistic-NoRetry` averages 31.00 CAS conflicts vs `Atomic-Conditional-SQL` with 0 conflicts and 19275.1 ops/s.
   - **23,000-Row Composite Index `EXPLAIN ANALYZE`**: Adding composite indexes to 4 hot queries reduces scanned rows by `6.6× ~ 2000.2×` and accelerates P50 latency by `2.24× ~ 93.34×` (e.g., team capacity count `10001 → 6` rows, `93.34×`; pending application deduplication `10001 → 5` rows, `81.51×`), with corresponding MySQL/JPA index DDL and H2 vs InnoDB difference notes.

Local reproduction: `docker compose up -d` (MySQL 3307 + Redis 6379/6380),
benchmark script `scripts/run_wrk_benchmark.sh` (requires `brew install wrk` first).

## License

This project is licensed under the [MIT License](LICENSE).

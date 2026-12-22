# SCMS Concurrency Control & 20k-Row Index `EXPLAIN ANALYZE` Benchmark

> Reproducible systems/database benchmark executed via `mvn test -Dtest=ConcurrencyAndIndexBenchmarkTest` on H2 in-memory (MODE=MySQL, DATABASE_TO_UPPER=false) (`seed = 42`).

## 1. Part A — Concurrency Control Strategy Comparison (4 Strategies × 2 Regimes)

Each strategy is evaluated under **50 concurrent threads** across **3 repeated trials** (150 total requests per cell). Regime 1 also includes a live production run of `TeamService.handleApplication` (`SCMS-Prod-Optimistic`).

### 1.1 Regime 1 — Last-Slot Contention (`50 threads`, `initial=2`, `max=3`, `1 open slot`)

| Strategy | Open Slots | Success (mean / total) | Oversell | Underfill (mean / total) | Conflict/Abort (mean) | Retries (mean) | Wall ms (mean / med) | P50 / P95 / P99 (ms) | Throughput (ops/s) |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `SCMS-Prod-Optimistic` | 1 | 1.00 / 3 | 0 | 0.00 / 0 | 8.67 | 0.00 | 88.98 / 76.78 | 42.05 / 110.99 / 114.62 | 561.9 |
| `Optimistic-NoRetry` | 1 | 1.00 / 3 | 0 | 0.00 / 0 | 8.00 | 0.00 | 14.18 / 7.33 | 2.11 / 5.05 / 5.64 | 3526.9 |
| `Optimistic-Retry(5)` | 1 | 1.00 / 3 | 0 | 0.00 / 0 | 0.00 | 5.00 | 6.90 / 7.48 | 0.23 / 5.03 / 7.34 | 7241.8 |
| `Pessimistic-ForUpdate` | 1 | 1.00 / 3 | 0 | 0.00 / 0 | 0.00 | 0.00 | 6.25 / 6.48 | 1.54 / 4.49 / 5.27 | 7996.2 |
| `Atomic-Conditional-SQL` | 1 | 1.00 / 3 | 0 | 0.00 / 0 | 0.00 | 0.00 | 2.82 / 2.99 | 0.18 / 0.91 / 1.60 | 17725.4 |

### 1.2 Regime 2 — Multi-Slot Contention (`50 threads`, `initial=2`, `max=7`, `5 open slots`)

| Strategy | Open Slots | Success (mean / total) | Oversell | Underfill (mean / total) | Conflict/Abort (mean) | Retries (mean) | Wall ms (mean / med) | P50 / P95 / P99 (ms) | Throughput (ops/s) |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `Optimistic-NoRetry` | 5 | 5.00 / 15 | 0 | 0.00 / 0 | 31.00 | 0.00 | 3.22 / 3.14 | 1.14 / 2.66 / 3.35 | 15552.1 |
| `Optimistic-Retry(5)` | 5 | 5.00 / 15 | 0 | 0.00 / 0 | 0.00 | 29.67 | 9.50 / 9.77 | 3.80 / 8.44 / 8.98 | 5264.6 |
| `Pessimistic-ForUpdate` | 5 | 5.00 / 15 | 0 | 0.00 / 0 | 0.00 | 0.00 | 4.84 / 4.89 | 2.64 / 3.58 / 3.82 | 10330.0 |
| `Atomic-Conditional-SQL` | 5 | 5.00 / 15 | 0 | 0.00 / 0 | 0.00 | 0.00 | 2.59 / 2.63 | 1.13 / 1.74 / 2.01 | 19275.1 |

### 1.3 Architectural Trade-Offs

1. **Zero Overselling Invariant**: All four strategies (plus `SCMS-Prod-Optimistic`) strictly enforce `oversell_count == 0` under 50-way concurrent burst.
2. **Optimistic CAS Conflict Amplification Under Multi-Slot Contention**: Under Regime 2 (`5 open slots`, `50 threads`), `Optimistic-NoRetry` suffers an average of **31.00 CAS aborts per trial** (total 93 aborts, 0 total underfills across 3 trials under HikariCP's 10-connection pool waves — note that when total burst size fits within a single pool wave, bare CAS aborts directly leave open slots unfilled). Adding bounded jittered retry (`Optimistic-Retry(5)`) eliminates client-visible aborts (0.00 mean aborts) at the cost of **29.67 retries/trial** and higher tail latency (P95 = `8.44 ms`), whereas `Atomic-Conditional-SQL` completes with **0 aborts**, **0 retries**, and **19275.1 ops/s**.
3. **When to Choose Each Strategy**:
   - **Optimistic Lock (`@Version` + bounded retry)**: Best for low-to-medium contention or multi-entity aggregate updates where holding DB row locks across service logic would hurt pool utilization.
   - **Pessimistic Row Lock (`SELECT ... FOR UPDATE`)**: Best for high-contention multi-slot critical sections requiring complex cross-table invariants inside the transaction (guarantees zero underfill and zero retries, serializes writers at the row level).
   - **Atomic Conditional SQL (`UPDATE ... WHERE current_members < max_members`)**: Best for pure counter/quota hotspots — pushes the check-and-increment atomically into a single SQL statement with minimal lock hold duration and zero application-level retry overhead.

## 2. Part B — 20k+ Row `EXPLAIN ANALYZE` Composite Index Benchmark

Seeded **23000 rows** across isolated mirrors of SCMS hot tables (`bench_competitions`=1000, `bench_teams`=2000, `bench_team_members`=10000, `bench_team_applications`=10000). Measured **10 warmup + 50 timed runs** + live `EXPLAIN ANALYZE` before and after creating 4 composite indexes.

| Query | Before Plan (`scanCount`) | After Plan (`scanCount`) | Scan Reduction | Before P50 / P95 (ms) | After P50 / P95 (ms) | P50 Speedup |
|---|---|---|---|---:|---:|---:|
| **Q1**: Team capacity check (TeamMemberRepository.countByTeamIdAndRoleNot) | `tableScan` (10001) | `idx_bench_tm_team_role` (6) | **1666.8×** | 1.4561 / 2.0571 | 0.0156 / 0.0529 | **93.34×** |
| **Q2**: Active competition listing (CompetitionRepository.findActiveCompetitions) | `tableScan` (1001) | `idx_bench_comp_status_reg_end` (152) | **6.6×** | 0.2880 / 0.6935 | 0.1287 / 0.1746 | **2.24×** |
| **Q3**: User pending application deduplication (TeamApplicationRepository.findByUserUid + status) | `tableScan` (10001) | `idx_bench_app_user_status` (5) | **2000.2×** | 1.0759 / 2.0825 | 0.0132 / 0.0195 | **81.51×** |
| **Q4**: Captain viewing team applications sorted by latest (TeamApplicationRepository.findByTeamId) | `tableScan` (10001) | `idx_bench_app_team_created` (14) | **714.4×** | 0.8826 / 1.3764 | 0.0312 / 0.0933 | **28.29×** |

### 2.1 Captured `EXPLAIN ANALYZE` Plan Excerpts

#### Q1 — Team capacity check (TeamMemberRepository.countByTeamIdAndRoleNot)

- **SQL**: `SELECT COUNT(*) FROM bench_team_members WHERE team_id = ? AND role <> 'ADVISOR'`
- **Index DDL**: `CREATE INDEX idx_bench_tm_team_role ON bench_team_members(team_id, role)`

**Before Index (`tableScan`, `scanCount = 10001`)**:
```sql
SELECT
    COUNT(*)
FROM "PUBLIC"."bench_team_members"
    /* PUBLIC.bench_team_members.tableScan */
    /* scanCount: 10001 */
WHERE ("team_id" = ?1)
    AND ("role" <> 'ADVISOR')
```

**After Index (`idx_bench_tm_team_role`, `scanCount = 6`)**:
```sql
SELECT
    COUNT(*)
FROM "PUBLIC"."bench_team_members"
    /* PUBLIC.idx_bench_tm_team_role: team_id = ?1 */
    /* scanCount: 6 */
WHERE ("team_id" = ?1)
    AND ("role" <> 'ADVISOR')
```

#### Q2 — Active competition listing (CompetitionRepository.findActiveCompetitions)

- **SQL**: `SELECT id, title, level, reg_end_time FROM bench_competitions WHERE status IN ('PUBLISHED', 'REGISTRATION') AND reg_end_time > ? ORDER BY reg_end_time ASC LIMIT 20`
- **Index DDL**: `CREATE INDEX idx_bench_comp_status_reg_end ON bench_competitions(status, reg_end_time)`

**Before Index (`tableScan`, `scanCount = 1001`)**:
```sql
SELECT
    "id",
    "title",
    "level",
    "reg_end_time"
FROM "PUBLIC"."bench_competitions"
    /* PUBLIC.bench_competitions.tableScan */
    /* scanCount: 1001 */
WHERE ("status" IN('PUBLISHED', 'REGISTRATION'))
    AND ("reg_end_time" > ?1)
... (truncated)
```

**After Index (`idx_bench_comp_status_reg_end`, `scanCount = 152`)**:
```sql
SELECT
    "id",
    "title",
    "level",
    "reg_end_time"
FROM "PUBLIC"."bench_competitions"
    /* PUBLIC.idx_bench_comp_status_reg_end: status IN('PUBLISHED', 'REGISTRATION')
        AND reg_end_time > ?1
     */
    /* scanCount: 152 */
... (truncated)
```

#### Q3 — User pending application deduplication (TeamApplicationRepository.findByUserUid + status)

- **SQL**: `SELECT id, team_id, status FROM bench_team_applications WHERE user_uid = ? AND status = 'PENDING'`
- **Index DDL**: `CREATE INDEX idx_bench_app_user_status ON bench_team_applications(user_uid, status)`

**Before Index (`tableScan`, `scanCount = 10001`)**:
```sql
SELECT
    "id",
    "team_id",
    "status"
FROM "PUBLIC"."bench_team_applications"
    /* PUBLIC.bench_team_applications.tableScan */
    /* scanCount: 10001 */
WHERE ("user_uid" = ?1)
    AND ("status" = 'PENDING')
```

**After Index (`idx_bench_app_user_status`, `scanCount = 5`)**:
```sql
SELECT
    "id",
    "team_id",
    "status"
FROM "PUBLIC"."bench_team_applications"
    /* PUBLIC.idx_bench_app_user_status: user_uid = ?1
        AND status = 'PENDING'
     */
    /* scanCount: 5 */
WHERE ("user_uid" = ?1)
... (truncated)
```

#### Q4 — Captain viewing team applications sorted by latest (TeamApplicationRepository.findByTeamId)

- **SQL**: `SELECT id, user_uid, status, create_time FROM bench_team_applications WHERE team_id = ? ORDER BY create_time DESC`
- **Index DDL**: `CREATE INDEX idx_bench_app_team_created ON bench_team_applications(team_id, create_time)`

**Before Index (`tableScan`, `scanCount = 10001`)**:
```sql
SELECT
    "id",
    "user_uid",
    "status",
    "create_time"
FROM "PUBLIC"."bench_team_applications"
    /* PUBLIC.bench_team_applications.tableScan */
    /* scanCount: 10001 */
WHERE "team_id" = ?1
ORDER BY 4 DESC
```

**After Index (`idx_bench_app_team_created`, `scanCount = 14`)**:
```sql
SELECT
    "id",
    "user_uid",
    "status",
    "create_time"
FROM "PUBLIC"."bench_team_applications"
    /* PUBLIC.idx_bench_app_team_created: team_id = ?1 */
    /* scanCount: 14 */
WHERE "team_id" = ?1
ORDER BY 4 DESC
```

### 2.2 Recommended Production MySQL / JPA `@Table(indexes = ...)` DDL

```java
// TeamMember.java
@Table(name = "team_members", indexes = {
    @Index(name = "idx_team_members_team_role", columnList = "team_id, role")
})

// Competition.java
@Table(name = "competitions", indexes = {
    @Index(name = "idx_competitions_status_reg_end", columnList = "status, reg_end_time")
})

// TeamApplication.java
@Table(name = "team_applications", indexes = {
    @Index(name = "idx_team_app_user_status", columnList = "user_uid, status"),
    @Index(name = "idx_team_app_team_created", columnList = "team_id, create_time")
})
```

## 3. Honest Caveats (H2 In-Memory vs. Production MySQL 8 InnoDB)

1. **Storage Engine & Buffer Pool I/O**: This suite executes in H2 in-memory MySQL compatibility mode, which faithfully validates lock-protocol semantics (CAS conflicts, row-lock serialization, underfill vs zero-oversell) and query-plan scan elimination (`O(N)` full table scan → `O(log N)` index range scan). Production MySQL 8 InnoDB additionally involves 16 KB B+Tree page I/O, buffer-pool hit ratios, and redo/undo log fsync overhead.
2. **Isolation & Gap/Next-Key Locking**: Under MySQL InnoDB's default `REPEATABLE READ`, `SELECT ... FOR UPDATE` and conditional `UPDATE` acquire record and next-key/gap locks on secondary indexes; on non-indexed predicates, InnoDB escalates to locking every scanned clustered-index row (making the Part B composite indexes doubly important to avoid unintended lock contention!).
3. **Latency Magnitudes**: Absolute millisecond latencies in H2 in-memory omit TCP network RTT and disk flush latency; therefore, `scanCount` reduction ratios and relative lock-contention trade-offs are the primary portable metrics, while production MySQL latency should be re-validated via `EXPLAIN ANALYZE` on staging.

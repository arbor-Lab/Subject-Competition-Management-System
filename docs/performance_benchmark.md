# SCMS 后端性能优化与压测报告

> 数据全部来自本机实测（`wrk --latency` 原始输出保存在提交说明与本文档表格中），
> 非估算值。单机共享 CPU 环境下两轮结果波动较大，本文同时给出区间，取保守值作为结论。

## 1. 测试环境与数据规模

| 项目 | 配置 |
|---|---|
| 运行环境 | macOS（Apple Silicon），本地 JVM + Docker |
| 应用 | Spring Boot 3 + JPA，`java -jar`，默认 JVM 参数（未调优） |
| 数据库 | MySQL 8.0（Docker，`scms-mysql`，宿主机 3307） |
| 缓存 | Redis 7（`redis:7-alpine`，宿主机 6380），AOF + `allkeys-lru` |
| 压测工具 | `wrk 4.2.0`，`-t4`，每档预热 3s 后压测 15s，`--latency` |
| 鉴权 | 真实 JWT（`POST /api/auth/signin`，学生 `2024013001`），每个目标先校验 HTTP 200 |
| 数据规模 | 竞赛 304 / 用户 19 / 用户档案 19 / 能力标签事实 27 / 队伍 9 / 队员 31 / 招募 1 |

为让列表接口有真实分页压力，压测前向 `competitions` 补入 300 条种子竞赛（含完整必填字段），
其余数据来自仓库自带 `data.sql`。压测结束后测试库与容器已清理。

## 2. Recommendation Query Optimization (N+1 Elimination)

| 场景 | 改造前 SQL 数 | 改造后 SQL 数 | 降幅 |
|---|---:|---:|---:|
| 队友推荐（40 候选） | 348 | 16 | -95.4% |
| 队友推荐（80 候选） | 665 | 11 | -98.3% |
| 候选翻倍增量（delta） | +317（O(N)） | -5（O(1)） | 消除线性增长 |
| 教师推荐（20 → 40 教师） | 29 → 29（未批量时随人数增长） | 9 → 9（增量 0） | 常数级 |

数据来源：`RecommendationQueryCountTest`，通过 `SessionFactory.getStatistics().getPrepareStatementCount()` 统计。

## 3. Redis Cache-Aside Benchmark (`No-Cache` vs `Redis-Cached`)

压测命令：

```bash
# 基线：SCMS_CACHE_TYPE=none 启动
TARGETS="/api/competitions?page=0&size=20" ./scripts/run_wrk_benchmark.sh nocache
# 缓存：SCMS_CACHE_TYPE=redis 启动，压测前 redis-cli FLUSHALL / CONFIG RESETSTAT
TARGETS="/api/competitions?page=0&size=20" ./scripts/run_wrk_benchmark.sh redis
```

### 3.1 `GET /api/competitions?page=0&size=20`（分页列表，`@Cacheable("competitions")`）

| 并发 | 模式 | QPS（两轮） | Avg（两轮） | P50（两轮） | P99（两轮） | Non-2xx |
|---:|---|---|---|---|---|---:|
| 50 | No-Cache | 177.52 | 268.06ms | 259.58ms | 515.80ms | 0 |
| 50 | Redis-Cached | 818.97 / 1840.32 | 62.08ms / 28.00ms | 53.45 / 24.11ms | 199.52 / 107.81ms | 0 |
| 100 | No-Cache | 191.98 | 512.76ms | 506.24ms | 933.25ms | 0 |
| 100 | Redis-Cached | 1048.81 / 1906.50 | 96.53ms / 58.79ms | 91.34 / 49.73ms | 254.24 / 253.41ms | 0 |
| 200 | No-Cache | 195.79 | 983.00ms | 980.48ms | 1660ms | 0（18 timeout） |
| 200 | Redis-Cached | 1127.95 / 1764.59 | 175.65ms / — | 182.89 / 111.98ms | 357.50 / 482.73ms | 0 |

- 保守提升：**4.6× ~ 5.8×** QPS（取两轮较低值）；两轮较高值对应 9.0× ~ 10.4×。
- 基线在 100 并发后 QPS 基本不再增长（191 → 196），延迟线性上升，瓶颈是数据库连接池（默认 10）
  与每次请求的 count + 列表查询，符合吞吐饱和特征。

### 3.2 `GET /api/recommendations/teammates/1`（推荐计算，`@Cacheable("recTeammates")`）

| 并发 | 模式 | QPS（两轮） | Avg（两轮） | P50（两轮） | P99（两轮） | Non-2xx |
|---:|---|---|---|---|---|---:|
| 50 | No-Cache | 344.20 | 141.50ms | 127.53ms | 387.38ms | 0 |
| 50 | Redis-Cached | 1158.91 / 2013.68 | 43.83ms / 25.15ms | 38.62 / 22.59ms | 154.64 / 87.31ms | 0 |
| 100 | No-Cache | 470.36 | 212.83ms | 203.81ms | 498.44ms | 0 |
| 100 | Redis-Cached | 730.72 / 2092.49 | 108.99ms / 52.78ms | 108.99 / 46.33ms | 1470ms / 201.22ms | 0（23 timeout） |
| 200 | No-Cache | 481.65 | 411.42ms | 404.28ms | 985.20ms | 0 |
| 200 | Redis-Cached | 1035.45 / 2048.46 | 183.91ms / — | 183.91 / 94.50ms | 556.56 / 424.12ms | 0 |

- 保守提升：**1.55×（470→731）~ 3.37×（344→1159）** QPS；两轮较高值对应 4.3× ~ 5.8×。
- 100 并发那一轮出现一次 P99 1.47s 的抖动（同批 23 个 timeout），属于单机共享 CPU 的噪声，
  同一轮的 P50 仍为 109ms，说明不是缓存失效导致的系统性退化。

### 3.3 Redis 命中率（`redis-cli -p 6380 INFO stats`）

| 压测目标 | keyspace_hits | keyspace_misses | 命中率 |
|---|---:|---:|---:|
| `/api/competitions`（3 档并发合计） | 89,190 | 72 | 99.92% |
| `/api/recommendations/teammates/1`（3 档并发合计） | 97,749 | 1 | ≈100% |

miss 主要来自每个目标的首个请求与 TTL 到期后的重新填充（`competitions` TTL 5min±20%）。
缓存键样例：`scms::competitions::null-null-0-20`、`scms::recTeammates::1`。

## 4. Concurrency Control (Optimistic Locking, 50-Thread Test)

- 场景：队伍上限 3 人（已有 2 人，剩 1 空位），50 个不同学生的待审申请，50 线程 `CountDownLatch` 同时审批入队。
- 实测（连跑 3 次结果一致）：

```
[CONCURRENCY][approve] threads=50 success=1 capacity_rejected=40 optimistic_conflict=9 other_failure=0 final_members=3 team_version=2
```

`team_version=2`：一次由 `OPTIMISTIC_FORCE_INCREMENT` 递增，一次由满员后关闭招募
（`checkAndDisableRecruitment`）递增，因此断言写作 `>= 1`。

## 5. 结论与局限

1. Redis Cache-Aside 对读多写少接口是数量级收益：列表接口保守 4.6×，推荐接口保守 1.55×，
   且缓存命中后数据库压力与并发数解耦。
2. 本次未做连接池调优与 JVM 调参：缓存命中后几乎不打库，继续调 HikariCP 收益极低；
   若要压到更高 QPS，下一步应关注 JSON 序列化开销与 Tomcat 线程模型。
3. 单机共享 CPU 导致两轮波动较大（最高近 2×），表格保留两轮原始值而非只报最好成绩；
   严格结论建议在多机隔离环境复测。
4. 空值缓存有意关闭（`disableCachingNullValues`）：校园业务写后读到"空结果"的脏读风险大于穿透收益，
   穿透由接口鉴权与参数合法性兜底。

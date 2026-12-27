# Subject Competition Management System (SCMS)

**中文** | [English](README_EN.md)

基于 Spring Boot 3.5 + Vue 3 + TypeScript + MySQL 的高校学科竞赛全生命周期管理与智能组队平台，覆盖竞赛发布、组队招募、作品版本管理、利益冲突回避评审与申诉仲裁、好友与群组实时通信、多维度能力画像与队友/竞赛推荐。

## 核心特性

- **BCNF 规范化数据建模**：涵盖 44 张业务表（`src/main/resources/sql/schema.sql`），通过外键、`CHECK` 约束与生成列唯一索引（如 `captain_slot` 强制单队伍单队长）在数据库层保障业务不变量。
- **能力画像与智能推荐**：结合用户技能标签、“领域—技能”双层映射扩展、历史获奖 XP 时间衰减（`0.8^years`）与团队技能缺口补位加权（缺口需求权 `1.5` 与 `1.2×` 补位加成），提供队友、指导教师与竞赛的余弦相似度匹配推荐（`RecommendationService`）；队友背书（`EndorsementService`）用于个人技能画像与雷达统计展示，不直接参与推荐排序加权。
- **实时通信与提醒**：基于 STOMP over WebSocket（SockJS 兼容）与连接阶段 JWT 鉴权，支持私聊、队内群聊与竞赛关键节点定时提醒。
- **带降级兜底的 AI 助手与标签自动归类**：支持规则问答、技能分析与组队建议（`AiAssistantFacade`），以及基于 ACTIVE 标签目录约束、置信度阈值与资源归属权校验的文本自动归类接口（`POST /api/tags/auto-classify`、`/apply`，`TagAutoClassifyService`，数据库迁移说明见 [docs/tag_auto_classify_migration.md](docs/tag_auto_classify_migration.md)），集成降级兜底与 Micrometer 指标埋点。
- **RBAC 安全认证**：Spring Security + JWT 无状态认证，区分学生、教师、专家、院系管理员与系统管理员权限边界。

## 技术栈

| 层级 | 选型 |
|---|---|
| 后端框架 | Java 17, Spring Boot 3.5.11, Spring Data JPA, Spring Security, Spring WebSocket |
| 数据存储与缓存 | MySQL 8, Redis（可配置开启）, H2（集成测试） |
| 前端框架 | Vue 3, TypeScript, Vite, Pinia, Vue Router, Element Plus, Tailwind CSS, vue-i18n |
| 实时通信 | STOMP (`@stomp/stompjs`) + SockJS |

## 快速开始

### 1. 初始化数据库

创建 MySQL 数据库 `scms`，并依次导入建表与示例数据脚本：

```bash
mysql -u root -p scms < src/main/resources/sql/schema.sql
mysql -u root -p scms < src/main/resources/sql/data.sql
```

### 2. 配置环境变量并启动后端

参考 `src/main/resources/application-example.properties` 设置环境变量：

```bash
export SCMS_DB_USER=root
export SCMS_DB_PASSWORD=your_password
export SCMS_JWT_SECRET=your_strong_jwt_secret

./mvnw spring-boot:run
```

后端默认监听 `http://localhost:8081`。

### 3. 启动前端

```bash
cd frontend
npm install
npm run dev
```

## 测试与构建

```bash
# 后端单元测试与集成测试（基于 H2 内存库）
./mvnw test

# 前端 TypeScript 类型检查与生产构建
cd frontend && npm run build
```

## 压测与评估报告

项目已沉淀 3 份可复现的工程优化、推荐评估与并发/索引基准报告：

1. **[SCMS 后端性能优化与压测报告](docs/performance_benchmark.md)**
   - **推荐查询 N+1 消除**：队友推荐 40 候选人 SQL `348 → 16`（-95.4%），80 候选人 `665 → 11`（-98.3%），增量 O(N) → O(1)；教师推荐 20 → 40 人 SQL 恒定 `9` 条。
   - **Redis Cache-Aside**：`GET /api/competitions?page=0&size=20` 50 并发 QPS `177.52 → 818.97~1840.32`（保守 4.6×），P99 `515.80ms → 107.81~199.52ms`，命中率 `99.92%`；`GET /api/recommendations/teammates/1` 50 并发 QPS `344.20 → 1158.91~2013.68`（保守 3.37×），命中率 `≈100%`。
   - **并发防超卖验证**：`@Version` + `OPTIMISTIC_FORCE_INCREMENT`，50 线程抢最后 1 个名额 → 成功 1 / 满员拒绝 40 / 乐观锁冲突 9 / 最终人数 3。
2. **[SCMS Teammate Recommendation Offline Evaluation & Ablation Report](docs/recommendation_evaluation.md)**
   - **6 模型离线消融评测**（确定性合成数据集 `seed = 42`，200 候选学生含 50 名冷启动新人，100 查询 = 60 LOMO + 40 缺口补位，Top-10 排序）：`SCMS-Full` 整体 `NDCG@10 = 0.5009`、`P@5 = 0.4180`、`R@10 = 0.4287`、`MRR = 0.6028`、`Gap-Cov@5 = 0.9800`。
   - **显著性与局限**：相比 `PlainCosine`（`0.2868`）、`Jaccard`（`0.3029`）和 `Cosine+Taxonomy`（`0.4387`）均通过成对 Bootstrap 检验（`B = 10000`，`p = 0.000100`）；报告同时披露合成评测口径与冷启动曝光偏差局限。
3. **[SCMS Concurrency Control & 20k-Row Index `EXPLAIN ANALYZE` Benchmark](docs/concurrency_and_index_benchmark.md)**
   - **4 种并发控制策略对比**（50 并发 × 单名额 / 5 名额两档，每档 3 次重复，含生产路径 `SCMS-Prod-Optimistic`）：全部策略保持 `oversell = 0`；单名额下 `SCMS-Prod-Optimistic` 561.9 ops/s vs `Atomic-Conditional-SQL` 17725.4 ops/s，5 名额下 `Optimistic-NoRetry` 平均 31.00 次 CAS 冲突 vs `Atomic-Conditional-SQL` 0 冲突、19275.1 ops/s。
   - **23,000 行复合索引 `EXPLAIN ANALYZE`**：4 条热点查询建立复合索引后扫描行数降幅 `6.6× ~ 2000.2×`，P50 延迟加速 `2.24× ~ 93.34×`（如队伍容量统计 `10001 → 6` 行、`93.34×`；待审申请去重 `10001 → 5` 行、`81.51×`），附对应 MySQL/JPA 索引 DDL 及 H2 vs InnoDB 差异说明。

本地复现：`docker compose up -d`（MySQL 3307 + Redis 6379/6380），
压测脚本 `scripts/run_wrk_benchmark.sh`，需先 `brew install wrk`。

## 开源许可

本项目基于 [MIT License](LICENSE) 开源。

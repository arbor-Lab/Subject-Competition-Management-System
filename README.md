# Subject Competition Management System (SCMS)

基于 Spring Boot 3.5 + Vue 3 + TypeScript + MySQL 的高校学科竞赛全生命周期管理与智能组队平台，覆盖竞赛发布、组队招募、作品版本管理、专家盲审与申诉仲裁、好友与群组实时通信、多维度能力画像与队友/竞赛推荐。

## 核心特性

- **BCNF 规范化数据建模**：涵盖近 40 张业务表（`src/main/resources/sql/schema.sql`），通过外键、`CHECK` 约束与生成列唯一索引（如 `captain_slot` 强制单队伍单队长）在数据库层保障业务不变量。
- **能力画像与智能推荐**：结合用户技能标签、历史获奖 XP 时间衰减、队友背书与团队技能缺口补位加权，提供队友、指导教师与竞赛的余弦相似度匹配推荐（`RecommendationService`）。
- **实时通信与提醒**：基于 STOMP over WebSocket（SockJS 兼容）与连接阶段 JWT 鉴权，支持私聊、队内群聊与竞赛关键节点定时提醒。
- **带降级兜底的 AI 助手**：支持规则问答、技能分析与组队建议，集成降级回复与 Micrometer 指标埋点（`AiAssistantFacade`）。
- **RBAC 安全认证**：Spring Security + JWT 无状态认证，区分学生、教师、专家与管理员权限边界。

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

## 工程优化路线

后端硬化的实测数据见 [docs/performance_benchmark.md](docs/performance_benchmark.md)：

- **推荐查询优化**：队友推荐 40 候选人 SQL 348 → 16，80 候选人 665 → 11（增量 O(N) → O(1)）。
- **Redis Cache-Aside**：`GET /api/competitions` 50 并发 QPS 177 → 819~1840，P99 516ms → 108~200ms；缓存命中率 99.9%。
- **并发控制**：`@Version` + `OPTIMISTIC_FORCE_INCREMENT`，50 线程抢最后 1 个名额 → 成功 1 / 满员拒绝 40 / 乐观锁冲突 9 / 最终人数 3。

本地复现：`docker compose up -d`（MySQL 3307 + Redis 6379/6380），
压测脚本 `scripts/run_wrk_benchmark.sh`，需先 `brew install wrk`。

## 开源许可

本项目基于 [MIT License](LICENSE) 开源。

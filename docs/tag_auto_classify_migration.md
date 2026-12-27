# 标签自动归类（Tag Auto-Classify）数据库迁移说明

## 变更概述

本次变更为 `POST /api/tags/auto-classify/apply` 落库能力提供来源（`AI_AUTO`）与置信度（`confidence`）记录，**不修改统一标签字典表 `sys_tags` 的任何结构**。

## 各上下文落库与表结构变更

| 上下文类型 | 目标表 | 变更与落库语义说明 |
| --- | --- | --- |
| `USER_PROFILE` | `user_tag_facts` | **无需改表**。复用既有 `source VARCHAR(32)` 与 `confidence DOUBLE` 字段，新增来源枚举值 `AI_AUTO`（并记录 `evidence_type = 'AI_AUTO_CLASSIFY'`、`evidence_id = domainCode`）；按 `(user_id, capability_id, 'AI_AUTO')` 幂等更新，若归类结果无有效技能则不落库（`applied=false`）。仅允许本人、`ROLE_ADMIN` 或同学院 `ROLE_DEPT_ADMIN`（不可操作无院系用户或 `ROLE_ADMIN`）操作。 |
| `COMPETITION` | `competitions`、`competition_domains`、`competition_capabilities` | 在 `competitions` 表新增可空字段 `tag_source VARCHAR(32)`、`tag_confidence DOUBLE`；竞赛支持多领域，落库时向 `competition_domains` 与 `competition_capabilities` 追加合并，保留手工配置的既有领域。仅允许 `ROLE_ADMIN`、`ROLE_TEACHER` 或本学院 `ROLE_DEPT_ADMIN` 操作。 |
| `WORK` | `works`、`work_capabilities` | 在 `works` 表新增可空字段 `domain_id BIGINT`（外键关联 `sys_tags(id)`）、`tag_source VARCHAR(32)`、`tag_confidence DOUBLE`；新增 `work_capabilities` 关联表。作品为单领域实体，落库时覆盖 `domain_id` 并在领域变化或存在新技能时同步刷新 `work_capabilities`。仅允许作品所属队伍队长/成员、`ROLE_ADMIN`、`ROLE_TEACHER` 或本学院 `ROLE_DEPT_ADMIN` 操作。 |

## 执行步骤

1. 备份目标数据库（特别是 `competitions`、`works`、`user_tag_facts`）。
2. 在现有 MySQL 库执行增量迁移脚本：
   ```bash
   mysql -u <user> -p <database> < src/main/resources/sql/migration_tag_auto_classify.sql
   ```
3. 全新环境直接执行更新后的 `src/main/resources/sql/schema.sql` 即可，无需再运行增量脚本。
4. 测试环境（H2 `ddl-auto=create-drop`）由 Hibernate 根据实体注解自动创建字段与关联表，无需手动迁移。

## 兼容性与回滚

- 所有新增列均允许 `NULL`，不影响存量数据读写与既有接口。
- 如需回滚，可执行 `src/main/resources/sql/migration_tag_auto_classify.sql` 底部注释中的 Rollback SQL。

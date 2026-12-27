-- ============================================================================
-- Migration: Tag Auto-Classify Persistence Support (AI_AUTO source & confidence)
-- Constraint: sys_tags table structure is NOT modified.
-- Note: user_tag_facts already has source VARCHAR(32) and confidence DOUBLE;
--       new source value 'AI_AUTO' requires no DDL on user_tag_facts.
-- ============================================================================

-- 1. competitions: add tag_source and tag_confidence columns
ALTER TABLE competitions
    ADD COLUMN tag_source VARCHAR(32) NULL COMMENT '标签来源（如 AI_AUTO）',
    ADD COLUMN tag_confidence DOUBLE NULL COMMENT '标签自动归类置信度';

-- 2. competition_capabilities: join table for competition <-> CAPABILITY tags
CREATE TABLE IF NOT EXISTS competition_capabilities (
    competition_id BIGINT NOT NULL,
    capability_id BIGINT NOT NULL,
    PRIMARY KEY (competition_id, capability_id),
    CONSTRAINT fk_competition_capability_competition FOREIGN KEY (competition_id) REFERENCES competitions (id) ON DELETE CASCADE,
    CONSTRAINT fk_competition_capability_tag FOREIGN KEY (capability_id) REFERENCES sys_tags (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='竞赛技能关联表';

-- 3. works: add domain_id, tag_source, tag_confidence columns
ALTER TABLE works
    ADD COLUMN domain_id BIGINT NULL COMMENT '作品归属领域标签ID',
    ADD COLUMN tag_source VARCHAR(32) NULL COMMENT '标签来源（如 AI_AUTO）',
    ADD COLUMN tag_confidence DOUBLE NULL COMMENT '标签自动归类置信度',
    ADD CONSTRAINT fk_work_domain FOREIGN KEY (domain_id) REFERENCES sys_tags (id) ON DELETE SET NULL;

-- 4. work_capabilities: join table for work <-> CAPABILITY tags
CREATE TABLE IF NOT EXISTS work_capabilities (
    work_id BIGINT NOT NULL,
    capability_id BIGINT NOT NULL,
    PRIMARY KEY (work_id, capability_id),
    CONSTRAINT fk_work_capability_work FOREIGN KEY (work_id) REFERENCES works (id) ON DELETE CASCADE,
    CONSTRAINT fk_work_capability_tag FOREIGN KEY (capability_id) REFERENCES sys_tags (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='作品技能关联表';

-- ============================================================================
-- Rollback SQL (run only when reverting this migration):
-- DROP TABLE IF EXISTS work_capabilities;
-- ALTER TABLE works DROP FOREIGN KEY fk_work_domain;
-- ALTER TABLE works DROP COLUMN tag_confidence, DROP COLUMN tag_source, DROP COLUMN domain_id;
-- DROP TABLE IF EXISTS competition_capabilities;
-- ALTER TABLE competitions DROP COLUMN tag_confidence, DROP COLUMN tag_source;
-- DELETE FROM user_tag_facts WHERE source = 'AI_AUTO';
-- ============================================================================

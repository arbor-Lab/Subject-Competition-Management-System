-- ==========================================
-- SCMS BCNF schema
-- ==========================================

SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS appeals;
DROP TABLE IF EXISTS review_details;
DROP TABLE IF EXISTS reviews;
DROP TABLE IF EXISTS review_template_criteria;
DROP TABLE IF EXISTS review_templates;
DROP TABLE IF EXISTS work_capabilities;
DROP TABLE IF EXISTS work_versions;
DROP TABLE IF EXISTS works;
DROP TABLE IF EXISTS team_recruitment_tags;
DROP TABLE IF EXISTS team_recruitments;
DROP TABLE IF EXISTS team_applications;
DROP TABLE IF EXISTS chat_messages;
DROP TABLE IF EXISTS chat_group_members;
DROP TABLE IF EXISTS chat_group_reminders;
DROP TABLE IF EXISTS chat_groups;
DROP TABLE IF EXISTS team_members;
DROP TABLE IF EXISTS teams;
DROP TABLE IF EXISTS competition_awards;
DROP TABLE IF EXISTS competition_scoring_items;
DROP TABLE IF EXISTS competition_configs;
DROP TABLE IF EXISTS competition_reservations;
DROP TABLE IF EXISTS competition_capabilities;
DROP TABLE IF EXISTS competition_domains;
DROP TABLE IF EXISTS competition_expert_tags;
DROP TABLE IF EXISTS peer_endorsements;
DROP TABLE IF EXISTS friendships;
DROP TABLE IF EXISTS notifications;
DROP TABLE IF EXISTS user_award_records;
DROP TABLE IF EXISTS user_awards;
DROP TABLE IF EXISTS user_review_domains;
DROP TABLE IF EXISTS user_tag_facts;
DROP TABLE IF EXISTS user_expert_tags;
DROP TABLE IF EXISTS tag_domain_capabilities;
DROP TABLE IF EXISTS expert_tag_relations;
DROP TABLE IF EXISTS sys_audit_logs;
DROP TABLE IF EXISTS user_profiles;
DROP TABLE IF EXISTS competitions;
DROP TABLE IF EXISTS sys_user_roles;
DROP TABLE IF EXISTS sys_tags;
DROP TABLE IF EXISTS sys_expert_tags;
DROP TABLE IF EXISTS sys_roles;
DROP TABLE IF EXISTS sys_users;
DROP TABLE IF EXISTS sys_departments;

CREATE TABLE sys_departments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '部门ID',
    name VARCHAR(255) NOT NULL UNIQUE COMMENT '部门名称',
    code VARCHAR(64) UNIQUE COMMENT '部门编码',
    college VARCHAR(255) COMMENT '学院/组织名称',
    description VARCHAR(255) COMMENT '部门描述',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统部门表';

CREATE TABLE sys_roles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '角色ID',
    role_name VARCHAR(255) NOT NULL UNIQUE COMMENT '角色名称',
    role_code VARCHAR(255) NOT NULL UNIQUE COMMENT '角色编码',
    description VARCHAR(255) COMMENT '角色描述'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统角色表';

CREATE TABLE sys_users (
    uid VARCHAR(10) PRIMARY KEY COMMENT '用户UID',
    password VARCHAR(255) NOT NULL COMMENT '加密密码',
    email VARCHAR(255) UNIQUE COMMENT '邮箱',
    phone VARCHAR(255) UNIQUE COMMENT '手机号',
    nickname VARCHAR(255) COMMENT '昵称',
    avatar VARCHAR(255) COMMENT '头像',
    status TINYINT(1) NOT NULL DEFAULT 1 COMMENT '启用状态',
    last_login_time DATETIME COMMENT '最后登录时间',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统用户表';

CREATE TABLE sys_user_roles (
    user_id VARCHAR(10) NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES sys_users (uid) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES sys_roles (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户角色关联表';

CREATE TABLE sys_expert_tags (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '标签ID',
    name VARCHAR(255) NOT NULL UNIQUE COMMENT '标签名称',
    group_name VARCHAR(50) NOT NULL COMMENT '标签分组',
    description VARCHAR(255) COMMENT '标签描述',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_expert_tag_group_name (group_name, name),
    CONSTRAINT chk_expert_tag_group_name CHECK (group_name IN ('领域', '技能'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='专家标签表';

CREATE TABLE expert_tag_relations (
    tag_id BIGINT NOT NULL,
    related_tag_id BIGINT NOT NULL,
    PRIMARY KEY (tag_id, related_tag_id),
    CONSTRAINT fk_tag_relation_source FOREIGN KEY (tag_id) REFERENCES sys_expert_tags (id) ON DELETE CASCADE,
    CONSTRAINT fk_tag_relation_target FOREIGN KEY (related_tag_id) REFERENCES sys_expert_tags (id) ON DELETE CASCADE,
    CONSTRAINT chk_tag_relation_self CHECK (tag_id <> related_tag_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='标签关联表';

CREATE TABLE sys_tags (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '统一标签ID',
    code VARCHAR(128) NOT NULL UNIQUE COMMENT '标签编码',
    name_zh VARCHAR(255) NOT NULL COMMENT '中文名称',
    name_en VARCHAR(255) COMMENT '英文名称',
    tag_type VARCHAR(32) NOT NULL COMMENT '标签类型',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '启用状态',
    sort_order INT NOT NULL DEFAULT 0 COMMENT '排序',
    description VARCHAR(500) COMMENT '标签描述',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_sys_tags_type_status (tag_type, status, sort_order, name_zh),
    CONSTRAINT chk_sys_tags_type CHECK (tag_type IN ('DOMAIN', 'CAPABILITY')),
    CONSTRAINT chk_sys_tags_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='统一标签字典表';

CREATE TABLE tag_domain_capabilities (
    domain_id BIGINT NOT NULL,
    capability_id BIGINT NOT NULL,
    weight DECIMAL(5,2) NOT NULL DEFAULT 1.00,
    is_primary TINYINT(1) NOT NULL DEFAULT 1,
    PRIMARY KEY (domain_id, capability_id),
    CONSTRAINT fk_tag_domain_mapping_domain FOREIGN KEY (domain_id) REFERENCES sys_tags (id) ON DELETE CASCADE,
    CONSTRAINT fk_tag_domain_mapping_capability FOREIGN KEY (capability_id) REFERENCES sys_tags (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='领域-能力映射表';

CREATE TABLE competitions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '竞赛ID',
    title VARCHAR(255) NOT NULL COMMENT '竞赛标题',
    cover_url VARCHAR(255) NOT NULL COMMENT '封面图',
    type VARCHAR(255) NOT NULL COMMENT '竞赛类型',
    level VARCHAR(255) NOT NULL COMMENT '竞赛级别',
    host_unit VARCHAR(255) NOT NULL COMMENT '主办单位',
    description LONGTEXT NOT NULL COMMENT '竞赛描述',
    rules LONGTEXT NOT NULL COMMENT '竞赛规则',
    status VARCHAR(255) NOT NULL COMMENT '竞赛状态',
    created_by VARCHAR(10) NOT NULL COMMENT '创建人UID',
    department_id BIGINT COMMENT '归属部门',
    reg_start_time DATETIME NOT NULL,
    reg_end_time DATETIME NOT NULL,
    comp_start_time DATETIME NOT NULL,
    comp_end_time DATETIME NOT NULL,
    review_start_time DATETIME NOT NULL,
    review_end_time DATETIME NOT NULL,
    conclusion_time DATETIME NOT NULL,
    max_participants INT NOT NULL DEFAULT 5,
    min_team_members INT NOT NULL DEFAULT 1,
    tag_source VARCHAR(32) COMMENT '标签来源（如 AI_AUTO）',
    tag_confidence DOUBLE COMMENT '标签自动归类置信度',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_competition_creator FOREIGN KEY (created_by) REFERENCES sys_users (uid),
    CONSTRAINT fk_competition_department FOREIGN KEY (department_id) REFERENCES sys_departments (id),
    CONSTRAINT chk_competition_status CHECK (status IN (
        'PUBLISHED', 'REGISTRATION', 'PREPARING', 'ONGOING',
        'REVIEWING', 'RESULT_ANNOUNCED', 'ENDED', 'CANCELLED'
    )),
    CONSTRAINT chk_competition_team_size CHECK (min_team_members >= 1 AND max_participants >= min_team_members)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='竞赛主表';

CREATE TABLE user_profiles (
    user_id VARCHAR(10) PRIMARY KEY,
    real_name VARCHAR(255) COMMENT '真实姓名',
    major VARCHAR(255) COMMENT '专业',
    grade VARCHAR(255) COMMENT '年级',
    title VARCHAR(255) COMMENT '职称/身份',
    department_id BIGINT COMMENT '所属部门',
    introduction LONGTEXT COMMENT '简介',
    CONSTRAINT fk_profile_user FOREIGN KEY (user_id) REFERENCES sys_users (uid) ON DELETE CASCADE,
    CONSTRAINT fk_profile_department FOREIGN KEY (department_id) REFERENCES sys_departments (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户档案表';

CREATE TABLE user_tag_facts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id VARCHAR(10) NOT NULL,
    capability_id BIGINT NOT NULL,
    source VARCHAR(32) NOT NULL,
    selected TINYINT(1) NOT NULL DEFAULT 0,
    verified TINYINT(1) NOT NULL DEFAULT 0,
    xp INT NOT NULL DEFAULT 0,
    level INT NOT NULL DEFAULT 0,
    confidence DOUBLE NOT NULL DEFAULT 0,
    evidence_type VARCHAR(64),
    evidence_id VARCHAR(128),
    last_evidence_time DATETIME,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_user_tag_facts_user (user_id, source),
    CONSTRAINT fk_user_tag_fact_user FOREIGN KEY (user_id) REFERENCES sys_users (uid) ON DELETE CASCADE,
    CONSTRAINT fk_user_tag_fact_capability FOREIGN KEY (capability_id) REFERENCES sys_tags (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户标签事实表';

CREATE TABLE user_review_domains (
    user_id VARCHAR(10) NOT NULL,
    domain_id BIGINT NOT NULL,
    source VARCHAR(32) NOT NULL DEFAULT 'ADMIN_GRANTED',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, domain_id),
    CONSTRAINT fk_user_review_domain_user FOREIGN KEY (user_id) REFERENCES user_profiles (user_id) ON DELETE CASCADE,
    CONSTRAINT fk_user_review_domain_domain FOREIGN KEY (domain_id) REFERENCES sys_tags (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户评审领域表';

CREATE TABLE user_expert_tags (
    user_id VARCHAR(10) NOT NULL,
    tag_id BIGINT NOT NULL,
    level INT DEFAULT 1,
    xp INT DEFAULT 0,
    last_earned_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, tag_id),
    CONSTRAINT fk_user_expert_tag_user FOREIGN KEY (user_id) REFERENCES sys_users (uid) ON DELETE CASCADE,
    CONSTRAINT fk_user_expert_tag_profile FOREIGN KEY (user_id) REFERENCES user_profiles (user_id) ON DELETE CASCADE,
    CONSTRAINT fk_user_expert_tag_tag FOREIGN KEY (tag_id) REFERENCES sys_expert_tags (id) ON DELETE CASCADE,
    CONSTRAINT chk_user_expert_tag_level CHECK (level >= 1),
    CONSTRAINT chk_user_expert_tag_xp CHECK (xp >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户标签能力表';

CREATE TABLE user_awards (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id VARCHAR(10) NOT NULL,
    award_name VARCHAR(255) NOT NULL,
    competition_name VARCHAR(255) COMMENT '竞赛名称快照',
    award_time DATETIME COMMENT '获奖时间',
    CONSTRAINT fk_user_award_user FOREIGN KEY (user_id) REFERENCES sys_users (uid) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户获奖记录';

CREATE TABLE user_award_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id VARCHAR(10) NOT NULL,
    competition_id BIGINT,
    award_name VARCHAR(255) NOT NULL,
    award_level VARCHAR(64),
    award_rank INT,
    evidence_type VARCHAR(64),
    occurred_at DATETIME,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_award_record_user FOREIGN KEY (user_id) REFERENCES sys_users (uid) ON DELETE CASCADE,
    CONSTRAINT fk_user_award_record_competition FOREIGN KEY (competition_id) REFERENCES competitions (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='结构化获奖证据表';

CREATE TABLE competition_expert_tags (
    competition_id BIGINT NOT NULL,
    tag_id BIGINT NOT NULL,
    PRIMARY KEY (competition_id, tag_id),
    CONSTRAINT fk_competition_tag_competition FOREIGN KEY (competition_id) REFERENCES competitions (id) ON DELETE CASCADE,
    CONSTRAINT fk_competition_tag_tag FOREIGN KEY (tag_id) REFERENCES sys_expert_tags (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='竞赛标签关联表';

CREATE TABLE competition_domains (
    competition_id BIGINT NOT NULL,
    domain_id BIGINT NOT NULL,
    PRIMARY KEY (competition_id, domain_id),
    CONSTRAINT fk_competition_domain_competition FOREIGN KEY (competition_id) REFERENCES competitions (id) ON DELETE CASCADE,
    CONSTRAINT fk_competition_domain_domain FOREIGN KEY (domain_id) REFERENCES sys_tags (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='竞赛领域关联表';

CREATE TABLE competition_capabilities (
    competition_id BIGINT NOT NULL,
    capability_id BIGINT NOT NULL,
    PRIMARY KEY (competition_id, capability_id),
    CONSTRAINT fk_competition_capability_competition FOREIGN KEY (competition_id) REFERENCES competitions (id) ON DELETE CASCADE,
    CONSTRAINT fk_competition_capability_tag FOREIGN KEY (capability_id) REFERENCES sys_tags (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='竞赛技能关联表';

CREATE TABLE competition_scoring_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    competition_id BIGINT NOT NULL,
    name VARCHAR(255) NOT NULL,
    weight DOUBLE NOT NULL,
    description VARCHAR(255),
    CONSTRAINT fk_scoring_item_competition FOREIGN KEY (competition_id) REFERENCES competitions (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='竞赛评分项表';

CREATE TABLE competition_awards (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    competition_id BIGINT NOT NULL,
    name VARCHAR(255) NOT NULL,
    count INT NOT NULL,
    description VARCHAR(255),
    CONSTRAINT fk_competition_award_competition FOREIGN KEY (competition_id) REFERENCES competitions (id) ON DELETE CASCADE,
    CONSTRAINT chk_competition_award_count CHECK (count > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='竞赛奖项配置表';

CREATE TABLE competition_configs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    competition_id BIGINT NOT NULL,
    config_key VARCHAR(255) NOT NULL,
    config_value JSON NOT NULL,
    UNIQUE KEY uk_competition_config_key (competition_id, config_key),
    CONSTRAINT fk_competition_config_competition FOREIGN KEY (competition_id) REFERENCES competitions (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='竞赛配置表';

CREATE TABLE competition_reservations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id VARCHAR(10) NOT NULL,
    competition_id BIGINT NOT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_competition_reservation (user_id, competition_id),
    CONSTRAINT fk_reservation_user FOREIGN KEY (user_id) REFERENCES sys_users (uid) ON DELETE CASCADE,
    CONSTRAINT fk_reservation_competition FOREIGN KEY (competition_id) REFERENCES competitions (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='竞赛收藏/预约表';

CREATE TABLE teams (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    competition_id BIGINT NOT NULL,
    name VARCHAR(255) NOT NULL,
    slogan VARCHAR(255),
    status VARCHAR(255) DEFAULT 'GATHERING',
    award VARCHAR(255),
    is_recruiting TINYINT(1) NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_team_competition FOREIGN KEY (competition_id) REFERENCES competitions (id) ON DELETE CASCADE,
    CONSTRAINT chk_team_status CHECK (status IN (
        'GATHERING', 'APPROVED', 'PENDING_APPROVAL', 'REJECTED',
        'COMPETING', 'ENDED', 'DISBANDED', 'NOT_REGISTERED'
    ))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='队伍表';

CREATE TABLE team_members (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    team_id BIGINT NOT NULL,
    user_id VARCHAR(10) NOT NULL,
    role VARCHAR(32) NOT NULL DEFAULT 'MEMBER',
    captain_slot TINYINT GENERATED ALWAYS AS (CASE WHEN role = 'CAPTAIN' THEN 1 ELSE NULL END) STORED,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_team_member (team_id, user_id),
    UNIQUE KEY uk_team_single_captain (team_id, captain_slot),
    CONSTRAINT fk_team_member_team FOREIGN KEY (team_id) REFERENCES teams (id) ON DELETE CASCADE,
    CONSTRAINT fk_team_member_user FOREIGN KEY (user_id) REFERENCES sys_users (uid) ON DELETE CASCADE,
    CONSTRAINT chk_team_member_role CHECK (role IN ('CAPTAIN', 'ADVISOR', 'MEMBER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='队伍成员表';

CREATE TABLE team_applications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    team_id BIGINT NOT NULL,
    user_id VARCHAR(10) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    message VARCHAR(255),
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_team_application (team_id, user_id, status),
    CONSTRAINT fk_team_application_team FOREIGN KEY (team_id) REFERENCES teams (id) ON DELETE CASCADE,
    CONSTRAINT fk_team_application_user FOREIGN KEY (user_id) REFERENCES sys_users (uid) ON DELETE CASCADE,
    CONSTRAINT chk_team_application_status CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'INVITED', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='入队申请与邀请表';

CREATE TABLE team_recruitments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    team_id BIGINT NOT NULL,
    requirement_desc TEXT,
    status INT NOT NULL DEFAULT 1,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_team_recruitment_team FOREIGN KEY (team_id) REFERENCES teams (id) ON DELETE CASCADE,
    CONSTRAINT chk_team_recruitment_status CHECK (status IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='队伍招募表';

CREATE TABLE team_recruitment_tags (
    recruitment_id BIGINT NOT NULL,
    tag_id BIGINT NOT NULL,
    PRIMARY KEY (recruitment_id, tag_id),
    CONSTRAINT fk_recruitment_tag_recruitment FOREIGN KEY (recruitment_id) REFERENCES team_recruitments (id) ON DELETE CASCADE,
    CONSTRAINT fk_recruitment_tag_tag FOREIGN KEY (tag_id) REFERENCES sys_expert_tags (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='队伍招募标签表';

CREATE TABLE team_recruitment_capabilities (
    recruitment_id BIGINT NOT NULL,
    capability_id BIGINT NOT NULL,
    required_weight DECIMAL(5,2) NOT NULL DEFAULT 1.00,
    PRIMARY KEY (recruitment_id, capability_id),
    CONSTRAINT fk_recruitment_capability_recruitment FOREIGN KEY (recruitment_id) REFERENCES team_recruitments (id) ON DELETE CASCADE,
    CONSTRAINT fk_recruitment_capability_tag FOREIGN KEY (capability_id) REFERENCES sys_tags (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='队伍招募能力表';

CREATE TABLE works (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    team_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description LONGTEXT,
    file_url VARCHAR(255),
    status VARCHAR(255) DEFAULT 'SUBMITTED',
    domain_id BIGINT COMMENT '作品归属领域标签ID',
    tag_source VARCHAR(32) COMMENT '标签来源（如 AI_AUTO）',
    tag_confidence DOUBLE COMMENT '标签自动归类置信度',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_work_team (team_id),
    CONSTRAINT fk_work_team FOREIGN KEY (team_id) REFERENCES teams (id) ON DELETE CASCADE,
    CONSTRAINT fk_work_domain FOREIGN KEY (domain_id) REFERENCES sys_tags (id) ON DELETE SET NULL,
    CONSTRAINT chk_work_status CHECK (status IN ('SUBMITTED', 'REVIEWING', 'REVIEWED', 'GRADED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='作品表';

CREATE TABLE work_capabilities (
    work_id BIGINT NOT NULL,
    capability_id BIGINT NOT NULL,
    PRIMARY KEY (work_id, capability_id),
    CONSTRAINT fk_work_capability_work FOREIGN KEY (work_id) REFERENCES works (id) ON DELETE CASCADE,
    CONSTRAINT fk_work_capability_tag FOREIGN KEY (capability_id) REFERENCES sys_tags (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='作品技能关联表';

CREATE TABLE work_versions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    work_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    file_url VARCHAR(255) NOT NULL,
    submit_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_final TINYINT(1) DEFAULT 0,
    remark VARCHAR(255),
    UNIQUE KEY uk_work_version (work_id, version_number),
    CONSTRAINT fk_work_version_work FOREIGN KEY (work_id) REFERENCES works (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='作品版本表';

CREATE TABLE review_templates (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    competition_id BIGINT NOT NULL,
    title VARCHAR(100),
    UNIQUE KEY uk_review_template_competition (competition_id),
    CONSTRAINT fk_review_template_competition FOREIGN KEY (competition_id) REFERENCES competitions (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='评审模板表';

CREATE TABLE review_template_criteria (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    template_id BIGINT NOT NULL,
    name VARCHAR(255) NOT NULL,
    weight DOUBLE NOT NULL,
    description VARCHAR(255),
    CONSTRAINT fk_review_template_criteria_template FOREIGN KEY (template_id) REFERENCES review_templates (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='模板评分项表';

CREATE TABLE reviews (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    work_id BIGINT NOT NULL,
    judge_id VARCHAR(10) NOT NULL,
    score DOUBLE,
    comment TEXT,
    round INT DEFAULT 1,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_review_work FOREIGN KEY (work_id) REFERENCES works (id) ON DELETE CASCADE,
    CONSTRAINT fk_review_judge FOREIGN KEY (judge_id) REFERENCES sys_users (uid),
    CONSTRAINT chk_review_round CHECK (round >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='评审记录表';

CREATE TABLE review_details (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    review_id BIGINT NOT NULL,
    item_key VARCHAR(50) NOT NULL,
    item_score DOUBLE,
    item_value VARCHAR(255),
    UNIQUE KEY uk_review_detail_item (review_id, item_key),
    CONSTRAINT fk_review_detail_review FOREIGN KEY (review_id) REFERENCES reviews (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='评审明细表';

CREATE TABLE notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id VARCHAR(10) NOT NULL,
    type VARCHAR(20),
    title VARCHAR(100),
    content TEXT,
    is_read TINYINT(1) DEFAULT 0,
    is_deleted TINYINT(1) DEFAULT 0,
    target_id BIGINT,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES sys_users (uid) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通知表';

CREATE TABLE friendships (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    requester_id VARCHAR(10) NOT NULL,
    addressee_id VARCHAR(10) NOT NULL,
    status VARCHAR(255) NOT NULL,
    message VARCHAR(255),
    requester_top TINYINT(1) DEFAULT 0,
    addressee_top TINYINT(1) DEFAULT 0,
    requester_muted TINYINT(1) DEFAULT 0,
    addressee_muted TINYINT(1) DEFAULT 0,
    is_blocked TINYINT(1) DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_friendship_direction (requester_id, addressee_id),
    CONSTRAINT fk_friendship_requester FOREIGN KEY (requester_id) REFERENCES sys_users (uid) ON DELETE CASCADE,
    CONSTRAINT fk_friendship_addressee FOREIGN KEY (addressee_id) REFERENCES sys_users (uid) ON DELETE CASCADE,
    CONSTRAINT chk_friendship_status CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='好友关系表';

CREATE TABLE chat_groups (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    avatar VARCHAR(255),
    creator_id VARCHAR(10) NOT NULL,
    team_id BIGINT,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_chat_group_team (team_id),
    CONSTRAINT fk_chat_group_creator FOREIGN KEY (creator_id) REFERENCES sys_users (uid),
    CONSTRAINT fk_chat_group_team FOREIGN KEY (team_id) REFERENCES teams (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='聊天群组表';

CREATE TABLE chat_group_reminders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    group_id BIGINT NOT NULL,
    reminder_type VARCHAR(50) NOT NULL,
    hours_before INT NOT NULL,
    UNIQUE KEY uk_group_reminder (group_id, reminder_type, hours_before),
    CONSTRAINT fk_group_reminder_group FOREIGN KEY (group_id) REFERENCES chat_groups (id) ON DELETE CASCADE,
    CONSTRAINT chk_group_reminder_type CHECK (reminder_type IN ('REG_START', 'REG_END', 'COMP_START', 'COMP_END'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='群提醒表';

CREATE TABLE chat_group_members (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    group_id BIGINT NOT NULL,
    user_id VARCHAR(10) NOT NULL,
    role VARCHAR(255) DEFAULT 'MEMBER',
    is_muted TINYINT(1) DEFAULT 0,
    is_top TINYINT(1) DEFAULT 0,
    join_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    last_read_time DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_chat_group_member (group_id, user_id),
    CONSTRAINT fk_chat_group_member_group FOREIGN KEY (group_id) REFERENCES chat_groups (id) ON DELETE CASCADE,
    CONSTRAINT fk_chat_group_member_user FOREIGN KEY (user_id) REFERENCES sys_users (uid) ON DELETE CASCADE,
    CONSTRAINT chk_chat_group_member_role CHECK (role IN ('OWNER', 'ADMIN', 'MEMBER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='群成员表';

CREATE TABLE chat_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sender_id VARCHAR(10) NOT NULL,
    receiver_id VARCHAR(10),
    group_id BIGINT,
    content TEXT NOT NULL,
    ai_payload LONGTEXT,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_read TINYINT(1) DEFAULT 0,
    is_recalled TINYINT(1) DEFAULT 0,
    reply_to_id BIGINT,
    CONSTRAINT fk_chat_message_sender FOREIGN KEY (sender_id) REFERENCES sys_users (uid) ON DELETE CASCADE,
    CONSTRAINT fk_chat_message_receiver FOREIGN KEY (receiver_id) REFERENCES sys_users (uid) ON DELETE CASCADE,
    CONSTRAINT fk_chat_message_group FOREIGN KEY (group_id) REFERENCES chat_groups (id) ON DELETE CASCADE,
    CONSTRAINT fk_chat_message_reply FOREIGN KEY (reply_to_id) REFERENCES chat_messages (id) ON DELETE SET NULL,
    CONSTRAINT chk_chat_message_target CHECK (
        (receiver_id IS NOT NULL AND group_id IS NULL) OR
        (receiver_id IS NULL AND group_id IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='聊天消息表';

CREATE TABLE peer_endorsements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    endorser_id VARCHAR(10) NOT NULL,
    recipient_id VARCHAR(10) NOT NULL,
    tag_id BIGINT NOT NULL,
    competition_id BIGINT,
    comment VARCHAR(255),
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_peer_endorsement (endorser_id, recipient_id, tag_id),
    CONSTRAINT fk_peer_endorsement_endorser FOREIGN KEY (endorser_id) REFERENCES sys_users (uid),
    CONSTRAINT fk_peer_endorsement_recipient FOREIGN KEY (recipient_id) REFERENCES sys_users (uid),
    CONSTRAINT fk_peer_endorsement_tag FOREIGN KEY (tag_id) REFERENCES sys_expert_tags (id),
    CONSTRAINT fk_peer_endorsement_competition FOREIGN KEY (competition_id) REFERENCES competitions (id),
    CONSTRAINT chk_peer_endorsement_not_self CHECK (endorser_id <> recipient_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='技能背书表';

CREATE TABLE appeals (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    work_id BIGINT NOT NULL,
    student_id VARCHAR(10) NOT NULL,
    reason TEXT,
    file_url VARCHAR(255),
    status VARCHAR(20) DEFAULT 'PENDING',
    admin_feedback TEXT,
    arbitrator_id VARCHAR(10),
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_appeal_work FOREIGN KEY (work_id) REFERENCES works (id) ON DELETE CASCADE,
    CONSTRAINT fk_appeal_student FOREIGN KEY (student_id) REFERENCES sys_users (uid) ON DELETE CASCADE,
    CONSTRAINT fk_appeal_arbitrator FOREIGN KEY (arbitrator_id) REFERENCES sys_users (uid),
    CONSTRAINT chk_appeal_status CHECK (status IN ('PENDING', 'PROCESSING', 'RESOLVED', 'REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='申诉表';

CREATE TABLE sys_audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    operation VARCHAR(255) NOT NULL,
    operator_id VARCHAR(255) NOT NULL,
    target VARCHAR(255),
    details VARCHAR(1000),
    ip_address VARCHAR(255) NOT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='审计日志表';

SET FOREIGN_KEY_CHECKS = 1;

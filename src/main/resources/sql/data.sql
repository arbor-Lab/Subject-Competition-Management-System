SET FOREIGN_KEY_CHECKS = 0;

-- Password hash for "123456"
SET @PWD := '$2a$10$2jsWlGfnM3POQ/lVpIF0HO8bQEJjcQIvLH4f7kd5gQ8cT3rwNv6JS';

INSERT INTO sys_departments (id, name, code, college, description) VALUES
  (1, '计算机学院', 'CS', '计算机学院', '负责计算机科学、软件工程与人工智能方向'),
  (2, '信息工程学院', 'IE', '信息工程学院', '负责电子信息、通信与物联网方向'),
  (3, '创新创业中心', 'IEC', '创新创业中心', '负责创新创业类竞赛与项目管理');

INSERT INTO sys_roles (id, role_name, role_code, description) VALUES
  (1, '管理员', 'ROLE_ADMIN', '系统管理员'),
  (2, '教师', 'ROLE_TEACHER', '指导教师与评审教师'),
  (3, '学生', 'ROLE_STUDENT', '参赛学生'),
  (4, '院系管理员', 'ROLE_DEPT_ADMIN', '院系竞赛管理员'),
  (5, '专家', 'ROLE_EXPERT', '评审专家');

INSERT INTO sys_users (uid, password, email, phone, nickname, avatar, status, last_login_time) VALUES
  ('1000000001', @PWD, 'admin@scms.local', '13800000001', '系统管理员', 'https://api.dicebear.com/7.x/initials/svg?seed=ADMIN', 1, '2026-04-02 09:00:00'),
  ('1000000002', @PWD, 'deptadmin@scms.local', '13800000002', '院系管理员', 'https://api.dicebear.com/7.x/initials/svg?seed=DEPT', 1, '2026-04-02 09:10:00'),
  ('2000000001', @PWD, 'teacher1@scms.local', '13800000003', '李老师', 'https://api.dicebear.com/7.x/initials/svg?seed=Teacher1', 1, '2026-04-02 09:20:00'),
  ('2000000002', @PWD, 'teacher2@scms.local', '13800000004', '王老师', 'https://api.dicebear.com/7.x/initials/svg?seed=Teacher2', 1, '2026-04-02 09:25:00'),
  ('3000000001', @PWD, 'expert1@scms.local', '13800000005', '张专家', 'https://api.dicebear.com/7.x/initials/svg?seed=Expert1', 1, '2026-04-02 09:30:00'),
  ('2024013001', @PWD, 'stu1@scms.local', '13800000011', '何强', 'https://api.dicebear.com/7.x/initials/svg?seed=S1', 1, '2026-04-02 10:00:00'),
  ('2024013002', @PWD, 'stu2@scms.local', '13800000012', '梁秀英', 'https://api.dicebear.com/7.x/initials/svg?seed=S2', 1, '2026-04-02 10:05:00'),
  ('2024013003', @PWD, 'stu3@scms.local', '13800000013', 'Beatrice', 'https://api.dicebear.com/7.x/initials/svg?seed=S3', 1, '2026-04-02 10:10:00'),
  ('2024013004', @PWD, 'stu4@scms.local', '13800000014', '陈思远', 'https://api.dicebear.com/7.x/initials/svg?seed=S4', 1, '2026-04-02 10:15:00'),
  ('2024013101', @PWD, 'stu101@scms.local', '13800000021', '林川', 'https://api.dicebear.com/7.x/initials/svg?seed=S101', 1, '2026-04-12 10:00:00'),
  ('2024013102', @PWD, 'stu102@scms.local', '13800000022', '苏晴', 'https://api.dicebear.com/7.x/initials/svg?seed=S102', 1, '2026-04-12 10:05:00'),
  ('2024013103', @PWD, 'stu103@scms.local', '13800000023', '周明哲', 'https://api.dicebear.com/7.x/initials/svg?seed=S103', 1, '2026-04-12 10:10:00'),
  ('2024013104', @PWD, 'stu104@scms.local', '13800000024', '许嘉宁', 'https://api.dicebear.com/7.x/initials/svg?seed=S104', 1, '2026-04-12 10:15:00'),
  ('2024013105', @PWD, 'stu105@scms.local', '13800000025', '罗浩', 'https://api.dicebear.com/7.x/initials/svg?seed=S105', 1, '2026-04-12 10:20:00'),
  ('2024013106', @PWD, 'stu106@scms.local', '13800000026', '沈一帆', 'https://api.dicebear.com/7.x/initials/svg?seed=S106', 1, '2026-04-12 10:25:00'),
  ('2024013107', @PWD, 'stu107@scms.local', '13800000027', '顾星遥', 'https://api.dicebear.com/7.x/initials/svg?seed=S107', 1, '2026-04-12 10:30:00'),
  ('2024013108', @PWD, 'stu108@scms.local', '13800000028', '韩知夏', 'https://api.dicebear.com/7.x/initials/svg?seed=S108', 1, '2026-04-12 10:35:00'),
  ('9999999999', @PWD, NULL, NULL, '评审机器人', 'https://api.dicebear.com/7.x/initials/svg?seed=%E8%AF%84%E5%AE%A1', 1, NULL),
  ('SYS_AST_99', @PWD, NULL, NULL, '系统智能助手', 'https://api.dicebear.com/7.x/initials/svg?seed=%E5%8A%A9%E6%89%8B', 1, NULL);

INSERT INTO sys_user_roles (user_id, role_id) VALUES
  ('1000000001', 1),
  ('1000000002', 4),
  ('2000000001', 2),
  ('2000000002', 2),
  ('3000000001', 5),
  ('2024013001', 3),
  ('2024013002', 3),
  ('2024013003', 3),
  ('2024013004', 3),
  ('2024013101', 3),
  ('2024013102', 3),
  ('2024013103', 3),
  ('2024013104', 3),
  ('2024013105', 3),
  ('2024013106', 3),
  ('2024013107', 3),
  ('2024013108', 3),
  ('9999999999', 5),
  ('SYS_AST_99', 1);

INSERT INTO sys_expert_tags (id, name, group_name, description) VALUES
  (1, '智能应用', '领域', '覆盖机器学习、生成式 AI 与智能体开发方向'),
  (2, '软件开发', '领域', '覆盖后端架构、前端工程与系统协同方向'),
  (3, '机器学习', '技能', '模型训练与推理'),
  (4, 'Vue3', '技能', '现代前端开发'),
  (5, 'Spring Boot', '技能', 'Java 后端开发'),
  (6, 'MySQL', '技能', '关系数据库设计'),
  (7, 'UI设计', '技能', '界面与交互设计'),
  (8, '项目管理', '技能', '团队协作与项目推进'),
  (9, 'Python', '技能', '数据处理与脚本开发'),
  (10, '数据分析', '技能', '数据建模与分析');

INSERT INTO expert_tag_relations (tag_id, related_tag_id) VALUES
  (1, 3),
  (1, 9),
  (1, 10),
  (2, 4),
  (2, 5),
  (2, 6),
  (2, 7),
  (2, 8);

INSERT INTO sys_tags (id, code, name_zh, name_en, tag_type, status, sort_order, description) VALUES
  (1, 'AI_LLM_APPLICATION', '智能应用', 'AI Applications', 'DOMAIN', 'ACTIVE', 10, '覆盖机器学习、生成式 AI 与智能体开发方向'),
  (2, 'FULLSTACK_ENGINEERING', '软件开发', 'Software Development', 'DOMAIN', 'ACTIVE', 20, '覆盖后端架构、前端工程与系统协同方向'),
  (3, 'MACHINE_LEARNING', '机器学习', 'Machine Learning', 'CAPABILITY', 'ACTIVE', 100, '模型训练与推理'),
  (4, 'VUE3', 'Vue3', 'Vue3', 'CAPABILITY', 'ACTIVE', 110, '现代前端开发'),
  (5, 'SPRING_BOOT', 'Spring Boot', 'Spring Boot', 'CAPABILITY', 'ACTIVE', 120, 'Java 后端开发'),
  (6, 'MYSQL', 'MySQL', 'MySQL', 'CAPABILITY', 'ACTIVE', 130, '关系数据库设计'),
  (7, 'UI_DESIGN', 'UI设计', 'UI Design', 'CAPABILITY', 'ACTIVE', 140, '界面与交互设计'),
  (8, 'PROJECT_MANAGEMENT', '项目管理', 'Project Management', 'CAPABILITY', 'ACTIVE', 150, '团队协作与项目推进'),
  (9, 'PYTHON', 'Python', 'Python', 'CAPABILITY', 'ACTIVE', 160, '数据处理与脚本开发'),
  (10, 'DATA_ANALYSIS', '数据分析', 'Data Analysis', 'CAPABILITY', 'ACTIVE', 170, '数据建模与分析');

INSERT INTO sys_tags (id, code, name_zh, name_en, tag_type, status, sort_order, description) VALUES
  (11, 'CREATIVE_PRODUCT_OPERATIONS', '创意运营', 'Creative Operations', 'DOMAIN', 'ACTIVE', 30, '融合视觉设计、产品策划、品牌传播与增长运营'),
  (12, 'BUSINESS_FINANCE_ANALYTICS', '商务分析', 'Business Analytics', 'DOMAIN', 'ACTIVE', 40, '覆盖财务、商业分析、市场研究与经营决策'),
  (13, 'EDUCATION_COMMUNICATION', '教育传播', 'Education Communication', 'DOMAIN', 'ACTIVE', 50, '覆盖课程设计、教学评估、学术写作与知识传播'),
  (14, 'LANGUAGE_CULTURE_MEDIA', '文化创意', 'Cultural Creativity', 'DOMAIN', 'ACTIVE', 60, '覆盖语言表达、内容创作、文化传播与新媒体策划'),
  (15, 'PUBLIC_GOVERNANCE_SERVICE', '公共服务', 'Public Service', 'DOMAIN', 'ACTIVE', 70, '覆盖社会调研、公共政策、社区治理与公益项目'),
  (16, 'BIO_MEDICAL_HEALTH', '医健服务', 'Health Services', 'DOMAIN', 'ACTIVE', 80, '覆盖健康管理、生物数据、康复服务与公共卫生'),
  (17, 'AGRICULTURE_ECOLOGY_FOOD', '农业生态', 'Agri Ecology', 'DOMAIN', 'ACTIVE', 90, '覆盖智慧农业、生态监测、食品研发与乡村振兴'),
  (18, 'LAW_DIGITAL_COMPLIANCE', '法务合规', 'Legal Compliance', 'DOMAIN', 'ACTIVE', 95, '覆盖法律检索、知识产权、数据合规与合同治理'),
  (101, 'USER_RESEARCH', '用户研究', 'User Research', 'CAPABILITY', 'ACTIVE', 300, '需求洞察与用户访谈'),
  (102, 'SERVICE_DESIGN', '服务设计', 'Service Design', 'CAPABILITY', 'ACTIVE', 310, '服务流程与体验设计'),
  (103, 'PRODUCT_PLANNING', '产品策划', 'Product Planning', 'CAPABILITY', 'ACTIVE', 320, '产品方案与需求规划'),
  (104, 'BRAND_COMMUNICATION', '品牌传播', 'Brand Communication', 'CAPABILITY', 'ACTIVE', 330, '品牌定位与传播内容设计'),
  (105, 'OPERATIONS_STRATEGY', '运营策略', 'Operations Strategy', 'CAPABILITY', 'ACTIVE', 340, '增长策略与运营执行'),
  (111, 'FINANCIAL_ANALYSIS', '财务分析', 'Financial Analysis', 'CAPABILITY', 'ACTIVE', 350, '财务测算与经营分析'),
  (112, 'BUSINESS_PLAN', '商业计划书', 'Business Plan', 'CAPABILITY', 'ACTIVE', 360, '商业模式与计划书撰写'),
  (113, 'MARKET_RESEARCH', '市场调研', 'Market Research', 'CAPABILITY', 'ACTIVE', 370, '市场信息采集与竞争分析'),
  (114, 'SUPPLY_CHAIN_ANALYSIS', '供应链分析', 'Supply Chain Analysis', 'CAPABILITY', 'ACTIVE', 380, '采购、履约与链路分析'),
  (115, 'CONSUMER_INSIGHT', '消费者洞察', 'Consumer Insight', 'CAPABILITY', 'ACTIVE', 390, '用户消费行为洞察'),
  (121, 'CURRICULUM_DESIGN', '课程设计', 'Curriculum Design', 'CAPABILITY', 'ACTIVE', 400, '课程结构与教学活动设计'),
  (122, 'INSTRUCTIONAL_DESIGN', '教学设计', 'Instructional Design', 'CAPABILITY', 'ACTIVE', 410, '教学目标与课堂方案设计'),
  (123, 'EDUCATION_EVALUATION', '教育评估', 'Education Evaluation', 'CAPABILITY', 'ACTIVE', 420, '学习效果与教学质量评估'),
  (124, 'ACADEMIC_WRITING', '学术写作', 'Academic Writing', 'CAPABILITY', 'ACTIVE', 430, '论文、报告与研究表达'),
  (125, 'SCIENCE_COMMUNICATION', '科普传播', 'Science Communication', 'CAPABILITY', 'ACTIVE', 440, '面向公众的知识传播'),
  (131, 'COPYWRITING', '文案策划', 'Copywriting and Campaign Planning', 'CAPABILITY', 'ACTIVE', 450, '内容选题与传播文案'),
  (132, 'NEW_MEDIA_CONTENT', '新媒体创作', 'New Media Content Creation', 'CAPABILITY', 'ACTIVE', 460, '短视频、图文与新媒体内容运营'),
  (133, 'SCRIPT_WRITING', '脚本写作', 'Script Writing', 'CAPABILITY', 'ACTIVE', 470, '剧本、视频脚本与叙事构建'),
  (134, 'CROSS_CULTURAL_COMMUNICATION', '跨文化传播', 'Cross-cultural Communication', 'CAPABILITY', 'ACTIVE', 480, '跨文化表达与国际传播'),
  (135, 'CURATION_PLANNING', '文化策展', 'Curation Planning', 'CAPABILITY', 'ACTIVE', 490, '展演活动与文化项目策划'),
  (141, 'POLICY_ANALYSIS', '公共政策分析', 'Public Policy Analysis', 'CAPABILITY', 'ACTIVE', 500, '政策研究与执行评估'),
  (142, 'SOCIAL_RESEARCH', '社会调查', 'Social Research', 'CAPABILITY', 'ACTIVE', 510, '问卷、访谈与社会研究方法'),
  (143, 'COMMUNITY_GOVERNANCE', '社区治理', 'Community Governance', 'CAPABILITY', 'ACTIVE', 520, '社区协同与基层治理'),
  (144, 'PUBLIC_WELFARE_PM', '公益项目管理', 'Public Welfare Project Management', 'CAPABILITY', 'ACTIVE', 530, '公益项目推进与资源协同'),
  (145, 'MENTAL_SUPPORT', '心理支持', 'Psychological Support', 'CAPABILITY', 'ACTIVE', 540, '心理关怀与支持服务'),
  (151, 'MEDICAL_DATA_ANALYSIS', '医学数据分析', 'Medical Data Analysis', 'CAPABILITY', 'ACTIVE', 550, '医疗与健康数据分析'),
  (152, 'HEALTH_MANAGEMENT', '健康管理', 'Health Management', 'CAPABILITY', 'ACTIVE', 560, '健康干预与服务设计'),
  (153, 'REHABILITATION_PLANNING', '康复方案设计', 'Rehabilitation Planning', 'CAPABILITY', 'ACTIVE', 570, '康复训练与方案制定'),
  (154, 'BIOINFORMATICS', '生物信息分析', 'Bioinformatics', 'CAPABILITY', 'ACTIVE', 580, '生物数据处理与分析'),
  (155, 'PUBLIC_HEALTH', '公共卫生', 'Public Health', 'CAPABILITY', 'ACTIVE', 590, '疾病预防与健康传播'),
  (161, 'SMART_AGRICULTURE', '智慧农业', 'Smart Agriculture', 'CAPABILITY', 'ACTIVE', 600, '农业数字化与智能化应用'),
  (162, 'FOOD_RND', '食品研发', 'Food Research and Development', 'CAPABILITY', 'ACTIVE', 610, '食品工艺与产品研发'),
  (163, 'AGRI_BRAND_OPERATIONS', '农产品品牌运营', 'Agricultural Brand Operations', 'CAPABILITY', 'ACTIVE', 620, '农产品品牌打造与推广'),
  (164, 'ECO_MONITORING', '生态监测', 'Ecological Monitoring', 'CAPABILITY', 'ACTIVE', 630, '环境与生态数据监测'),
  (165, 'RURAL_PLANNING', '乡村规划', 'Rural Planning', 'CAPABILITY', 'ACTIVE', 640, '乡村更新与空间规划'),
  (171, 'COMPLIANCE_REVIEW', '合规审查', 'Compliance Review', 'CAPABILITY', 'ACTIVE', 650, '业务流程与制度合规审查'),
  (172, 'INTELLECTUAL_PROPERTY', '知识产权', 'Intellectual Property', 'CAPABILITY', 'ACTIVE', 660, '专利、著作权与知识产权保护'),
  (173, 'DATA_COMPLIANCE', '数据合规', 'Data Compliance', 'CAPABILITY', 'ACTIVE', 670, '数据安全、隐私与合规治理'),
  (174, 'LEGAL_RESEARCH', '法律检索', 'Legal Research', 'CAPABILITY', 'ACTIVE', 680, '法律检索与案例分析'),
  (175, 'CONTRACT_MANAGEMENT', '合同管理', 'Contract Management', 'CAPABILITY', 'ACTIVE', 690, '合同起草、审核与履约管理');

INSERT INTO tag_domain_capabilities (domain_id, capability_id, weight, is_primary) VALUES
  (1, 3, 1.00, 1),
  (1, 9, 1.00, 1),
  (1, 10, 1.00, 1),
  (2, 4, 1.00, 1),
  (2, 5, 1.00, 1),
  (2, 6, 1.00, 1),
  (2, 7, 1.00, 1),
  (2, 8, 1.00, 1);

INSERT INTO tag_domain_capabilities (domain_id, capability_id, weight, is_primary) VALUES
  (11, 101, 1.00, 1),
  (11, 102, 1.00, 1),
  (11, 103, 1.00, 1),
  (11, 104, 1.00, 1),
  (11, 105, 1.00, 1),
  (12, 111, 1.00, 1),
  (12, 112, 1.00, 1),
  (12, 113, 1.00, 1),
  (12, 114, 1.00, 1),
  (12, 115, 1.00, 1),
  (13, 121, 1.00, 1),
  (13, 122, 1.00, 1),
  (13, 123, 1.00, 1),
  (13, 124, 1.00, 1),
  (13, 125, 1.00, 1),
  (14, 131, 1.00, 1),
  (14, 132, 1.00, 1),
  (14, 133, 1.00, 1),
  (14, 134, 1.00, 1),
  (14, 135, 1.00, 1),
  (15, 141, 1.00, 1),
  (15, 142, 1.00, 1),
  (15, 143, 1.00, 1),
  (15, 144, 1.00, 1),
  (15, 145, 1.00, 1),
  (16, 151, 1.00, 1),
  (16, 152, 1.00, 1),
  (16, 153, 1.00, 1),
  (16, 154, 1.00, 1),
  (16, 155, 1.00, 1),
  (17, 161, 1.00, 1),
  (17, 162, 1.00, 1),
  (17, 163, 1.00, 1),
  (17, 164, 1.00, 1),
  (17, 165, 1.00, 1),
  (18, 171, 1.00, 1),
  (18, 172, 1.00, 1),
  (18, 173, 1.00, 1),
  (18, 174, 1.00, 1),
  (18, 175, 1.00, 1);

INSERT INTO user_profiles (user_id, real_name, major, grade, title, department_id, introduction) VALUES
  ('1000000001', '管理员', '信息管理', NULL, '系统管理员', 3, '负责系统治理与全局配置。'),
  ('1000000002', '院系管理员', '软件工程', NULL, '院系管理员', 1, '负责院系竞赛组织与审核。'),
  ('2000000001', '李明', '软件工程', NULL, '副教授', 1, '长期指导软件类竞赛与项目实践。'),
  ('2000000002', '王颖', '人工智能', NULL, '教授', 1, '专注机器学习与数据分析教学。'),
  ('3000000001', '张伟', '数据科学', NULL, '校外专家', 3, '外聘评审专家，擅长大模型应用。'),
  ('2024013001', '何强', '软件工程', '2024级', '本科生', 1, '后端开发负责人，擅长 Spring Boot 与数据库设计。'),
  ('2024013002', '梁秀英', '计算机科学与技术', '2024级', '本科生', 1, '负责前端与产品实现，善于协作。'),
  ('2024013003', 'Beatrice', '人工智能', '2024级', '本科生', 1, '擅长数据建模与算法实验。'),
  ('2024013004', '陈思远', '数字媒体技术', '2024级', '本科生', 2, '关注 UI 与产品体验设计。'),
  ('2024013101', '林川', '软件工程', '2024级', '本科生', 1, '熟悉前后端协同开发，擅长交付推进。'),
  ('2024013102', '苏晴', '计算机科学与技术', '2024级', '本科生', 1, '擅长数据库建模与系统联调。'),
  ('2024013103', '周明哲', '数据科学与大数据技术', '2024级', '本科生', 1, '负责数据建模、指标设计与实验分析。'),
  ('2024013104', '许嘉宁', '人工智能', '2024级', '本科生', 1, '擅长模型应用与算法设计。'),
  ('2024013105', '罗浩', '网络工程', '2023级', '本科生', 2, '关注系统安全、接口治理与部署稳定性。'),
  ('2024013106', '沈一帆', '数字媒体技术', '2023级', '本科生', 2, '聚焦交互体验、可视化与产品呈现。'),
  ('2024013107', '顾星遥', '软件工程', '2023级', '本科生', 1, '擅长项目统筹、节奏控制与团队协同。'),
  ('2024013108', '韩知夏', '计算机科学与技术', '2024级', '本科生', 1, '兼顾前端实现与后端联调，交付效率高。'),
  ('9999999999', '评审机器人', NULL, NULL, 'AI评审专家', 3, '系统内置自动评审机器人。'),
  ('SYS_AST_99', '系统智能助手', NULL, NULL, '智能助手', 3, '系统内置站内智能助手。');

INSERT INTO user_expert_tags (user_id, tag_id, level, xp, last_earned_time) VALUES
  ('2000000001', 2, 3, 380, '2026-03-20 12:00:00'),
  ('2000000001', 5, 3, 420, '2026-03-20 12:00:00'),
  ('2000000002', 1, 3, 450, '2026-03-20 12:05:00'),
  ('2000000002', 3, 3, 500, '2026-03-20 12:05:00'),
  ('3000000001', 1, 3, 520, '2026-03-20 12:10:00'),
  ('3000000001', 10, 3, 460, '2026-03-20 12:10:00'),
  ('2024013001', 5, 2, 220, '2026-03-21 09:00:00'),
  ('2024013001', 6, 2, 180, '2026-03-21 09:00:00'),
  ('2024013002', 4, 2, 210, '2026-03-21 09:05:00'),
  ('2024013002', 7, 1, 120, '2026-03-21 09:05:00'),
  ('2024013003', 3, 2, 240, '2026-03-21 09:10:00'),
  ('2024013003', 10, 2, 200, '2026-03-21 09:10:00'),
  ('2024013004', 7, 2, 160, '2026-03-21 09:15:00'),
  ('2024013004', 8, 1, 80, '2026-03-21 09:15:00'),
  ('2024013101', 4, 2, 180, '2026-04-12 10:40:00'),
  ('2024013101', 8, 2, 150, '2026-04-12 10:40:00'),
  ('2024013102', 5, 2, 210, '2026-04-12 10:42:00'),
  ('2024013102', 6, 2, 190, '2026-04-12 10:42:00'),
  ('2024013103', 3, 2, 240, '2026-04-12 10:44:00'),
  ('2024013103', 10, 2, 220, '2026-04-12 10:44:00'),
  ('2024013104', 3, 2, 230, '2026-04-12 10:46:00'),
  ('2024013104', 9, 2, 180, '2026-04-12 10:46:00'),
  ('2024013105', 5, 2, 160, '2026-04-12 10:48:00'),
  ('2024013105', 6, 2, 170, '2026-04-12 10:48:00'),
  ('2024013106', 7, 2, 210, '2026-04-12 10:50:00'),
  ('2024013106', 8, 2, 200, '2026-04-12 10:50:00'),
  ('2024013107', 8, 2, 210, '2026-04-12 10:52:00'),
  ('2024013107', 9, 1, 120, '2026-04-12 10:52:00'),
  ('2024013108', 4, 2, 200, '2026-04-12 10:54:00'),
  ('2024013108', 5, 2, 190, '2026-04-12 10:54:00'),
  ('9999999999', 1, 3, 800, '2026-03-21 09:20:00');

INSERT INTO user_tag_facts (
  id, user_id, capability_id, source, selected, verified, xp, level, confidence, evidence_type, evidence_id, last_evidence_time
) VALUES
  (1, '2000000001', 5, 'LEGACY_IMPORT', 1, 1, 420, 3, 0.90, 'legacy_user_expert_tags', '2000000001:5', '2026-03-20 12:00:00'),
  (2, '2000000002', 3, 'LEGACY_IMPORT', 1, 1, 500, 3, 0.92, 'legacy_user_expert_tags', '2000000002:3', '2026-03-20 12:05:00'),
  (3, '3000000001', 10, 'LEGACY_IMPORT', 1, 1, 460, 3, 0.92, 'legacy_user_expert_tags', '3000000001:10', '2026-03-20 12:10:00'),
  (4, '2024013001', 5, 'USER_SELECTED', 1, 0, 220, 2, 1.00, 'profile', '2024013001:5', '2026-03-21 09:00:00'),
  (5, '2024013001', 6, 'USER_SELECTED', 1, 0, 180, 2, 1.00, 'profile', '2024013001:6', '2026-03-21 09:00:00'),
  (6, '2024013002', 4, 'USER_SELECTED', 1, 0, 210, 2, 1.00, 'profile', '2024013002:4', '2026-03-21 09:05:00'),
  (7, '2024013002', 7, 'SYSTEM_INFERRED', 0, 0, 120, 1, 0.70, 'legacy_user_expert_tags', '2024013002:7', '2026-03-21 09:05:00'),
  (8, '2024013003', 3, 'USER_SELECTED', 1, 1, 240, 2, 1.00, 'profile', '2024013003:3', '2026-03-21 09:10:00'),
  (9, '2024013003', 10, 'AWARD_GRANTED', 0, 1, 200, 2, 0.95, 'award', 'award:2', '2026-03-21 09:10:00'),
  (10, '2024013004', 7, 'USER_SELECTED', 1, 0, 160, 2, 1.00, 'profile', '2024013004:7', '2026-03-21 09:15:00'),
  (11, '2024013004', 8, 'SYSTEM_INFERRED', 0, 0, 80, 1, 0.65, 'legacy_user_expert_tags', '2024013004:8', '2026-03-21 09:15:00'),
  (12, '2024013101', 4, 'USER_SELECTED', 1, 0, 180, 2, 1.00, 'profile', '2024013101:4', '2026-04-12 10:40:00'),
  (13, '2024013101', 8, 'USER_SELECTED', 1, 0, 150, 2, 1.00, 'profile', '2024013101:8', '2026-04-12 10:40:00'),
  (14, '2024013102', 5, 'USER_SELECTED', 1, 0, 210, 2, 1.00, 'profile', '2024013102:5', '2026-04-12 10:42:00'),
  (15, '2024013102', 6, 'USER_SELECTED', 1, 0, 190, 2, 1.00, 'profile', '2024013102:6', '2026-04-12 10:42:00'),
  (16, '2024013103', 3, 'USER_SELECTED', 1, 1, 240, 2, 1.00, 'profile', '2024013103:3', '2026-04-12 10:44:00'),
  (17, '2024013103', 10, 'USER_SELECTED', 1, 1, 220, 2, 1.00, 'profile', '2024013103:10', '2026-04-12 10:44:00'),
  (18, '2024013104', 3, 'USER_SELECTED', 1, 0, 230, 2, 1.00, 'profile', '2024013104:3', '2026-04-12 10:46:00'),
  (19, '2024013104', 9, 'USER_SELECTED', 1, 0, 180, 2, 1.00, 'profile', '2024013104:9', '2026-04-12 10:46:00'),
  (20, '2024013105', 5, 'USER_SELECTED', 1, 0, 160, 2, 1.00, 'profile', '2024013105:5', '2026-04-12 10:48:00'),
  (21, '2024013105', 6, 'USER_SELECTED', 1, 0, 170, 2, 1.00, 'profile', '2024013105:6', '2026-04-12 10:48:00'),
  (22, '2024013106', 7, 'USER_SELECTED', 1, 0, 210, 2, 1.00, 'profile', '2024013106:7', '2026-04-12 10:50:00'),
  (23, '2024013106', 8, 'USER_SELECTED', 1, 0, 200, 2, 1.00, 'profile', '2024013106:8', '2026-04-12 10:50:00'),
  (24, '2024013107', 8, 'USER_SELECTED', 1, 0, 210, 2, 1.00, 'profile', '2024013107:8', '2026-04-12 10:52:00'),
  (25, '2024013107', 9, 'SYSTEM_INFERRED', 0, 0, 120, 1, 0.70, 'legacy_user_expert_tags', '2024013107:9', '2026-04-12 10:52:00'),
  (26, '2024013108', 4, 'USER_SELECTED', 1, 0, 200, 2, 1.00, 'profile', '2024013108:4', '2026-04-12 10:54:00'),
  (27, '2024013108', 5, 'USER_SELECTED', 1, 0, 190, 2, 1.00, 'profile', '2024013108:5', '2026-04-12 10:54:00');

INSERT INTO user_review_domains (user_id, domain_id, source) VALUES
  ('2000000001', 2, 'LEGACY_IMPORT'),
  ('2000000002', 1, 'LEGACY_IMPORT'),
  ('3000000001', 1, 'LEGACY_IMPORT'),
  ('9999999999', 1, 'LEGACY_IMPORT');

INSERT INTO user_awards (id, user_id, award_name, competition_name, award_time) VALUES
  (1, '2024013001', '一等奖', '2025年校级AI创新应用竞赛', '2026-03-18 18:00:00'),
  (2, '2024013003', '二等奖', '2025年校级AI创新应用竞赛', '2026-03-18 18:00:00'),
  (3, '2000000001', '优秀指导教师', '2025年校级AI创新应用竞赛', '2026-03-18 18:00:00'),
  (4, '2024013103', '一等奖', '2026年校级数据智能治理挑战赛', '2026-04-30 18:00:00'),
  (5, '2024013101', '二等奖', '2026年校级数据智能治理挑战赛', '2026-04-30 18:00:00'),
  (6, '2024013108', '三等奖', '2026年校级数据智能治理挑战赛', '2026-04-30 18:00:00'),
  (7, '2024013106', '一等奖', '2026年校级数字媒体创意设计赛', '2026-05-12 18:00:00'),
  (8, '2024013107', '二等奖', '2026年校级数字媒体创意设计赛', '2026-05-12 18:00:00'),
  (9, '2024013104', '三等奖', '2026年校级数字媒体创意设计赛', '2026-05-12 18:00:00'),
  (10, '2000000002', '优秀指导教师', '2026年校级数据智能治理挑战赛', '2026-04-30 18:00:00'),
  (11, '2000000001', '优秀指导教师', '2026年校级数字媒体创意设计赛', '2026-05-12 18:00:00');

INSERT INTO user_award_records (id, user_id, competition_id, award_name, award_level, award_rank, evidence_type, occurred_at) VALUES
  (1, '2024013001', 100, '一等奖', '校级', 1, 'team_award', '2026-03-18 18:00:00'),
  (2, '2024013003', 100, '二等奖', '校级', 2, 'team_award', '2026-03-18 18:00:00'),
  (3, '2000000001', 100, '优秀指导教师', '校级', NULL, 'mentor_award', '2026-03-18 18:00:00'),
  (4, '2024013103', 102, '一等奖', '校级', 1, 'team_award', '2026-04-30 18:00:00'),
  (5, '2024013101', 102, '二等奖', '校级', 2, 'team_award', '2026-04-30 18:00:00'),
  (6, '2024013108', 102, '三等奖', '校级', 3, 'team_award', '2026-04-30 18:00:00'),
  (7, '2024013106', 103, '一等奖', '校级', 1, 'team_award', '2026-05-12 18:00:00'),
  (8, '2024013107', 103, '二等奖', '校级', 2, 'team_award', '2026-05-12 18:00:00'),
  (9, '2024013104', 103, '三等奖', '校级', 3, 'team_award', '2026-05-12 18:00:00'),
  (10, '2000000002', 102, '优秀指导教师', '校级', NULL, 'mentor_award', '2026-04-30 18:00:00'),
  (11, '2000000001', 103, '优秀指导教师', '校级', NULL, 'mentor_award', '2026-05-12 18:00:00');

INSERT INTO competitions (
  id, title, cover_url, type, level, host_unit, description, rules, status, created_by, department_id,
  reg_start_time, reg_end_time, comp_start_time, comp_end_time, review_start_time, review_end_time, conclusion_time,
  max_participants, min_team_members
) VALUES
  (
    100, '2025年校级AI创新应用竞赛', 'https://picsum.photos/seed/comp100/900/420', '学科竞赛', '校级',
    '计算机学院竞赛委员会', '聚焦大模型、智能应用与行业场景落地的综合性竞赛。', '提交原创作品，按模板进行多维度评审。', 'RESULT_ANNOUNCED',
    '1000000001', 1, '2026-01-10 08:00:00', '2026-02-10 23:59:59', '2026-02-15 08:00:00', '2026-03-01 23:59:59',
    '2026-03-02 08:00:00', '2026-03-12 23:59:59', '2026-03-18 23:59:59', 5, 1
  ),
  (
    101, '2026年校级全栈协同开发赛', 'https://picsum.photos/seed/comp101/900/420', '学科竞赛', '校级',
    '信息工程学院竞赛委员会', '面向前后端协作、产品实现与团队项目管理的综合开发竞赛。', '允许在报名期自由组队并发布招募需求。', 'REGISTRATION',
    '1000000002', 2, '2026-03-20 08:00:00', '2026-04-20 23:59:59', '2026-04-25 08:00:00', '2026-05-10 23:59:59',
    '2026-05-11 08:00:00', '2026-05-20 23:59:59', '2026-05-25 23:59:59', 6, 2
  ),
  (
    102, '2026年校级数据智能治理挑战赛', 'https://picsum.photos/seed/comp102/900/420', '学科竞赛', '校级',
    '计算机学院竞赛委员会', '聚焦数据产品、智能治理与业务分析协同落地的综合挑战赛。', '要求围绕真实场景完成作品设计、系统实现与治理复盘。', 'ENDED',
    '1000000001', 1, '2026-02-18 08:00:00', '2026-03-15 23:59:59', '2026-03-20 08:00:00', '2026-04-08 23:59:59',
    '2026-04-10 08:00:00', '2026-04-24 23:59:59', '2026-04-30 23:59:59', 5, 2
  ),
  (
    103, '2026年校级数字媒体创意设计赛', 'https://picsum.photos/seed/comp103/900/420', '创意实践', '校级',
    '创新创业中心', '围绕数字内容、交互叙事与可视化表达进行产品化创意设计。', '强调跨专业协作、完整表达与交付质量。', 'ENDED',
    '1000000002', 3, '2026-03-01 08:00:00', '2026-03-28 23:59:59', '2026-04-02 08:00:00', '2026-04-20 23:59:59',
    '2026-04-22 08:00:00', '2026-05-06 23:59:59', '2026-05-12 23:59:59', 6, 2
  );

INSERT INTO competition_expert_tags (competition_id, tag_id) VALUES
  (100, 1),
  (100, 2),
  (101, 2),
  (101, 7),
  (101, 8),
  (102, 1),
  (102, 2),
  (102, 10),
  (103, 7),
  (103, 8);

INSERT INTO competition_domains (competition_id, domain_id) VALUES
  (100, 1),
  (101, 2),
  (102, 1),
  (102, 12),
  (103, 11),
  (103, 14);

INSERT INTO competition_scoring_items (id, competition_id, name, weight, description) VALUES
  (1, 100, '创新性', 0.40, '关注方案新颖程度'),
  (2, 100, '完整性', 0.30, '关注系统实现与文档完备度'),
  (3, 100, '实用性', 0.30, '关注真实场景可落地性'),
  (4, 101, '技术实现', 0.45, '关注前后端实现质量'),
  (5, 101, '协作效率', 0.25, '关注项目管理与团队协作'),
  (6, 101, '用户体验', 0.30, '关注产品体验与设计'),
  (7, 102, '数据治理深度', 0.35, '关注指标体系、治理策略与数据可信度'),
  (8, 102, '智能应用效果', 0.35, '关注模型应用与业务价值'),
  (9, 102, '协作与落地', 0.30, '关注方案可执行性与团队协同'),
  (10, 103, '创意表达', 0.35, '关注创意完整度与叙事表达'),
  (11, 103, '视觉实现', 0.35, '关注视觉语言与交互落地'),
  (12, 103, '用户体验', 0.30, '关注产品可用性与体验一致性');

INSERT INTO competition_awards (id, competition_id, name, count, description) VALUES
  (1, 100, '一等奖', 1, '综合评分最高队伍'),
  (2, 100, '二等奖', 1, '综合评分第二名队伍'),
  (3, 101, '最佳协作奖', 1, '团队协作表现最佳'),
  (4, 101, '最佳产品奖', 1, '用户体验与产品完整度最佳'),
  (5, 102, '一等奖', 1, '综合得分最高队伍'),
  (6, 102, '二等奖', 1, '治理方案与交付表现突出'),
  (7, 102, '三等奖', 1, '整体表现稳健'),
  (8, 103, '一等奖', 1, '创意与落地表现最佳'),
  (9, 103, '二等奖', 1, '作品完成度与表达质量突出'),
  (10, 103, '三等奖', 1, '交互与视觉呈现表现良好');

INSERT INTO competition_configs (id, competition_id, config_key, config_value) VALUES
  (1, 100, 'ALLOW_EXTERNAL_FILES', '{"enabled": true, "maxSizeMb": 100}'),
  (2, 101, 'TEAM_CHAT_RULES', '{"autoCreateGroup": true, "allowSystemReminder": true}'),
  (3, 102, 'ALLOW_EXTERNAL_FILES', '{"enabled": true, "maxSizeMb": 150}'),
  (4, 103, 'TEAM_CHAT_RULES', '{"autoCreateGroup": true, "allowSystemReminder": true}');

INSERT INTO competition_reservations (id, user_id, competition_id, create_time) VALUES
  (1, '2024013004', 101, '2026-03-25 10:00:00'),
  (2, '2024013002', 100, '2026-02-01 09:00:00'),
  (3, '2024013103', 102, '2026-03-03 12:00:00'),
  (4, '2024013106', 103, '2026-03-15 15:30:00');

INSERT INTO teams (id, competition_id, name, slogan, status, award, is_recruiting) VALUES
  (500, 100, '智创先锋队', '让智能应用真正解决问题', 'ENDED', '一等奖', 0),
  (501, 100, '数智探索队', '用数据驱动决策，用算法创造价值', 'ENDED', '二等奖', 0),
  (510, 101, '云帆协作队', '全栈协作，快速交付', 'GATHERING', NULL, 1),
  (520, 102, '数策远航队', '让治理指标真正服务业务决策', 'ENDED', '二等奖', 0),
  (521, 102, '星火智算队', '用智能分析发现真正的问题', 'ENDED', '一等奖', 0),
  (522, 102, '蓝图工坊队', '数据清晰，方案落地', 'ENDED', '三等奖', 0),
  (523, 103, '创界实验队', '让创意从想法变成完整体验', 'ENDED', '二等奖', 0),
  (524, 103, '云程攻坚队', '视觉、交互与故事表达并重', 'ENDED', '一等奖', 0),
  (525, 103, '光影叙事队', '以内容设计连接用户感知', 'ENDED', '三等奖', 0);

INSERT INTO team_members (id, team_id, user_id, role) VALUES
  (1, 500, '2024013001', 'CAPTAIN'),
  (2, 500, '2024013002', 'MEMBER'),
  (3, 500, '2000000001', 'ADVISOR'),
  (4, 501, '2024013003', 'CAPTAIN'),
  (5, 501, '2000000002', 'ADVISOR'),
  (6, 510, '2024013004', 'CAPTAIN'),
  (7, 510, '2000000001', 'ADVISOR'),
  (8, 520, '2024013101', 'CAPTAIN'),
  (9, 520, '2024013102', 'MEMBER'),
  (10, 520, '2024013105', 'MEMBER'),
  (11, 520, '2000000001', 'ADVISOR'),
  (12, 521, '2024013103', 'CAPTAIN'),
  (13, 521, '2024013104', 'MEMBER'),
  (14, 521, '2024013106', 'MEMBER'),
  (15, 521, '2000000002', 'ADVISOR'),
  (16, 522, '2024013108', 'CAPTAIN'),
  (17, 522, '2024013102', 'MEMBER'),
  (18, 522, '2024013107', 'MEMBER'),
  (19, 522, '2000000002', 'ADVISOR'),
  (20, 523, '2024013107', 'CAPTAIN'),
  (21, 523, '2024013106', 'MEMBER'),
  (22, 523, '2024013101', 'MEMBER'),
  (23, 523, '2000000001', 'ADVISOR'),
  (24, 524, '2024013104', 'CAPTAIN'),
  (25, 524, '2024013103', 'MEMBER'),
  (26, 524, '2024013108', 'MEMBER'),
  (27, 524, '2000000002', 'ADVISOR'),
  (28, 525, '2024013105', 'CAPTAIN'),
  (29, 525, '2024013106', 'MEMBER'),
  (30, 525, '2024013102', 'MEMBER'),
  (31, 525, '2000000001', 'ADVISOR');

INSERT INTO team_applications (id, team_id, user_id, status, message, create_time) VALUES
  (1, 510, '2024013002', 'PENDING', '我有 Vue3 和协作开发经验，希望加入一起做产品。', '2026-04-01 19:30:00');

INSERT INTO team_recruitments (id, team_id, requirement_desc, status, create_time) VALUES
  (1, 510, '招募熟悉 Spring Boot 与 Vue3 的同学，负责协同开发与接口联调。', 1, '2026-04-01 20:00:00');

INSERT INTO team_recruitment_tags (recruitment_id, tag_id) VALUES
  (1, 4),
  (1, 5),
  (1, 8);

INSERT INTO team_recruitment_capabilities (recruitment_id, capability_id, required_weight) VALUES
  (1, 4, 1.00),
  (1, 5, 1.00),
  (1, 8, 1.00);

INSERT INTO works (id, team_id, title, description, file_url, status) VALUES
  (1000, 500, '基于大模型的竞赛助手平台', '面向竞赛报名、问答与推荐场景的智能辅助系统。', '/files/work/ai-assistant-final.zip', 'REVIEWED'),
  (1001, 501, '数据驱动的训练营管理平台', '聚焦过程跟踪、数据看板与团队协作的管理系统。', '/files/work/data-camp-final.zip', 'REVIEWED'),
  (1002, 520, '面向竞赛运营的数据治理驾驶舱', '提供指标梳理、异常发现与治理闭环跟踪能力。', '/files/work/data-governance-dash.zip', 'REVIEWED'),
  (1003, 521, '数据智能治理中台', '面向业务场景整合分析、告警与运营洞察的智能平台。', '/files/work/data-governance-hub.zip', 'REVIEWED'),
  (1004, 522, '竞赛数据质量巡检助手', '基于规则与分析模型完成数据质量扫描与修复建议。', '/files/work/data-quality-assistant.zip', 'REVIEWED'),
  (1005, 523, '校园文化互动展陈系统', '结合内容策划、交互视觉与空间叙事的数字展陈方案。', '/files/work/campus-exhibition.zip', 'REVIEWED'),
  (1006, 524, '沉浸式赛事成果可视化叙事平台', '以视觉叙事和交互体验展示竞赛成果与团队故事。', '/files/work/storytelling-platform.zip', 'REVIEWED'),
  (1007, 525, '数字创意内容编排工作台', '用于活动内容策划、传播编排与多端素材联动。', '/files/work/creative-content-studio.zip', 'REVIEWED');

INSERT INTO work_versions (id, work_id, version_number, file_url, submit_time, is_final, remark) VALUES
  (1, 1000, 1, '/files/work/ai-assistant-v1.zip', '2026-02-20 20:00:00', 0, '初版提交'),
  (2, 1000, 2, '/files/work/ai-assistant-final.zip', '2026-02-28 21:30:00', 1, '终版提交'),
  (3, 1001, 1, '/files/work/data-camp-final.zip', '2026-02-26 18:00:00', 1, '终版提交'),
  (4, 1002, 1, '/files/work/data-governance-dash.zip', '2026-04-06 20:00:00', 1, '终版提交'),
  (5, 1003, 1, '/files/work/data-governance-hub.zip', '2026-04-07 21:00:00', 1, '终版提交'),
  (6, 1004, 1, '/files/work/data-quality-assistant.zip', '2026-04-08 19:30:00', 1, '终版提交'),
  (7, 1005, 1, '/files/work/campus-exhibition.zip', '2026-04-18 18:20:00', 1, '终版提交'),
  (8, 1006, 1, '/files/work/storytelling-platform.zip', '2026-04-19 21:10:00', 1, '终版提交'),
  (9, 1007, 1, '/files/work/creative-content-studio.zip', '2026-04-18 20:45:00', 1, '终版提交');

INSERT INTO review_templates (id, competition_id, title) VALUES
  (1, 100, 'AI创新应用标准评审模板'),
  (2, 101, '全栈协同开发评审模板'),
  (3, 102, '数据智能治理标准评审模板'),
  (4, 103, '数字媒体创意标准评审模板');

INSERT INTO review_template_criteria (id, template_id, name, weight, description) VALUES
  (1, 1, '创新性', 40.0, '关注项目的新颖性与差异化'),
  (2, 1, '完整性', 30.0, '关注功能、文档与交付完整度'),
  (3, 1, '实用性', 30.0, '关注可落地性与用户价值'),
  (4, 2, '技术实现', 45.0, '关注实现质量'),
  (5, 2, '协作效率', 25.0, '关注团队协作'),
  (6, 2, '用户体验', 30.0, '关注产品体验'),
  (7, 3, '数据治理深度', 35.0, '关注数据资产梳理与治理完整度'),
  (8, 3, '智能分析能力', 35.0, '关注模型与分析方法的有效性'),
  (9, 3, '业务落地性', 30.0, '关注方案实际落地价值'),
  (10, 4, '创意表达', 35.0, '关注叙事与创意完整性'),
  (11, 4, '视觉实现', 35.0, '关注界面、动效与整体视觉质量'),
  (12, 4, '体验一致性', 30.0, '关注用户旅程与交互可用性');

INSERT INTO reviews (id, work_id, judge_id, score, comment, round, create_time) VALUES
  (1, 1000, '2000000001', 92.0, '整体实现完整，接口设计规范，作品完成度高。', 1, '2026-03-05 14:00:00'),
  (2, 1000, '3000000001', 95.0, '创新点鲜明，智能辅助能力具有较强场景价值。', 1, '2026-03-06 10:00:00'),
  (3, 1001, '2000000002', 88.0, '数据看板设计合理，建议继续优化交互细节。', 1, '2026-03-06 16:30:00'),
  (4, 1002, '2000000001', 89.0, '治理视角完整，建议继续加强异常归因闭环。', 1, '2026-04-22 14:20:00'),
  (5, 1003, '2000000002', 95.0, '数据分析能力突出，治理闭环与业务结合度高。', 1, '2026-04-22 16:10:00'),
  (6, 1004, '3000000001', 86.0, '工具思路清晰，建议补强可视化表达与告警细节。', 1, '2026-04-23 10:15:00'),
  (7, 1005, '2000000001', 90.0, '内容组织完整，交互节奏与叙事表达平衡较好。', 1, '2026-05-05 15:30:00'),
  (8, 1006, '2000000002', 94.0, '视觉叙事和产品表达都较成熟，整体完成度高。', 1, '2026-05-05 17:00:00'),
  (9, 1007, '3000000001', 87.0, '创意方向明确，建议进一步加强流程协同部分。', 1, '2026-05-06 09:40:00');

INSERT INTO review_details (id, review_id, item_key, item_score, item_value) VALUES
  (1, 1, '创新性', 90.0, NULL),
  (2, 1, '完整性', 93.0, NULL),
  (3, 1, '实用性', 93.0, NULL),
  (4, 2, '创新性', 96.0, NULL),
  (5, 2, '完整性', 94.0, NULL),
  (6, 2, '实用性', 95.0, NULL),
  (7, 3, '创新性', 86.0, NULL),
  (8, 3, '完整性', 89.0, NULL),
  (9, 3, '实用性', 89.0, NULL),
  (10, 4, '数据治理深度', 88.0, NULL),
  (11, 4, '智能分析能力', 90.0, NULL),
  (12, 4, '业务落地性', 89.0, NULL),
  (13, 5, '数据治理深度', 95.0, NULL),
  (14, 5, '智能分析能力', 96.0, NULL),
  (15, 5, '业务落地性', 94.0, NULL),
  (16, 6, '数据治理深度', 84.0, NULL),
  (17, 6, '智能分析能力', 87.0, NULL),
  (18, 6, '业务落地性', 87.0, NULL),
  (19, 7, '创意表达', 91.0, NULL),
  (20, 7, '视觉实现', 89.0, NULL),
  (21, 7, '体验一致性', 90.0, NULL),
  (22, 8, '创意表达', 95.0, NULL),
  (23, 8, '视觉实现', 94.0, NULL),
  (24, 8, '体验一致性', 93.0, NULL),
  (25, 9, '创意表达', 86.0, NULL),
  (26, 9, '视觉实现', 88.0, NULL),
  (27, 9, '体验一致性', 87.0, NULL);

INSERT INTO notifications (id, user_id, type, title, content, is_read, is_deleted, target_id, create_time) VALUES
  (1, '2024013001', 'REVIEW', '作品评审完成', '您的作品《基于大模型的竞赛助手平台》已完成评审，当前平均分为 93.5。', 0, 0, 1000, '2026-03-06 10:10:00'),
  (2, '2024013004', 'TEAM', '新的招募申请', '学生梁秀英申请加入云帆协作队。', 0, 0, 510, '2026-04-01 19:35:00');

INSERT INTO friendships (
  id, requester_id, addressee_id, status, message, requester_top, addressee_top, requester_muted, addressee_muted, is_blocked, create_time
) VALUES
  (1, '2024013001', '2024013002', 'ACCEPTED', '竞赛搭子，继续合作。', 1, 0, 0, 0, 0, '2026-03-15 12:00:00'),
  (2, '2024013003', '2024013004', 'PENDING', '想邀请你一起参加全栈协同开发赛。', 0, 0, 0, 0, 0, '2026-04-01 13:00:00');

INSERT INTO chat_groups (id, name, avatar, creator_id, team_id, create_time, update_time) VALUES
  (1, '智创先锋队群聊', 'https://api.dicebear.com/7.x/initials/svg?seed=Team500', '2000000001', 500, '2026-02-15 20:00:00', '2026-03-06 10:10:00'),
  (2, '云帆协作队群聊', 'https://api.dicebear.com/7.x/initials/svg?seed=Team510', '2024013004', 510, '2026-03-28 20:00:00', '2026-04-01 20:05:00');

INSERT INTO chat_group_reminders (id, group_id, reminder_type, hours_before) VALUES
  (1, 1, 'COMP_START', 24),
  (2, 1, 'COMP_END', 3),
  (3, 2, 'REG_END', 24);

INSERT INTO chat_group_members (id, group_id, user_id, role, is_muted, is_top, join_time, last_read_time) VALUES
  (1, 1, '2000000001', 'OWNER', 0, 0, '2026-02-15 20:00:00', '2026-03-06 10:20:00'),
  (2, 1, '2024013001', 'ADMIN', 0, 1, '2026-02-15 20:05:00', '2026-03-06 10:21:00'),
  (3, 1, '2024013002', 'MEMBER', 0, 0, '2026-02-15 20:05:00', '2026-03-06 10:22:00'),
  (4, 2, '2024013004', 'OWNER', 0, 1, '2026-03-28 20:00:00', '2026-04-01 20:10:00'),
  (5, 2, '2000000001', 'ADMIN', 0, 0, '2026-03-28 20:05:00', '2026-04-01 20:10:00');

INSERT INTO chat_messages (id, sender_id, receiver_id, group_id, content, create_time, is_read, is_recalled, reply_to_id) VALUES
  (1, '2000000001', NULL, 1, '欢迎大家参加 AI 创新应用竞赛，作品评审已全部完成。', '2026-03-06 09:50:00', 1, 0, NULL),
  (2, '2024013001', NULL, 1, '收到，感谢老师指导，我们会继续优化系统。', '2026-03-06 09:55:00', 1, 0, 1),
  (3, '2024013004', NULL, 2, '大家好，云帆协作队开始招募啦，欢迎有 Spring Boot 和 Vue3 经验的同学加入。', '2026-04-01 20:05:00', 0, 0, NULL);

INSERT INTO peer_endorsements (id, endorser_id, recipient_id, tag_id, competition_id, comment, create_time, update_time) VALUES
  (1, '2024013002', '2024013001', 5, 100, '团队中 Java 后端能力很强，接口设计和代码规范都非常稳。', '2026-03-07 11:00:00', '2026-03-07 11:00:00');

INSERT INTO appeals (id, work_id, student_id, reason, file_url, status, admin_feedback, arbitrator_id, create_time, update_time) VALUES
  (1, 1000, '2024013001', '希望复核“创新性”评分细项，补充说明材料已上传。', '/files/appeal/appeal-1000.pdf', 'PROCESSING', '已受理，正在安排二次核查。', '2000000002', '2026-03-08 13:00:00', '2026-03-09 09:00:00');

INSERT INTO sys_audit_logs (id, operation, operator_id, target, details, ip_address, create_time) VALUES
  (1, 'LOGIN', '1000000001', 'AUTH_SYSTEM', '管理员登录系统并检查竞赛评审结果。', '127.0.0.1', '2026-04-02 09:00:00'),
  (2, 'CREATE_COMPETITION', '1000000002', 'competition:101', '院系管理员创建“2026年校级全栈协同开发赛”。', '127.0.0.1', '2026-03-18 10:00:00');

SET FOREIGN_KEY_CHECKS = 1;

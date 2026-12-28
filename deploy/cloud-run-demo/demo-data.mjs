// In-memory demo dataset derived from src/main/resources/sql/data.sql
// No passwords, API keys, or database credentials are stored here.

function makeAvatar(label, bg = '#5856e9') {
  const text = String(label || 'SC').slice(0, 2)
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="72" height="72" viewBox="0 0 72 72"><rect width="72" height="72" rx="36" fill="${bg}"/><text x="50%" y="53%" dominant-baseline="middle" text-anchor="middle" fill="#ffffff" font-family="system-ui,sans-serif" font-size="24" font-weight="700">${text}</text></svg>`
  return `data:image/svg+xml;utf8,${encodeURIComponent(svg)}`
}

export function createInitialDemoState() {
  const departments = [
    { id: 1, name: '计算机学院', code: 'CS', college: '计算机学院', description: '负责计算机科学、软件工程与人工智能方向' },
    { id: 2, name: '信息工程学院', code: 'IE', college: '信息工程学院', description: '负责电子信息、通信与物联网方向' },
    { id: 3, name: '创新创业中心', code: 'IEC', college: '创新创业中心', description: '负责创新创业类竞赛与项目管理' }
  ]

  const domains = [
    { id: 1, code: 'AI_LLM_APPLICATION', name: '智能应用', nameZh: '智能应用', nameEn: 'AI Applications', type: 'DOMAIN', description: '覆盖机器学习、生成式 AI 与智能体开发方向', sortOrder: 10 },
    { id: 2, code: 'FULLSTACK_ENGINEERING', name: '软件开发', nameZh: '软件开发', nameEn: 'Software Development', type: 'DOMAIN', description: '覆盖后端架构、前端工程与系统协同方向', sortOrder: 20 },
    { id: 11, code: 'CREATIVE_PRODUCT_OPERATIONS', name: '创意运营', nameZh: '创意运营', nameEn: 'Creative Operations', type: 'DOMAIN', description: '融合视觉设计、产品策划、品牌传播与增长运营', sortOrder: 30 },
    { id: 12, code: 'BUSINESS_FINANCE_ANALYTICS', name: '商务分析', nameZh: '商务分析', nameEn: 'Business Analytics', type: 'DOMAIN', description: '覆盖财务、商业分析、市场研究与经营决策', sortOrder: 40 },
    { id: 13, code: 'EDUCATION_COMMUNICATION', name: '教育传播', nameZh: '教育传播', nameEn: 'Education Communication', type: 'DOMAIN', description: '覆盖课程设计、教学评估、学术写作与知识传播', sortOrder: 50 },
    { id: 14, code: 'LANGUAGE_CULTURE_MEDIA', name: '文化创意', nameZh: '文化创意', nameEn: 'Cultural Creativity', type: 'DOMAIN', description: '覆盖语言表达、内容创作、文化传播与新媒体策划', sortOrder: 60 },
    { id: 15, code: 'PUBLIC_GOVERNANCE_SERVICE', name: '公共服务', nameZh: '公共服务', nameEn: 'Public Service', type: 'DOMAIN', description: '覆盖社会调研、公共政策、社区治理与公益项目', sortOrder: 70 },
    { id: 16, code: 'BIO_MEDICAL_HEALTH', name: '医健服务', nameZh: '医健服务', nameEn: 'Health Services', type: 'DOMAIN', description: '覆盖健康管理、生物数据、康复服务与公共卫生', sortOrder: 80 }
  ]

  const capabilities = [
    { id: 3, code: 'MACHINE_LEARNING', name: '机器学习', nameZh: '机器学习', nameEn: 'Machine Learning', type: 'CAPABILITY', description: '模型训练与推理', sortOrder: 100 },
    { id: 4, code: 'VUE3', name: 'Vue3', nameZh: 'Vue3', nameEn: 'Vue3', type: 'CAPABILITY', description: '现代前端开发', sortOrder: 110 },
    { id: 5, code: 'SPRING_BOOT', name: 'Spring Boot', nameZh: 'Spring Boot', nameEn: 'Spring Boot', type: 'CAPABILITY', description: 'Java 后端开发', sortOrder: 120 },
    { id: 6, code: 'MYSQL', name: 'MySQL', nameZh: 'MySQL', nameEn: 'MySQL', type: 'CAPABILITY', description: '关系数据库设计', sortOrder: 130 },
    { id: 7, code: 'UI_DESIGN', name: 'UI设计', nameZh: 'UI设计', nameEn: 'UI Design', type: 'CAPABILITY', description: '界面与交互设计', sortOrder: 140 },
    { id: 8, code: 'PROJECT_MANAGEMENT', name: '项目管理', nameZh: '项目管理', nameEn: 'Project Management', type: 'CAPABILITY', description: '团队协作与项目推进', sortOrder: 150 },
    { id: 9, code: 'PYTHON', name: 'Python', nameZh: 'Python', nameEn: 'Python', type: 'CAPABILITY', description: '数据处理与脚本开发', sortOrder: 160 },
    { id: 10, code: 'DATA_ANALYSIS', name: '数据分析', nameZh: '数据分析', nameEn: 'Data Analysis', type: 'CAPABILITY', description: '数据建模与分析', sortOrder: 170 },
    { id: 101, code: 'USER_RESEARCH', name: '用户研究', nameZh: '用户研究', nameEn: 'User Research', type: 'CAPABILITY', description: '需求洞察与用户访谈', sortOrder: 300 },
    { id: 102, code: 'SERVICE_DESIGN', name: '服务设计', nameZh: '服务设计', nameEn: 'Service Design', type: 'CAPABILITY', description: '服务流程与体验设计', sortOrder: 310 },
    { id: 103, code: 'PRODUCT_PLANNING', name: '产品策划', nameZh: '产品策划', nameEn: 'Product Planning', type: 'CAPABILITY', description: '产品方案与需求规划', sortOrder: 320 },
    { id: 111, code: 'FINANCIAL_ANALYSIS', name: '财务分析', nameZh: '财务分析', nameEn: 'Financial Analysis', type: 'CAPABILITY', description: '财务测算与经营分析', sortOrder: 350 },
    { id: 112, code: 'BUSINESS_PLAN', name: '商业计划书', nameZh: '商业计划书', nameEn: 'Business Plan', type: 'CAPABILITY', description: '商业模式与计划书撰写', sortOrder: 360 },
    { id: 131, code: 'COPYWRITING', name: '文案策划', nameZh: '文案策划', nameEn: 'Copywriting', type: 'CAPABILITY', description: '内容选题与传播文案', sortOrder: 450 },
    { id: 132, code: 'NEW_MEDIA_CONTENT', name: '新媒体创作', nameZh: '新媒体创作', nameEn: 'New Media Content', type: 'CAPABILITY', description: '短视频、图文与新媒体内容运营', sortOrder: 460 }
  ]

  const domainCapabilityLinks = {
    1: [3, 9, 10],
    2: [4, 5, 6, 7, 8],
    11: [101, 102, 103],
    12: [111, 112],
    14: [131, 132]
  }

  const users = [
    {
      uid: '1000000001',
      email: 'admin@scms.demo',
      phone: '13800000001',
      nickname: '系统管理员',
      realName: '管理员',
      avatar: makeAvatar('管', '#7c3aed'),
      roles: ['ROLE_ADMIN'],
      status: 1,
      departmentId: 3,
      college: '创新创业中心',
      major: '信息管理',
      title: '系统管理员',
      grade: null,
      introduction: '负责系统治理与全局配置。',
      lastLoginTime: '2026-04-02T09:00:00',
      createTime: '2026-01-01T08:00:00',
      selectedCapabilityIds: [],
      reviewDomainIds: [],
      xpMap: {},
      verifiedIds: [],
      endorsements: {},
      awardsHistory: []
    },
    {
      uid: '1000000002',
      email: 'deptadmin@scms.demo',
      phone: '13800000002',
      nickname: '院系管理员',
      realName: '院系管理员',
      avatar: makeAvatar('院', '#6d28d9'),
      roles: ['ROLE_DEPT_ADMIN'],
      status: 1,
      departmentId: 1,
      college: '计算机学院',
      major: '软件工程',
      title: '院系管理员',
      grade: null,
      introduction: '负责院系竞赛组织与审核。',
      lastLoginTime: '2026-04-02T09:10:00',
      createTime: '2026-01-01T08:00:00',
      selectedCapabilityIds: [],
      reviewDomainIds: [],
      xpMap: {},
      verifiedIds: [],
      endorsements: {},
      awardsHistory: []
    },
    {
      uid: '2000000001',
      email: 'teacher1@scms.demo',
      phone: '13800000003',
      nickname: '李老师',
      realName: '李明',
      avatar: makeAvatar('李', '#4f46e5'),
      roles: ['ROLE_TEACHER'],
      status: 1,
      departmentId: 1,
      college: '计算机学院',
      major: '软件工程',
      title: '副教授',
      grade: null,
      introduction: '长期指导软件类竞赛与项目实践。',
      lastLoginTime: '2026-04-02T09:20:00',
      createTime: '2026-01-01T08:00:00',
      selectedCapabilityIds: [5, 6, 8],
      reviewDomainIds: [2],
      xpMap: { 5: 420, 6: 320, 8: 380 },
      verifiedIds: [5],
      endorsements: { 'Spring Boot': 4 },
      awardsHistory: ['2025年校级AI创新应用竞赛 - 优秀指导教师', '2026年校级数字媒体创意设计赛 - 优秀指导教师']
    },
    {
      uid: '2000000002',
      email: 'teacher2@scms.demo',
      phone: '13800000004',
      nickname: '王老师',
      realName: '王颖',
      avatar: makeAvatar('王', '#4338ca'),
      roles: ['ROLE_TEACHER'],
      status: 1,
      departmentId: 1,
      college: '计算机学院',
      major: '人工智能',
      title: '教授',
      grade: null,
      introduction: '专注机器学习与数据分析教学。',
      lastLoginTime: '2026-04-02T09:25:00',
      createTime: '2026-01-01T08:00:00',
      selectedCapabilityIds: [3, 9, 10],
      reviewDomainIds: [1],
      xpMap: { 3: 500, 9: 450, 10: 420 },
      verifiedIds: [3],
      endorsements: { '机器学习': 5 },
      awardsHistory: ['2026年校级数据智能治理挑战赛 - 优秀指导教师']
    },
    {
      uid: '3000000001',
      email: 'expert1@scms.demo',
      phone: '13800000005',
      nickname: '张专家',
      realName: '张伟',
      avatar: makeAvatar('张', '#0f766e'),
      roles: ['ROLE_EXPERT'],
      status: 1,
      departmentId: 3,
      college: '创新创业中心',
      major: '数据科学',
      title: '校外专家',
      grade: null,
      introduction: '外聘评审专家，擅长大模型应用。',
      lastLoginTime: '2026-04-02T09:30:00',
      createTime: '2026-01-01T08:00:00',
      selectedCapabilityIds: [3, 10],
      reviewDomainIds: [1],
      xpMap: { 3: 520, 10: 460 },
      verifiedIds: [10],
      endorsements: { '数据分析': 3 },
      awardsHistory: []
    },
    {
      uid: '2024013001',
      email: 'stu1@scms.demo',
      phone: '13800000011',
      nickname: '何强',
      realName: '何强',
      avatar: makeAvatar('何', '#0284c7'),
      roles: ['ROLE_STUDENT'],
      status: 1,
      departmentId: 1,
      college: '计算机学院',
      major: '软件工程',
      title: '本科生',
      grade: '2024级',
      introduction: '后端开发负责人，擅长 Spring Boot 与数据库设计。',
      lastLoginTime: '2026-04-02T10:00:00',
      createTime: '2026-01-05T08:00:00',
      selectedCapabilityIds: [5, 6],
      reviewDomainIds: [],
      xpMap: { 5: 220, 6: 180 },
      verifiedIds: [5],
      endorsements: { 'Spring Boot': 2 },
      awardsHistory: ['2025年校级AI创新应用竞赛 - 一等奖']
    },
    {
      uid: '2024013002',
      email: 'stu2@scms.demo',
      phone: '13800000012',
      nickname: '梁秀英',
      realName: '梁秀英',
      avatar: makeAvatar('梁', '#0ea5e9'),
      roles: ['ROLE_STUDENT'],
      status: 1,
      departmentId: 1,
      college: '计算机学院',
      major: '计算机科学与技术',
      title: '本科生',
      grade: '2024级',
      introduction: '负责前端与产品实现，善于协作。',
      lastLoginTime: '2026-04-02T10:05:00',
      createTime: '2026-01-05T08:00:00',
      selectedCapabilityIds: [4, 7],
      reviewDomainIds: [],
      xpMap: { 4: 210, 7: 120 },
      verifiedIds: [],
      endorsements: { 'Vue3': 1 },
      awardsHistory: ['2025年校级AI创新应用竞赛 - 一等奖']
    },
    {
      uid: '2024013003',
      email: 'stu3@scms.demo',
      phone: '13800000013',
      nickname: 'Beatrice',
      realName: 'Beatrice',
      avatar: makeAvatar('Be', '#2563eb'),
      roles: ['ROLE_STUDENT'],
      status: 1,
      departmentId: 1,
      college: '计算机学院',
      major: '人工智能',
      title: '本科生',
      grade: '2024级',
      introduction: '擅长数据建模与算法实验。',
      lastLoginTime: '2026-04-02T10:10:00',
      createTime: '2026-01-05T08:00:00',
      selectedCapabilityIds: [3, 10],
      reviewDomainIds: [],
      xpMap: { 3: 240, 10: 200 },
      verifiedIds: [3, 10],
      endorsements: { '机器学习': 2 },
      awardsHistory: ['2025年校级AI创新应用竞赛 - 二等奖']
    },
    {
      uid: '2024013004',
      email: 'stu4@scms.demo',
      phone: '13800000014',
      nickname: '陈思远',
      realName: '陈思远',
      avatar: makeAvatar('陈', '#0891b2'),
      roles: ['ROLE_STUDENT'],
      status: 1,
      departmentId: 2,
      college: '信息工程学院',
      major: '数字媒体技术',
      title: '本科生',
      grade: '2024级',
      introduction: '关注 UI 与产品体验设计。',
      lastLoginTime: '2026-04-02T10:15:00',
      createTime: '2026-01-05T08:00:00',
      selectedCapabilityIds: [7, 8],
      reviewDomainIds: [],
      xpMap: { 7: 160, 8: 120 },
      verifiedIds: [],
      endorsements: { 'UI设计': 1 },
      awardsHistory: []
    },
    {
      uid: '2024013101',
      email: 'stu101@scms.demo',
      phone: '13800000021',
      nickname: '林川',
      realName: '林川',
      avatar: makeAvatar('林', '#059669'),
      roles: ['ROLE_STUDENT'],
      status: 1,
      departmentId: 1,
      college: '计算机学院',
      major: '软件工程',
      title: '本科生',
      grade: '2024级',
      introduction: '熟悉前后端协同开发，擅长交付推进。',
      lastLoginTime: '2026-04-12T10:00:00',
      createTime: '2026-01-06T08:00:00',
      selectedCapabilityIds: [4, 8],
      reviewDomainIds: [],
      xpMap: { 4: 180, 8: 150 },
      verifiedIds: [],
      endorsements: {},
      awardsHistory: ['2026年校级数据智能治理挑战赛 - 二等奖']
    },
    {
      uid: '2024013103',
      email: 'stu103@scms.demo',
      phone: '13800000023',
      nickname: '周明哲',
      realName: '周明哲',
      avatar: makeAvatar('周', '#10b981'),
      roles: ['ROLE_STUDENT'],
      status: 1,
      departmentId: 1,
      college: '计算机学院',
      major: '数据科学与大数据技术',
      title: '本科生',
      grade: '2024级',
      introduction: '负责数据建模、指标设计与实验分析。',
      lastLoginTime: '2026-04-12T10:10:00',
      createTime: '2026-01-06T08:00:00',
      selectedCapabilityIds: [3, 10],
      reviewDomainIds: [],
      xpMap: { 3: 240, 10: 220 },
      verifiedIds: [3, 10],
      endorsements: { '数据分析': 2 },
      awardsHistory: ['2026年校级数据智能治理挑战赛 - 一等奖']
    },
    {
      uid: '2024013106',
      email: 'stu106@scms.demo',
      phone: '13800000026',
      nickname: '沈一帆',
      realName: '沈一帆',
      avatar: makeAvatar('沈', '#d97706'),
      roles: ['ROLE_STUDENT'],
      status: 1,
      departmentId: 2,
      college: '信息工程学院',
      major: '数字媒体技术',
      title: '本科生',
      grade: '2023级',
      introduction: '聚焦交互体验、可视化与产品呈现。',
      lastLoginTime: '2026-04-12T10:25:00',
      createTime: '2026-01-06T08:00:00',
      selectedCapabilityIds: [7, 8],
      reviewDomainIds: [],
      xpMap: { 7: 210, 8: 200 },
      verifiedIds: [7],
      endorsements: {},
      awardsHistory: ['2026年校级数字媒体创意设计赛 - 一等奖']
    },
    {
      uid: '2024013108',
      email: 'stu108@scms.demo',
      phone: '13800000028',
      nickname: '韩知夏',
      realName: '韩知夏',
      avatar: makeAvatar('韩', '#ea580c'),
      roles: ['ROLE_STUDENT'],
      status: 1,
      departmentId: 1,
      college: '计算机学院',
      major: '计算机科学与技术',
      title: '本科生',
      grade: '2024级',
      introduction: '兼顾前端实现与后端联调，交付效率高。',
      lastLoginTime: '2026-04-12T10:35:00',
      createTime: '2026-01-06T08:00:00',
      selectedCapabilityIds: [4, 5],
      reviewDomainIds: [],
      xpMap: { 4: 200, 5: 190 },
      verifiedIds: [],
      endorsements: {},
      awardsHistory: ['2026年校级数据智能治理挑战赛 - 三等奖']
    }
  ]

  const competitions = [
    {
      id: 101,
      title: '2026年校级全栈协同开发赛',
      coverUrl: 'https://picsum.photos/seed/comp101/900/420',
      coverImage: 'https://picsum.photos/seed/comp101/900/420',
      type: '学科竞赛',
      level: '校级',
      hostUnit: '信息工程学院竞赛委员会',
      description: '面向前后端协作、产品实现与团队项目管理的综合开发竞赛。',
      rules: '允许在报名期自由组队并发布招募需求，最终提交可运行系统与技术文档。',
      status: 'REGISTRATION',
      createdBy: '1000000002',
      departmentId: 2,
      departmentName: '信息工程学院',
      regStartTime: '2026-03-20T08:00:00',
      regEndTime: '2027-04-20T23:59:59',
      compStartTime: '2027-04-25T08:00:00',
      compEndTime: '2027-05-10T23:59:59',
      reviewStartTime: '2027-05-11T08:00:00',
      reviewEndTime: '2027-05-20T23:59:59',
      conclusionTime: '2027-05-25T23:59:59',
      createTime: '2026-03-18T10:00:00',
      maxParticipants: 6,
      minTeamMembers: 2,
      scoringParams: [
        { name: '技术实现', weight: 0.45, description: '关注前后端实现质量' },
        { name: '协作效率', weight: 0.25, description: '关注项目管理与团队协作' },
        { name: '用户体验', weight: 0.30, description: '关注产品体验与设计' }
      ],
      awardParams: [
        { name: '最佳协作奖', count: 1, description: '团队协作表现最佳' },
        { name: '最佳产品奖', count: 1, description: '用户体验与产品完整度最佳' }
      ],
      tags: ['软件开发', 'UI设计', '项目管理'],
      expertTags: ['软件开发', 'UI设计', '项目管理'],
      domainIds: [2]
    },
    {
      id: 100,
      title: '2025年校级AI创新应用竞赛',
      coverUrl: 'https://picsum.photos/seed/comp100/900/420',
      coverImage: 'https://picsum.photos/seed/comp100/900/420',
      type: '学科竞赛',
      level: '校级',
      hostUnit: '计算机学院竞赛委员会',
      description: '聚焦大模型、智能应用与行业场景落地的综合性竞赛。',
      rules: '提交原创作品，按模板进行多维度利益冲突回避评审。',
      status: 'RESULT_ANNOUNCED',
      createdBy: '1000000001',
      departmentId: 1,
      departmentName: '计算机学院',
      regStartTime: '2026-01-10T08:00:00',
      regEndTime: '2026-02-10T23:59:59',
      compStartTime: '2026-02-15T08:00:00',
      compEndTime: '2026-03-01T23:59:59',
      reviewStartTime: '2026-03-02T08:00:00',
      reviewEndTime: '2026-03-12T23:59:59',
      conclusionTime: '2026-03-18T23:59:59',
      createTime: '2026-01-05T10:00:00',
      maxParticipants: 5,
      minTeamMembers: 1,
      scoringParams: [
        { name: '创新性', weight: 0.40, description: '关注方案新颖程度' },
        { name: '完整性', weight: 0.30, description: '关注系统实现与文档完备度' },
        { name: '实用性', weight: 0.30, description: '关注真实场景可落地性' }
      ],
      awardParams: [
        { name: '一等奖', count: 1, description: '综合评分最高队伍' },
        { name: '二等奖', count: 1, description: '综合评分第二名队伍' }
      ],
      tags: ['智能应用', '软件开发'],
      expertTags: ['智能应用', '软件开发'],
      domainIds: [1]
    },
    {
      id: 102,
      title: '2026年校级数据智能治理挑战赛',
      coverUrl: 'https://picsum.photos/seed/comp102/900/420',
      coverImage: 'https://picsum.photos/seed/comp102/900/420',
      type: '学科竞赛',
      level: '校级',
      hostUnit: '计算机学院竞赛委员会',
      description: '聚焦数据产品、智能治理与业务分析协同落地的综合挑战赛。',
      rules: '要求围绕真实场景完成作品设计、系统实现与治理复盘。',
      status: 'REVIEWING',
      createdBy: '1000000001',
      departmentId: 1,
      departmentName: '计算机学院',
      regStartTime: '2026-02-18T08:00:00',
      regEndTime: '2026-03-15T23:59:59',
      compStartTime: '2026-03-20T08:00:00',
      compEndTime: '2026-04-08T23:59:59',
      reviewStartTime: '2026-04-10T08:00:00',
      reviewEndTime: '2027-04-24T23:59:59',
      conclusionTime: '2027-04-30T23:59:59',
      createTime: '2026-02-10T10:00:00',
      maxParticipants: 5,
      minTeamMembers: 2,
      scoringParams: [
        { name: '数据治理深度', weight: 0.35, description: '关注指标体系、治理策略与数据可信度' },
        { name: '智能应用效果', weight: 0.35, description: '关注模型应用与业务价值' },
        { name: '协作与落地', weight: 0.30, description: '关注方案可执行性与团队协同' }
      ],
      awardParams: [
        { name: '一等奖', count: 1, description: '综合得分最高队伍' },
        { name: '二等奖', count: 1, description: '治理方案与交付表现突出' },
        { name: '三等奖', count: 1, description: '整体表现稳健' }
      ],
      tags: ['智能应用', '软件开发', '数据分析'],
      expertTags: ['智能应用', '软件开发', '数据分析'],
      domainIds: [1, 12]
    },
    {
      id: 103,
      title: '2026年校级数字媒体创意设计赛',
      coverUrl: 'https://picsum.photos/seed/comp103/900/420',
      coverImage: 'https://picsum.photos/seed/comp103/900/420',
      type: '创意实践',
      level: '校级',
      hostUnit: '创新创业中心',
      description: '围绕数字内容、交互叙事与可视化表达进行产品化创意设计。',
      rules: '强调跨专业协作、完整表达与交付质量。',
      status: 'ENDED',
      createdBy: '1000000002',
      departmentId: 3,
      departmentName: '创新创业中心',
      regStartTime: '2026-03-01T08:00:00',
      regEndTime: '2026-03-28T23:59:59',
      compStartTime: '2026-04-02T08:00:00',
      compEndTime: '2026-04-20T23:59:59',
      reviewStartTime: '2026-04-22T08:00:00',
      reviewEndTime: '2026-05-06T23:59:59',
      conclusionTime: '2026-05-12T23:59:59',
      createTime: '2026-02-20T10:00:00',
      maxParticipants: 6,
      minTeamMembers: 2,
      scoringParams: [
        { name: '创意表达', weight: 0.35, description: '关注创意完整度与叙事表达' },
        { name: '视觉实现', weight: 0.35, description: '关注视觉语言与交互落地' },
        { name: '用户体验', weight: 0.30, description: '关注产品可用性与体验一致性' }
      ],
      awardParams: [
        { name: '一等奖', count: 1, description: '创意与落地表现最佳' },
        { name: '二等奖', count: 1, description: '作品完成度与表达质量突出' },
        { name: '三等奖', count: 1, description: '交互与视觉呈现表现良好' }
      ],
      tags: ['UI设计', '项目管理'],
      expertTags: ['UI设计', '项目管理'],
      domainIds: [11, 14]
    }
  ]

  const teams = [
    {
      id: 500,
      competitionId: 100,
      name: '智创先锋队',
      slogan: '让智能应用真正解决问题',
      status: 'ENDED',
      award: '一等奖',
      score: 93.5,
      isRecruiting: false,
      chatGroupId: 1,
      members: [
        { uid: '2024013001', role: 'CAPTAIN' },
        { uid: '2024013002', role: 'MEMBER' },
        { uid: '2000000001', role: 'ADVISOR' }
      ]
    },
    {
      id: 501,
      competitionId: 100,
      name: '数智探索队',
      slogan: '用数据驱动决策，用算法创造价值',
      status: 'ENDED',
      award: '二等奖',
      score: 88.0,
      isRecruiting: false,
      chatGroupId: null,
      members: [
        { uid: '2024013003', role: 'CAPTAIN' },
        { uid: '2000000002', role: 'ADVISOR' }
      ]
    },
    {
      id: 510,
      competitionId: 101,
      name: '云帆协作队',
      slogan: '全栈协作，快速交付',
      status: 'GATHERING',
      award: null,
      score: null,
      isRecruiting: true,
      chatGroupId: 2,
      members: [
        { uid: '2024013004', role: 'CAPTAIN' },
        { uid: '2000000001', role: 'ADVISOR' }
      ]
    },
    {
      id: 511,
      competitionId: 101,
      name: '星河架构组',
      slogan: '稳健后端与流畅前端协同交付',
      status: 'GATHERING',
      award: null,
      score: null,
      isRecruiting: true,
      chatGroupId: null,
      members: [
        { uid: '2024013001', role: 'CAPTAIN' },
        { uid: '2024013003', role: 'MEMBER' }
      ]
    },
    {
      id: 520,
      competitionId: 102,
      name: '数策远航队',
      slogan: '让治理指标真正服务业务决策',
      status: 'SUBMITTED',
      award: '二等奖',
      score: 89.0,
      isRecruiting: false,
      chatGroupId: null,
      members: [
        { uid: '2024013101', role: 'CAPTAIN' },
        { uid: '2024013108', role: 'MEMBER' },
        { uid: '2000000001', role: 'ADVISOR' }
      ]
    },
    {
      id: 521,
      competitionId: 102,
      name: '星火智算队',
      slogan: '用智能分析发现真正的问题',
      status: 'SUBMITTED',
      award: '一等奖',
      score: 95.0,
      isRecruiting: false,
      chatGroupId: null,
      members: [
        { uid: '2024013103', role: 'CAPTAIN' },
        { uid: '2024013106', role: 'MEMBER' },
        { uid: '2000000002', role: 'ADVISOR' }
      ]
    }
  ]

  const recruitments = [
    {
      id: 1,
      teamId: 510,
      requirementDesc: '招募熟悉 Spring Boot 与 Vue3 的同学，负责协同开发与接口联调。',
      requiredCapabilityIds: [4, 5, 8],
      status: 1,
      createTime: '2026-04-01T20:00:00'
    },
    {
      id: 2,
      teamId: 511,
      requirementDesc: '寻找擅长 Vue3 前端交互与 UI 设计的同学，一起冲刺全栈协同开发赛！',
      requiredCapabilityIds: [4, 7, 8],
      status: 1,
      createTime: '2026-04-02T14:20:00'
    }
  ]

  const teamApplications = [
    {
      id: 1,
      teamId: 510,
      userUid: '2024013002',
      status: 'PENDING',
      message: '我有 Vue3 和协作开发经验，希望加入一起做产品。',
      createTime: '2026-04-01T19:30:00'
    },
    {
      id: 2,
      teamId: 511,
      userUid: '2024013106',
      status: 'PENDING',
      message: '擅长 UI 设计与可视化组件封装，希望加入星河架构组。',
      createTime: '2026-04-02T16:10:00'
    }
  ]

  const reservations = [
    { userId: '2024013001', competitionId: 101 },
    { userId: '2024013004', competitionId: 101 },
    { userId: '2024013002', competitionId: 100 }
  ]

  const works = [
    {
      id: 1000,
      teamId: 500,
      competitionId: 100,
      title: '基于大模型的竞赛助手平台',
      description: '面向竞赛报名、问答与推荐场景的智能辅助系统，集成规则问答与标签自动归类。',
      fileUrl: '/files/work/ai-assistant-final.zip',
      status: 'REVIEWED',
      score: 93.5,
      feedback: '整体实现完整，创新点鲜明，智能辅助能力具有较强场景价值。',
      versions: [
        { id: 1, versionNumber: 1, fileUrl: '/files/work/ai-assistant-v1.zip', submitTime: '2026-02-20T20:00:00', isFinal: false, remark: '初版提交' },
        { id: 2, versionNumber: 2, fileUrl: '/files/work/ai-assistant-final.zip', submitTime: '2026-02-28T21:30:00', isFinal: true, remark: '终版提交' }
      ]
    },
    {
      id: 1001,
      teamId: 501,
      competitionId: 100,
      title: '数据驱动的训练营管理平台',
      description: '聚焦过程跟踪、数据看板与团队协作的管理系统。',
      fileUrl: '/files/work/data-camp-final.zip',
      status: 'REVIEWED',
      score: 88.0,
      feedback: '数据看板设计合理，建议继续优化交互细节。',
      versions: [
        { id: 3, versionNumber: 1, fileUrl: '/files/work/data-camp-final.zip', submitTime: '2026-02-26T18:00:00', isFinal: true, remark: '终版提交' }
      ]
    },
    {
      id: 1002,
      teamId: 520,
      competitionId: 102,
      title: '面向竞赛运营的数据治理驾驶舱',
      description: '提供指标梳理、异常发现与治理闭环跟踪能力。',
      fileUrl: '/files/work/data-governance-dash.zip',
      status: 'SUBMITTED',
      score: 89.0,
      feedback: '治理视角完整，建议继续加强异常归因闭环。',
      versions: [
        { id: 4, versionNumber: 1, fileUrl: '/files/work/data-governance-dash.zip', submitTime: '2026-04-06T20:00:00', isFinal: true, remark: '终版提交' }
      ]
    },
    {
      id: 1003,
      teamId: 521,
      competitionId: 102,
      title: '数据智能治理中台',
      description: '面向业务场景整合分析、告警与运营洞察的智能平台。',
      fileUrl: '/files/work/data-governance-hub.zip',
      status: 'SUBMITTED',
      score: 95.0,
      feedback: '数据分析能力突出，治理闭环与业务结合度高。',
      versions: [
        { id: 5, versionNumber: 1, fileUrl: '/files/work/data-governance-hub.zip', submitTime: '2026-04-07T21:00:00', isFinal: true, remark: '终版提交' }
      ]
    }
  ]

  const reviewTemplates = {
    100: {
      id: 1,
      competitionId: 100,
      title: 'AI创新应用标准评审模板',
      criteria: [
        { key: '创新性', label: '创新性', maxScore: 100, weight: 40, type: 'SCORE' },
        { key: '完整性', label: '完整性', maxScore: 100, weight: 30, type: 'SCORE' },
        { key: '实用性', label: '实用性', maxScore: 100, weight: 30, type: 'SCORE' }
      ]
    },
    101: {
      id: 2,
      competitionId: 101,
      title: '全栈协同开发评审模板',
      criteria: [
        { key: '技术实现', label: '技术实现', maxScore: 100, weight: 45, type: 'SCORE' },
        { key: '协作效率', label: '协作效率', maxScore: 100, weight: 25, type: 'SCORE' },
        { key: '用户体验', label: '用户体验', maxScore: 100, weight: 30, type: 'SCORE' }
      ]
    },
    102: {
      id: 3,
      competitionId: 102,
      title: '数据智能治理标准评审模板',
      criteria: [
        { key: '数据治理深度', label: '数据治理深度', maxScore: 100, weight: 35, type: 'SCORE' },
        { key: '智能分析能力', label: '智能分析能力', maxScore: 100, weight: 35, type: 'SCORE' },
        { key: '业务落地性', label: '业务落地性', maxScore: 100, weight: 30, type: 'SCORE' }
      ]
    }
  }

  const reviews = [
    {
      id: 1,
      workId: 1000,
      judgeId: '2000000001',
      judgeNickname: '李明',
      score: 92.0,
      comment: '整体实现完整，接口设计规范，作品完成度高。',
      scores: { '创新性': 90, '完整性': 93, '实用性': 93 },
      values: {}
    },
    {
      id: 2,
      workId: 1000,
      judgeId: '3000000001',
      judgeNickname: '张伟',
      score: 95.0,
      comment: '创新点鲜明，智能辅助能力具有较强场景价值。',
      scores: { '创新性': 96, '完整性': 94, '实用性': 95 },
      values: {}
    },
    {
      id: 3,
      workId: 1001,
      judgeId: '2000000002',
      judgeNickname: '王颖',
      score: 88.0,
      comment: '数据看板设计合理，建议继续优化交互细节。',
      scores: { '创新性': 86, '完整性': 89, '实用性': 89 },
      values: {}
    }
  ]

  const appeals = [
    {
      id: 1,
      workId: 1000,
      workTitle: '基于大模型的竞赛助手平台',
      studentId: '2024013001',
      studentName: '何强',
      reason: '希望复核“创新性”评分细项，补充说明材料已上传。',
      fileUrl: '/files/appeal/appeal-1000.pdf',
      status: 'PROCESSING',
      adminFeedback: '已受理，正在安排二次核查。',
      arbitratorId: '2000000002',
      arbitratorName: '王颖',
      createTime: '2026-03-08T13:00:00'
    }
  ]

  const notifications = [
    {
      id: 1,
      userId: '2024013001',
      type: 'REVIEW',
      title: '作品评审完成',
      content: '您的作品《基于大模型的竞赛助手平台》已完成评审，当前平均分为 93.5。',
      read: false,
      targetId: 1000,
      createTime: '2026-03-06T10:10:00'
    },
    {
      id: 2,
      userId: '2024013001',
      type: 'TEAM_APPLICATION',
      title: '新的入队申请',
      content: '沈一帆申请加入星河架构组，请前往队伍管理审核。',
      read: false,
      targetId: 511,
      createTime: '2026-04-02T16:15:00'
    },
    {
      id: 3,
      userId: '2024013004',
      type: 'TEAM_APPLICATION',
      title: '新的招募申请',
      content: '学生梁秀英申请加入云帆协作队。',
      read: false,
      targetId: 510,
      createTime: '2026-04-01T19:35:00'
    },
    {
      id: 4,
      userId: '2000000001',
      type: 'SYSTEM',
      title: '竞赛评审提醒',
      content: '《2026年校级数据智能治理挑战赛》已进入评审阶段，请前往评审中心查看待评作品。',
      read: false,
      targetId: 102,
      createTime: '2026-04-10T09:00:00'
    },
    {
      id: 5,
      userId: '3000000001',
      type: 'SYSTEM',
      title: '专家评审邀请',
      content: '系统根据您的“智能应用”领域标签匹配了《2026年校级数据智能治理挑战赛》。',
      read: false,
      targetId: 102,
      createTime: '2026-04-10T09:05:00'
    }
  ]

  const friendships = [
    { id: 1, requesterId: '2024013001', addresseeId: '2024013002', status: 'ACCEPTED', message: '竞赛搭子，继续合作。', createTime: '2026-03-15T12:00:00' },
    { id: 2, requesterId: '2024013001', addresseeId: '2024013003', status: 'ACCEPTED', message: '一起参加全栈开发赛！', createTime: '2026-03-22T14:00:00' },
    { id: 3, requesterId: '2024013004', addresseeId: '2024013001', status: 'PENDING', message: '想邀请你交流后端架构方案。', createTime: '2026-04-01T13:00:00' }
  ]

  const chatGroups = [
    {
      id: 1,
      name: '智创先锋队群聊',
      avatar: makeAvatar('智创', '#f59e0b'),
      creatorId: '2000000001',
      teamId: 500,
      members: ['2000000001', '2024013001', '2024013002'],
      reminders: { compStart: '24', compEnd: '3' }
    },
    {
      id: 2,
      name: '云帆协作队群聊',
      avatar: makeAvatar('云帆', '#d97706'),
      creatorId: '2024013004',
      teamId: 510,
      members: ['2024013004', '2000000001', '2024013001'],
      reminders: { regEnd: '24' }
    }
  ]

  const chatMessages = [
    { id: 1, senderId: '2000000001', receiverId: null, groupId: 1, content: '欢迎大家参加 AI 创新应用竞赛，作品评审已全部完成。', createTime: '2026-03-06T09:50:00', isRead: true, isRecalled: false, replyToId: null },
    { id: 2, senderId: '2024013001', receiverId: null, groupId: 1, content: '收到，感谢老师指导，我们会继续优化系统。', createTime: '2026-03-06T09:55:00', isRead: true, isRecalled: false, replyToId: 1 },
    { id: 3, senderId: '2024013004', receiverId: null, groupId: 2, content: '大家好，云帆协作队开始招募啦，欢迎有 Spring Boot 和 Vue3 经验的同学加入。', createTime: '2026-04-01T20:05:00', isRead: false, isRecalled: false, replyToId: null },
    { id: 4, senderId: '2024013002', receiverId: '2024013001', groupId: null, content: '何强，全栈协同开发赛的接口文档我整理好了，有空看下！', createTime: '2026-04-02T11:20:00', isRead: false, isRecalled: false, replyToId: null }
  ]

  return {
    departments,
    domains,
    capabilities,
    domainCapabilityLinks,
    users,
    competitions,
    teams,
    recruitments,
    teamApplications,
    reservations,
    works,
    reviewTemplates,
    reviews,
    appeals,
    notifications,
    friendships,
    chatGroups,
    chatMessages,
    nextId: 2000
  }
}

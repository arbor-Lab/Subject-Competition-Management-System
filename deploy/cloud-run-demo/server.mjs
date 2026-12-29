import http from 'node:http'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { createInitialDemoState } from './demo-data.mjs'

const __filename = fileURLToPath(import.meta.url)
const __dirname = path.dirname(__filename)
const PUBLIC_DIR = path.join(__dirname, 'public')
const PORT = Number(process.env.PORT) || 8080

let state = createInitialDemoState()
let automationResetCount = 0
let autoInjectSummary = null

const MIME_TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.mjs': 'application/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.gif': 'image/gif',
  '.webp': 'image/webp',
  '.ico': 'image/x-icon',
  '.woff': 'font/woff',
  '.woff2': 'font/woff2',
  '.ttf': 'font/ttf'
}

const nextId = () => ++state.nextId
const nowIso = () => new Date().toISOString().slice(0, 19)

function getTagLite(tag) {
  return { id: tag.id, code: tag.code, name: tag.name, type: tag.type }
}

function getCapById(id) {
  return state.capabilities.find((c) => c.id === Number(id))
}

function getDomainById(id) {
  return state.domains.find((d) => d.id === Number(id))
}

function getUserByUid(uid) {
  return state.users.find((u) => String(u.uid) === String(uid))
}

function getCurrentUser(req) {
  const auth = req.headers.authorization || ''
  const match = auth.match(/Bearer\s+demo-token-(.+)/i)
  if (match) {
    const found = getUserByUid(match[1].trim())
    if (found) return found
  }
  return getUserByUid('2024013001') || state.users[0]
}

function buildTagProfile(user) {
  const selectedIds = new Set((user.selectedCapabilityIds || []).map(Number))
  const selectedCapabilities = (user.selectedCapabilityIds || [])
    .map(getCapById)
    .filter(Boolean)
    .map(getTagLite)
  const reviewDomains = (user.reviewDomainIds || [])
    .map(getDomainById)
    .filter(Boolean)
    .map(getTagLite)
  const selectedFacts = selectedCapabilities.map((tag) => {
    const xp = Number(user.xpMap?.[tag.id] ?? 120)
    const level = xp >= 350 ? 3 : xp >= 160 ? 2 : 1
    const verified = (user.verifiedIds || []).includes(tag.id)
    return {
      tag,
      source: verified ? 'AWARD_GRANTED' : 'USER_SELECTED',
      selected: true,
      verified,
      xp,
      level,
      confidence: 1.0,
      endorsementCount: Number(user.endorsements?.[tag.name] || 0)
    }
  })

  const aiFacts = (user.aiSuggestedFacts || [])
    .map((entry) => {
      const cap = getCapById(entry.capabilityId)
      if (!cap) return null
      return {
        tag: getTagLite(cap),
        source: entry.source || 'AI_AUTO',
        selected: false,
        verified: false,
        xp: 0,
        level: 1,
        confidence: Number(entry.confidence ?? 0.8),
        endorsementCount: 0,
        evidenceType: entry.evidenceType || 'AI_AUTO_CLASSIFY',
        evidenceId: entry.domainCode || null,
        lastEvidenceTime: entry.lastEvidenceTime || null,
        demoRule: true
      }
    })
    .filter(Boolean)

  const aiRecommended = []
  const seenRecIds = new Set()
  for (const fact of aiFacts) {
    if (!selectedIds.has(fact.tag.id) && !seenRecIds.has(fact.tag.id)) {
      seenRecIds.add(fact.tag.id)
      aiRecommended.push(fact.tag)
    }
  }
  const fallbackRecommended = state.capabilities
    .filter((c) => !selectedIds.has(c.id) && !seenRecIds.has(c.id))
    .slice(0, Math.max(0, 3 - aiRecommended.length))
    .map(getTagLite)
  const recommendedCapabilities = [...aiRecommended, ...fallbackRecommended]

  return {
    selectedCapabilities,
    recommendedCapabilities,
    verifiedCapabilityIds: [...(user.verifiedIds || [])],
    facts: [...selectedFacts, ...aiFacts],
    reviewDomains
  }
}

const AUTO_APPLY_THRESHOLD = 0.75
const CONFIRM_THRESHOLD = 0.50

// Deterministic keyword hints mapped strictly onto ACTIVE catalog codes.
// Sandbox demo has no live LLM / DeepSeek credentials; never invents tags outside ACTIVE catalog.
const DEMO_CAPABILITY_KEYWORDS = {
  MACHINE_LEARNING: ['机器学习', '深度学习', '大模型', '智能体', '神经网络', '算法模型', 'machine learning', 'deep learning', 'llm', 'rag', 'pytorch', 'tensorflow', 'nlp', 'cv', 'agent', 'ai模型'],
  PYTHON: ['python', '脚本', '爬虫', 'pandas', 'numpy', 'fastapi', 'flask', 'django'],
  DATA_ANALYSIS: ['数据分析', '数据挖掘', '数据建模', '数据治理', '可视化', '统计分析', 'data analysis', 'analytics', 'bi', 'sql分析', '特征工程'],
  VUE3: ['vue3', 'vue', '前端', 'typescript', 'vite', 'element plus', 'element-plus', 'spa', '页面交互', 'tailwind'],
  SPRING_BOOT: ['spring boot', 'springboot', 'spring', 'java', '后端', '微服务', 'rest api', '接口开发', 'jpa', 'mybatis'],
  MYSQL: ['mysql', '数据库', '关系数据库', 'redis', '索引优化', 'sql', '表结构', '事务'],
  UI_DESIGN: ['ui设计', 'ui', 'ux', '界面设计', '交互设计', '视觉设计', '原型设计', 'figma', '设计规范'],
  PROJECT_MANAGEMENT: ['项目管理', '项目推进', '统筹', '排期', '敏捷', 'scrum', '团队管理', '需求管理', '队长'],
  USER_RESEARCH: ['用户研究', '用户访谈', '需求调研', '问卷', '用户画像', '可用性测试', 'user research'],
  SERVICE_DESIGN: ['服务设计', '体验设计', '服务流程', '触点设计', 'service design'],
  PRODUCT_PLANNING: ['产品策划', '产品规划', '产品方案', '产品经理', '需求文档', 'prd', '功能规划', 'product planning'],
  FINANCIAL_ANALYSIS: ['财务分析', '财务测算', '成本收益', '营收预测', '估值', '财报', 'financial analysis'],
  BUSINESS_PLAN: ['商业计划书', '商业模式', '路演', '盈利模式', '市场策略', '创业计划', 'business plan', 'bp'],
  COPYWRITING: ['文案策划', '文案', '内容选题', '推文', '品牌文案', '传播文案', 'copywriting'],
  NEW_MEDIA_CONTENT: ['新媒体创作', '新媒体', '短视频', '公众号', '小红书', '内容运营', '图文运营', '视频剪辑', 'new media']
}

const DEMO_DOMAIN_KEYWORDS = {
  AI_LLM_APPLICATION: ['智能应用', '人工智能', 'ai', '大模型', '智能体', '算法竞赛', '数据智能', '智能推荐'],
  FULLSTACK_ENGINEERING: ['软件开发', '全栈', '系统开发', 'web平台', '工程实践', '管理系统', '软件工程', '后端开发', '前端开发'],
  CREATIVE_PRODUCT_OPERATIONS: ['创意运营', '产品设计', '增长运营', '创意设计', '数字媒体', '用户体验'],
  BUSINESS_FINANCE_ANALYTICS: ['商务分析', '商业分析', '创新创业', '市场研究', '财务', '经营决策'],
  EDUCATION_COMMUNICATION: ['教育传播', '课程设计', '教学评估', '学术写作', '知识传播'],
  LANGUAGE_CULTURE_MEDIA: ['文化创意', '文化传播', '新媒体策划', '内容创作', '品牌传播'],
  PUBLIC_GOVERNANCE_SERVICE: ['公共服务', '社会调研', '公共政策', '社区治理', '公益项目'],
  BIO_MEDICAL_HEALTH: ['医健服务', '健康管理', '生物数据', '康复服务', '公共卫生']
}

function normalizeClassifyContext(raw) {
  const value = String(raw || '').trim().toUpperCase()
  if (value === 'PROFILE' || value === 'USER_PROFILE') return 'USER_PROFILE'
  if (value === 'COMPETITION') return 'COMPETITION'
  if (value === 'WORK') return 'WORK'
  return null
}

function emptyDegradedClassification(reason) {
  return {
    domainCode: null,
    capabilityCodes: [],
    confidence: 0,
    reason: reason || '【沙盒演示 · 降级状态】当前未匹配或已触发安全降级，不影响手动选择标签。',
    decision: 'IGNORED',
    degraded: true,
    engineMode: 'SANDBOX_DETERMINISTIC_DEMO'
  }
}

function classifyTagsDeterministic(rawText, rawContextType, options = {}) {
  const text = String(rawText || '').trim()
  const contextType = normalizeClassifyContext(rawContextType)
  if (!text || !contextType || options.simulateDegraded) {
    return emptyDegradedClassification(
      options.simulateDegraded
        ? '【沙盒演示 · 模拟降级】已按请求模拟模型服务不可用场景，安全降级为空建议，不影响手动维护标签。'
        : '【沙盒演示 · 参数不足】待归类文本或上下文类型为空，已安全降级为空建议。'
    )
  }

  const lower = text.toLowerCase()
  const activeCapsById = new Map(state.capabilities.map((c) => [c.id, c]))

  // Match capabilities strictly from ACTIVE catalog
  const capHits = new Map()
  for (const cap of state.capabilities) {
    const terms = new Set([
      cap.name.toLowerCase(),
      (cap.nameEn || '').toLowerCase(),
      cap.code.toLowerCase(),
      cap.code.toLowerCase().replace(/_/g, ' '),
      ...(DEMO_CAPABILITY_KEYWORDS[cap.code] || [])
    ])
    const matchedTerms = []
    for (const term of terms) {
      if (!term || term.length < 2) continue
      if (lower.includes(term)) matchedTerms.push(term)
    }
    if (matchedTerms.length > 0) {
      capHits.set(cap.id, { cap, matchedTerms })
    }
  }

  // Score every ACTIVE domain strictly with its linked capabilities (never cross-domain)
  let best = null
  for (const domain of state.domains) {
    const linkedIds = state.domainCapabilityLinks[domain.id] || []
    const linkedCaps = linkedIds.map((id) => activeCapsById.get(id)).filter(Boolean)
    const domainTerms = new Set([
      domain.name.toLowerCase(),
      (domain.nameEn || '').toLowerCase(),
      domain.code.toLowerCase(),
      ...(DEMO_DOMAIN_KEYWORDS[domain.code] || [])
    ])
    const matchedDomainTerms = []
    for (const term of domainTerms) {
      if (!term || term.length < 2) continue
      if (lower.includes(term)) matchedDomainTerms.push(term)
    }

    const matchedLinkedCaps = linkedCaps
      .filter((c) => capHits.has(c.id))
      .map((c) => capHits.get(c.id))

    const score = matchedLinkedCaps.length * 3 + (matchedDomainTerms.length > 0 ? 2 : 0)
    if (score === 0) continue

    const candidate = {
      domain,
      linkedCaps,
      matchedLinkedCaps,
      matchedDomainTerms,
      score
    }
    if (
      !best ||
      candidate.score > best.score ||
      (candidate.score === best.score && candidate.matchedLinkedCaps.length > best.matchedLinkedCaps.length)
    ) {
      best = candidate
    }
  }

  if (!best) {
    return {
      domainCode: null,
      capabilityCodes: [],
      confidence: 0.22,
      reason:
        '【沙盒确定性演示规则 · 未调用真实 DeepSeek/LLM】未在输入文本中命中 SCMS ACTIVE 标签目录的领域或技能关键词（置信度低于确认阈值 50%），建议补充具体技术栈、学科方向或项目职责后重新预览。',
      decision: 'IGNORED',
      degraded: false,
      engineMode: 'SANDBOX_DETERMINISTIC_DEMO'
    }
  }

  const matchedCaps = best.matchedLinkedCaps.map((h) => h.cap)
  const capCodes = matchedCaps.map((c) => c.code)
  const capNames = matchedCaps.map((c) => c.name)

  // If only domain keyword matched without any capability keyword under that domain
  if (capCodes.length === 0) {
    if (best.linkedCaps.length > 0) {
      const suggestedCap = best.linkedCaps[0]
      return {
        domainCode: best.domain.code,
        capabilityCodes: [suggestedCap.code],
        confidence: 0.62,
        reason: `【沙盒确定性演示规则 · 未调用真实 DeepSeek/LLM】命中领域「${best.domain.name}」关键词（${best.matchedDomainTerms.slice(0, 3).join('、')}），关联候选技能「${suggestedCap.name}」；信息较宽泛，处于人工确认区间（50%~74%）。`,
        decision: 'PENDING_CONFIRM',
        degraded: false,
        engineMode: 'SANDBOX_DETERMINISTIC_DEMO'
      }
    }
    return {
      domainCode: best.domain.code,
      capabilityCodes: [],
      confidence: 0.42,
      reason: `【沙盒确定性演示规则 · 未调用真实 DeepSeek/LLM】命中领域「${best.domain.name}」，但该领域下未匹配到有效 ACTIVE 技能标签，暂不满足落库条件。`,
      decision: 'IGNORED',
      degraded: false,
      engineMode: 'SANDBOX_DETERMINISTIC_DEMO'
    }
  }

  // Deterministic confidence calibrated to match TagAutoClassifyProperties (autoApply>=0.75, confirm>=0.50)
  let confidence
  if (capCodes.length >= 3) {
    confidence = 0.92
  } else if (capCodes.length === 2) {
    confidence = best.matchedDomainTerms.length > 0 ? 0.90 : 0.86
  } else {
    // Exactly 1 matched capability
    confidence = best.matchedDomainTerms.length > 0 ? 0.80 : 0.66
  }

  const decision =
    confidence >= AUTO_APPLY_THRESHOLD
      ? 'AUTO_APPLY'
      : confidence >= CONFIRM_THRESHOLD
        ? 'PENDING_CONFIRM'
        : 'IGNORED'

  const hitWords = Array.from(
    new Set([
      ...best.matchedDomainTerms.slice(0, 2),
      ...best.matchedLinkedCaps.flatMap((h) => h.matchedTerms.slice(0, 2))
    ])
  ).slice(0, 6)

  const thresholdNote =
    decision === 'AUTO_APPLY'
      ? '达到高置信度阈值（≥75%），可直接确认应用'
      : '处于中置信度区间（50%~74%），需人工确认后应用'

  return {
    domainCode: best.domain.code,
    capabilityCodes: capCodes,
    confidence,
    reason: `【沙盒确定性演示规则 · 未调用真实 DeepSeek/LLM】命中关键词「${hitWords.join('、')}」，严格约束在 ACTIVE 领域「${best.domain.name}」及关联技能「${capNames.join('、')}」内（${thresholdNote}）。`,
    decision,
    degraded: false,
    engineMode: 'SANDBOX_DETERMINISTIC_DEMO'
  }
}

function canOperatorModifyUserProfile(viewer, targetUser) {
  if (!viewer || !targetUser) return false
  if (viewer.uid === targetUser.uid) return true
  const roles = viewer.roles || []
  if (roles.includes('ROLE_ADMIN')) return true
  if (roles.includes('ROLE_DEPT_ADMIN')) {
    const targetIsAdmin = (targetUser.roles || []).includes('ROLE_ADMIN')
    if (targetIsAdmin) return false
    return Boolean(viewer.departmentId && viewer.departmentId === targetUser.departmentId)
  }
  return false
}

// Automatically seed a complete lifecycle competition + deterministic ACTIVE-catalog
// tag classification facts on boot/reset so the original UI displays populated data
// immediately without any extra demo banners or manual preview/confirm cards.
function injectAutomatedDemoData(targetState) {
  const timestamp = nowIso()

  // 1. Auto-inject a completed full-lifecycle competition (id=104) with team, recruitment,
  //    work, conflict-free dual expert reviews, and announced 1st-prize award.
  if (!targetState.competitions.some((c) => c.id === 104)) {
    targetState.competitions.unshift({
      id: 104,
      title: '2026年校园智能创新挑战赛',
      coverUrl: 'https://picsum.photos/seed/comp104/900/420',
      coverImage: 'https://picsum.photos/seed/comp104/900/420',
      type: '学科竞赛',
      level: '校级',
      hostUnit: '计算机学院竞赛委员会',
      description: '面向校园智能应用、数据分析与全栈协同落地的综合创新挑战赛，涵盖组队招募、作品提交、利益冲突回避评审与成绩公示。',
      rules: '2-5 人跨专业组队，提交可运行系统与分析报告，由无利益冲突专家双盲加权打分。',
      status: 'RESULT_ANNOUNCED',
      createdBy: '1000000002',
      departmentId: 1,
      departmentName: '计算机学院',
      regStartTime: '2026-03-01T08:00:00',
      regEndTime: '2026-03-20T23:59:59',
      compStartTime: '2026-03-22T08:00:00',
      compEndTime: '2026-04-05T23:59:59',
      reviewStartTime: '2026-04-06T08:00:00',
      reviewEndTime: '2026-04-12T23:59:59',
      conclusionTime: '2026-04-15T18:00:00',
      createTime: '2026-02-26T10:00:00',
      maxParticipants: 5,
      minTeamMembers: 2,
      scoringParams: [
        { name: '创新性', weight: 0.4, description: '方案创新度与技术前瞻性' },
        { name: '工程实现', weight: 0.35, description: '系统完整度与代码质量' },
        { name: '团队协同', weight: 0.25, description: '分工协作与文档交付质量' }
      ],
      awardParams: [
        { name: '一等奖', count: 1, description: '综合得分最高队伍' },
        { name: '二等奖', count: 1, description: '综合表现优异队伍' }
      ],
      tags: ['智能应用', '软件开发', '机器学习', '数据分析'],
      expertTags: ['智能应用', '软件开发'],
      domainIds: [1, 2],
      capabilityTagIds: [3, 9, 10, 4, 5]
    })

    if (!targetState.reservations.some((r) => r.userId === '2024013001' && r.competitionId === 104)) {
      targetState.reservations.push({ userId: '2024013001', competitionId: 104 })
    }

    targetState.teams.unshift({
      id: 530,
      competitionId: 104,
      name: '极光智创队',
      slogan: '后端架构 + 前端交互 + AI 数据分析协同落地',
      status: 'ENDED',
      award: '一等奖',
      score: 94.0,
      isRecruiting: false,
      chatGroupId: null,
      members: [
        { uid: '2024013001', role: 'CAPTAIN' },
        { uid: '2024013002', role: 'MEMBER' },
        { uid: '2000000001', role: 'ADVISOR' }
      ]
    })

    targetState.works.unshift({
      id: 1010,
      teamId: 530,
      competitionId: 104,
      title: '校园智能体与数据分析竞赛协同平台',
      description: '基于 Python、机器学习与数据分析实现竞赛智能推荐、技能缺口补位与标签自动归类。',
      fileUrl: '/files/work/aurora-ai-platform.zip',
      status: 'REVIEWED',
      score: 94.0,
      feedback: '架构完整，规则与模型协同设计清晰。',
      domainTagId: 1,
      capabilityTagIds: [3, 9, 10],
      submitTime: '2026-04-04T19:20:00',
      versions: [
        {
          id: 2010,
          versionNumber: 1,
          fileUrl: '/files/work/aurora-ai-platform.zip',
          changelog: '自动注入演示终版提交',
          isFinal: true,
          createTime: '2026-04-04T19:20:00'
        }
      ]
    })

    targetState.reviews.push(
      {
        id: ++targetState.nextId,
        workId: 1010,
        judgeUid: '3000000001',
        score: 94.5,
        scores: { 创新性: 95, 工程实现: 94, 团队协同: 94 },
        comment: '利益冲突回避评审：智能应用与数据分析结合紧密，落地完整。',
        createTime: '2026-04-09T14:10:00'
      },
      {
        id: ++targetState.nextId,
        workId: 1010,
        judgeUid: '2000000002',
        score: 93.5,
        scores: { 创新性: 94, 工程实现: 93, 团队协同: 93 },
        comment: '利益冲突回避评审：数据指标设计与工程交付质量突出。',
        createTime: '2026-04-10T10:30:00'
      }
    )

    const heQiang = targetState.users.find((u) => u.uid === '2024013001')
    if (heQiang && !heQiang.awardsHistory.includes('2026年校园智能创新挑战赛 - 一等奖')) {
      heQiang.awardsHistory = ['2026年校园智能创新挑战赛 - 一等奖', ...(heQiang.awardsHistory || [])]
    }
  }

  // 2. Auto-inject deterministic ACTIVE-catalog tag classifications into user profiles
  //    (source: 'AI_AUTO', selected: false) so /profile immediately shows suggested tags.
  let injectedUserCount = 0
  let injectedFactCount = 0
  const capByCode = new Map(targetState.capabilities.map((c) => [c.code, c]))
  const prevState = state
  state = targetState
  try {
    for (const user of targetState.users) {
      if (!(user.roles || []).includes('ROLE_STUDENT')) continue
      const userWorks = targetState.works.filter((w) => {
        const team = targetState.teams.find((t) => t.id === w.teamId)
        return team && (team.members || []).some((m) => m.uid === user.uid)
      })
      const corpusParts = [
        user.introduction || '',
        ...(user.awardsHistory || []),
        ...userWorks.map((w) => `${w.title || ''} ${w.description || ''}`)
      ].filter(Boolean)
      const corpus = corpusParts.join('；')
      const suggestion = classifyTagsDeterministic(corpus, 'USER_PROFILE')
      if (
        !suggestion.degraded &&
        suggestion.decision !== 'IGNORED' &&
        suggestion.domainCode &&
        suggestion.capabilityCodes.length > 0
      ) {
        if (!Array.isArray(user.aiSuggestedFacts)) user.aiSuggestedFacts = []
        let addedForUser = false
        for (const code of suggestion.capabilityCodes) {
          const cap = capByCode.get(code)
          if (!cap) continue
          if (user.aiSuggestedFacts.some((f) => f.capabilityId === cap.id)) continue
          user.aiSuggestedFacts.push({
            capabilityId: cap.id,
            domainCode: suggestion.domainCode,
            confidence: suggestion.confidence,
            source: 'AI_AUTO',
            evidenceType: 'AI_AUTO_CLASSIFY',
            lastEvidenceTime: timestamp
          })
          injectedFactCount += 1
          addedForUser = true
        }
        if (addedForUser) injectedUserCount += 1
      }
    }
  } finally {
    state = prevState
  }

  return {
    injectedAt: timestamp,
    engineMode: 'SANDBOX_DETERMINISTIC_DEMO',
    competitions: targetState.competitions.length,
    injectedUsers: injectedUserCount,
    injectedTagFacts: injectedFactCount
  }
}

autoInjectSummary = injectAutomatedDemoData(state)

function serializeUserProfile(user, viewerUid = null) {
  const tagProfile = buildTagProfile(user)
  const skillTags = tagProfile.selectedCapabilities.map((t) => t.name)
  const skillLevels = {}
  const skillXP = {}
  const verifiedTags = []
  tagProfile.facts.forEach((f) => {
    skillLevels[f.tag.name] = f.level
    skillXP[f.tag.name] = f.xp
    if (f.verified) verifiedTags.push(f.tag.name)
  })
  const dept = state.departments.find((d) => d.id === user.departmentId)
  let friendshipStatus = 'NONE'
  let isFriend = false
  if (viewerUid && viewerUid !== user.uid) {
    const rel = state.friendships.find(
      (f) =>
        (f.requesterId === viewerUid && f.addresseeId === user.uid) ||
        (f.requesterId === user.uid && f.addresseeId === viewerUid)
    )
    if (rel) {
      if (rel.status === 'ACCEPTED') {
        friendshipStatus = 'ACCEPTED'
        isFriend = true
      } else if (rel.status === 'PENDING') {
        friendshipStatus = rel.requesterId === viewerUid ? 'SENT' : 'PENDING'
      } else {
        friendshipStatus = rel.status
      }
    }
  }

  return {
    uid: user.uid,
    email: user.email,
    name: user.realName || user.nickname,
    nickname: user.nickname,
    realName: user.realName,
    avatar: user.avatar,
    phone: user.phone,
    roles: [...user.roles],
    status: user.status,
    departmentId: user.departmentId,
    departmentName: dept?.name || user.college || '',
    college: user.college || dept?.college || '',
    major: user.major || '',
    title: user.title || '',
    grade: user.grade || '',
    introduction: user.introduction || '',
    lastLoginTime: user.lastLoginTime,
    createTime: user.createTime,
    skillTags,
    skillLevels,
    skillXP,
    endorsements: { ...(user.endorsements || {}) },
    verifiedTags,
    expertTags: tagProfile.reviewDomains.map((d) => d.name),
    selectedCapabilities: tagProfile.selectedCapabilities,
    reviewDomains: tagProfile.reviewDomains,
    awardsHistory: [...(user.awardsHistory || [])],
    recommendedTags: tagProfile.recommendedCapabilities.map((c) => c.name),
    isFriend,
    friendshipStatus,
    tagProfile
  }
}

function serializeCompetition(comp, viewer = null) {
  const domains = (comp.domainIds || []).map(getDomainById).filter(Boolean).map(getTagLite)
  const capIdSet = new Set()
  ;(comp.domainIds || []).forEach((did) => {
    ;(state.domainCapabilityLinks[did] || []).forEach((cid) => capIdSet.add(cid))
  })
  const suggestedCapabilities = Array.from(capIdSet).map(getCapById).filter(Boolean).map(getTagLite)
  let matchScore = 0
  let matchReason = ''
  if (viewer && viewer.roles.includes('ROLE_STUDENT')) {
    const userCapIds = new Set(viewer.selectedCapabilityIds || [])
    const matched = suggestedCapabilities.filter((c) => userCapIds.has(c.id))
    matchScore = matched.length > 0 ? Math.min(96, 68 + matched.length * 14) : 52
    matchReason =
      matched.length > 0
        ? `命中您的能力标签：${matched.map((m) => m.name).join('、')}`
        : `推荐探索领域：${domains.map((d) => d.name).join('、') || '综合实践'}`
  }

  return {
    ...comp,
    coverImage: comp.coverUrl,
    domains,
    suggestedCapabilities,
    matchScore,
    matchReason
  }
}

function serializeTeam(team) {
  const comp = state.competitions.find((c) => c.id === team.competitionId)
  const captainLink = team.members.find((m) => m.role === 'CAPTAIN') || team.members[0]
  const captain = captainLink ? getUserByUid(captainLink.uid) : null
  const work = state.works.find((w) => w.teamId === team.id)

  return {
    id: team.id,
    name: team.name,
    slogan: team.slogan,
    status: team.status,
    competitionId: team.competitionId,
    competitionTitle: comp?.title || '未知竞赛',
    regStartTime: comp?.regStartTime || null,
    regEndTime: comp?.regEndTime || null,
    captainUid: captain?.uid || '',
    captainName: captain?.realName || captain?.nickname || '',
    captainAvatar: captain?.avatar || '',
    captainRoles: captain?.roles || [],
    maxParticipants: comp?.maxParticipants || 5,
    isRecruiting: Boolean(team.isRecruiting),
    award: team.award || null,
    score: work?.score ?? team.score ?? null,
    workTitle: work?.title || null,
    workStatus: work?.status || null,
    chatGroupId: team.chatGroupId || null,
    members: team.members.map((m) => {
      const u = getUserByUid(m.uid)
      const tp = u ? buildTagProfile(u) : { selectedCapabilities: [], recommendedCapabilities: [], verifiedCapabilityIds: [], facts: [], reviewDomains: [] }
      return {
        uid: m.uid,
        nickname: u?.nickname || m.uid,
        realName: u?.realName || u?.nickname || m.uid,
        name: u?.realName || u?.nickname || m.uid,
        avatar: u?.avatar || '',
        email: u?.email || '',
        role: m.role,
        roles: u?.roles || [],
        selectedCapabilities: tp.selectedCapabilities,
        tagProfile: tp
      }
    })
  }
}

function serializeRecruitment(rec) {
  const team = state.teams.find((t) => t.id === rec.teamId)
  const comp = team ? state.competitions.find((c) => c.id === team.competitionId) : null
  const captainLink = team?.members.find((m) => m.role === 'CAPTAIN')
  const captain = captainLink ? getUserByUid(captainLink.uid) : null
  const requiredCapabilities = (rec.requiredCapabilityIds || []).map(getCapById).filter(Boolean).map(getTagLite)

  return {
    id: rec.id,
    teamId: rec.teamId,
    teamName: team?.name || '演示队伍',
    captainUid: captain?.uid || '',
    captainName: captain?.realName || captain?.nickname || '',
    captainAvatar: captain?.avatar || '',
    captainRoles: captain?.roles || [],
    competitionId: comp?.id || null,
    competitionTitle: comp?.title || '',
    registrationClosed: comp ? !['REGISTRATION', 'PUBLISHED'].includes(comp.status) : false,
    requirementDesc: rec.requirementDesc,
    requiredTags: requiredCapabilities.map((c) => c.name),
    requiredCapabilities,
    status: rec.status,
    createTime: rec.createTime
  }
}

function serializeWork(work, viewerUid) {
  const team = state.teams.find((t) => t.id === work.teamId)
  const comp = state.competitions.find((c) => c.id === work.competitionId)
  const isReviewedByMe = state.reviews.some((r) => r.workId === work.id && r.judgeId === viewerUid)
  return {
    ...work,
    teamName: team?.name || '',
    competitionTitle: comp?.title || '',
    isReviewedByMe
  }
}

function serializeChatMessage(msg) {
  const sender = getUserByUid(msg.senderId)
  const reply = msg.replyToId ? state.chatMessages.find((m) => m.id === msg.replyToId) : null
  return {
    id: msg.id,
    sender: sender
      ? {
          uid: sender.uid,
          nickname: sender.realName || sender.nickname,
          avatar: sender.avatar,
          roles: sender.roles,
          lastLoginTime: sender.lastLoginTime
        }
      : { uid: msg.senderId, nickname: msg.senderId, avatar: '', roles: [] },
    receiverId: msg.receiverId,
    groupId: msg.groupId,
    content: msg.isRecalled ? '消息已撤回' : msg.content,
    createTime: msg.createTime,
    isRead: msg.isRead,
    isRecalled: msg.isRecalled,
    aiPayload: msg.aiPayload || null,
    replyTo: reply
      ? {
          id: reply.id,
          sender: {
            uid: reply.senderId,
            nickname: getUserByUid(reply.senderId)?.nickname || reply.senderId
          },
          content: reply.content
        }
      : null
  }
}

function readJsonBody(req) {
  return new Promise((resolve) => {
    const chunks = []
    req.on('data', (chunk) => chunks.push(chunk))
    req.on('end', () => {
      const raw = Buffer.concat(chunks).toString('utf8')
      if (!raw) return resolve({})
      try {
        resolve(JSON.parse(raw))
      } catch {
        resolve({})
      }
    })
    req.on('error', () => resolve({}))
  })
}

function sendJson(res, status, data) {
  const body = JSON.stringify(data)
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store'
  })
  res.end(body)
}

function handleApi(req, res, urlObj) {
  const method = req.method.toUpperCase()
  let pathname = urlObj.pathname
  // Normalize accidental double /api/api prefix (e.g. endorsement.ts)
  if (pathname.startsWith('/api/api/')) {
    pathname = pathname.slice(4)
  }
  const route = pathname.replace(/^\/api/, '') || '/'
  const params = urlObj.searchParams
  const viewer = getCurrentUser(req)

  return (async () => {
    const body = ['POST', 'PUT', 'PATCH', 'DELETE'].includes(method) ? await readJsonBody(req) : {}

    // --- AUTOMATED DEMO SANDBOX RESET (isolated from core SCMS API) ---
    if (route === '/demo/automation/reset' && method === 'POST') {
      state = createInitialDemoState()
      const baselineCounts = {
        users: state.users.length,
        competitions: state.competitions.length,
        teams: state.teams.length,
        recruitments: state.recruitments.length,
        works: state.works.length
      }
      const skipAutoInject = Boolean(body.skipAutoInject)
      autoInjectSummary = skipAutoInject ? null : injectAutomatedDemoData(state)
      automationResetCount += 1
      return sendJson(res, 200, {
        reset: true,
        resetCount: automationResetCount,
        resetAt: nowIso(),
        baselineCounts,
        autoInjected: !skipAutoInject,
        autoInjectSummary
      })
    }

    // --- AUTH ---
    if (route === '/auth/signin' && method === 'POST') {
      const uid = String(body.uid || '').trim()
      const user =
        state.users.find((u) => u.uid === uid || u.email === uid) ||
        (uid ? null : getUserByUid('2024013001'))
      if (!user) {
        return sendJson(res, 401, { message: '演示模式：未找到该演示账号，请使用下方一键体验角色按钮或输入预设学工号（如 2024013001）' })
      }
      user.lastLoginTime = nowIso()
      return sendJson(res, 200, {
        token: `demo-token-${user.uid}`,
        type: 'Bearer',
        uid: user.uid,
        name: user.realName || user.nickname,
        email: user.email,
        nickname: user.nickname,
        realName: user.realName,
        avatar: user.avatar,
        roles: [...user.roles],
        departmentId: user.departmentId
      })
    }

    // --- METADATA & TAGS ---
    if (route === '/metadata/tags/bootstrap' && method === 'GET') {
      const domainMappings = state.domains.map((d) => ({
        domain: getTagLite(d),
        capabilities: (state.domainCapabilityLinks[d.id] || []).map(getCapById).filter(Boolean).map(getTagLite)
      }))
      return sendJson(res, 200, {
        domains: state.domains.map(getTagLite),
        capabilities: state.capabilities.map(getTagLite),
        domainMappings
      })
    }

    if (route === '/metadata/expert-tags' && method === 'GET') {
      return sendJson(
        res,
        200,
        state.domains.map((d) => ({
          id: d.id,
          name: d.name,
          groupName: '领域',
          description: d.description,
          relatedTags: (state.domainCapabilityLinks[d.id] || []).map(getCapById).filter(Boolean).map((c) => c.name)
        }))
      )
    }

    if (route === '/metadata/departments' && method === 'GET') {
      return sendJson(res, 200, state.departments)
    }

    if (route === '/tags/auto-classify' && method === 'POST') {
      const suggestion = classifyTagsDeterministic(body.text, body.contextType, {
        simulateDegraded: Boolean(body.simulateDegraded)
      })
      return sendJson(res, 200, suggestion)
    }

    if (route === '/tags/auto-classify/apply' && method === 'POST') {
      const contextType = normalizeClassifyContext(body.contextType)
      const text = String(body.text || '').trim()
      if (!text || !contextType) {
        return sendJson(res, 400, { message: '待归类文本与上下文类型不能为空' })
      }

      const suggestion = classifyTagsDeterministic(text, contextType, {
        simulateDegraded: Boolean(body.simulateDegraded)
      })
      const shouldApply =
        suggestion.decision === 'AUTO_APPLY' ||
        (suggestion.decision === 'PENDING_CONFIRM' && Boolean(body.confirmed))

      if (contextType === 'USER_PROFILE') {
        const targetUid = String(body.targetId || viewer.uid).trim()
        const targetUser = getUserByUid(targetUid)
        if (!targetUser) {
          return sendJson(res, 404, { message: '未找到目标用户' })
        }
        if (!canOperatorModifyUserProfile(viewer, targetUser)) {
          return sendJson(res, 403, { message: '无权对其他用户应用自动归类标签' })
        }
        if (!shouldApply || suggestion.degraded || !suggestion.domainCode || suggestion.capabilityCodes.length === 0) {
          return sendJson(res, 200, {
            ...suggestion,
            applied: false,
            source: null,
            targetId: targetUser.uid
          })
        }

        const matchedCaps = suggestion.capabilityCodes
          .map((code) => state.capabilities.find((c) => c.code === code))
          .filter(Boolean)
        if (matchedCaps.length === 0) {
          return sendJson(res, 200, {
            ...suggestion,
            applied: false,
            source: null,
            targetId: targetUser.uid
          })
        }

        if (!Array.isArray(targetUser.aiSuggestedFacts)) {
          targetUser.aiSuggestedFacts = []
        }
        const timestamp = nowIso()
        for (const cap of matchedCaps) {
          const existing = targetUser.aiSuggestedFacts.find((f) => f.capabilityId === cap.id)
          if (existing) {
            existing.domainCode = suggestion.domainCode
            existing.confidence = suggestion.confidence
            existing.lastEvidenceTime = timestamp
          } else {
            targetUser.aiSuggestedFacts.push({
              capabilityId: cap.id,
              domainCode: suggestion.domainCode,
              confidence: suggestion.confidence,
              source: 'AI_AUTO',
              evidenceType: 'AI_AUTO_CLASSIFY',
              lastEvidenceTime: timestamp
            })
          }
        }

        return sendJson(res, 200, {
          ...suggestion,
          applied: true,
          source: 'AI_AUTO',
          targetId: targetUser.uid
        })
      }

      if (contextType === 'COMPETITION') {
        const compId = Number(body.targetId)
        const comp = state.competitions.find((c) => c.id === compId)
        if (!comp) return sendJson(res, 404, { message: '未找到目标竞赛' })
        const isAdminOrDept = (viewer.roles || []).some((r) => ['ROLE_ADMIN', 'ROLE_DEPT_ADMIN'].includes(r))
        if (!isAdminOrDept) {
          return sendJson(res, 403, { message: '无权对目标竞赛应用自动归类标签' })
        }
        if (!shouldApply || suggestion.degraded || !suggestion.domainCode) {
          return sendJson(res, 200, { ...suggestion, applied: false, source: null, targetId: String(comp.id) })
        }
        const domain = state.domains.find((d) => d.code === suggestion.domainCode)
        if (domain) {
          comp.domainTagIds = Array.from(new Set([...(comp.domainTagIds || []), domain.id]))
        }
        const capIds = suggestion.capabilityCodes
          .map((code) => state.capabilities.find((c) => c.code === code)?.id)
          .filter(Boolean)
        if (capIds.length > 0) {
          comp.capabilityTagIds = Array.from(new Set([...(comp.capabilityTagIds || []), ...capIds]))
        }
        return sendJson(res, 200, { ...suggestion, applied: true, source: 'AI_AUTO', targetId: String(comp.id) })
      }

      if (contextType === 'WORK') {
        const workId = Number(body.targetId)
        const work = state.works.find((w) => w.id === workId)
        if (!work) return sendJson(res, 404, { message: '未找到目标作品' })
        if (!shouldApply || suggestion.degraded || !suggestion.domainCode) {
          return sendJson(res, 200, { ...suggestion, applied: false, source: null, targetId: String(work.id) })
        }
        const domain = state.domains.find((d) => d.code === suggestion.domainCode)
        if (domain) work.domainTagId = domain.id
        const capIds = suggestion.capabilityCodes
          .map((code) => state.capabilities.find((c) => c.code === code)?.id)
          .filter(Boolean)
        if (capIds.length > 0) work.capabilityTagIds = capIds
        return sendJson(res, 200, { ...suggestion, applied: true, source: 'AI_AUTO', targetId: String(work.id) })
      }

      return sendJson(res, 400, { message: '不支持的上下文类型' })
    }

    // --- ADMIN TAGS ---
    if (route === '/admin/tags/domains' && method === 'GET') {
      return sendJson(res, 200, state.domains.map(getTagLite))
    }
    if (route === '/admin/tags/capabilities' && method === 'GET') {
      return sendJson(res, 200, state.capabilities.map(getTagLite))
    }
    if (route === '/admin/expert-tags' && method === 'GET') {
      return sendJson(
        res,
        200,
        state.domains.map((d) => ({
          id: d.id,
          name: d.name,
          groupName: '领域',
          description: d.description,
          relatedTags: (state.domainCapabilityLinks[d.id] || []).map(getCapById).filter(Boolean).map((c) => c.name)
        }))
      )
    }
    if ((route === '/admin/tags/domains' || route === '/admin/tags/capabilities' || route === '/admin/expert-tags') && method === 'POST') {
      const isCap = route.includes('capabilities')
      const created = {
        id: nextId(),
        code: body.code || `TAG_${state.nextId}`,
        name: body.nameZh || body.name || '新标签',
        nameZh: body.nameZh || body.name || '新标签',
        nameEn: body.nameEn || body.nameZh || 'New Tag',
        type: isCap ? 'CAPABILITY' : 'DOMAIN',
        description: body.description || '',
        sortOrder: body.sortOrder || 200
      }
      if (isCap) state.capabilities.push(created)
      else state.domains.push(created)
      return sendJson(res, 200, getTagLite(created))
    }
    if (route.match(/^\/admin\/tags\/domains\/(\d+)\/capabilities$/) && method === 'PUT') {
      const id = Number(route.split('/')[4])
      state.domainCapabilityLinks[id] = Array.isArray(body.capabilityIds) ? body.capabilityIds.map(Number) : []
      const d = getDomainById(id)
      return sendJson(res, 200, {
        domain: d ? getTagLite(d) : { id, code: '', name: '', type: 'DOMAIN' },
        capabilities: state.domainCapabilityLinks[id].map(getCapById).filter(Boolean).map(getTagLite)
      })
    }
    if (route.match(/^\/admin\/(tags|expert-tags)\/\d+/) && (method === 'PUT' || method === 'DELETE')) {
      return sendJson(res, 200, { message: '演示模式操作已生效' })
    }

    // --- USERS ---
    if (route === '/users/me' && method === 'GET') {
      return sendJson(res, 200, serializeUserProfile(viewer, viewer.uid))
    }
    if (route === '/users/me' && method === 'PUT') {
      if (body.nickname !== undefined) viewer.nickname = body.nickname
      if (body.realName !== undefined) viewer.realName = body.realName
      if (body.phone !== undefined) viewer.phone = body.phone
      if (body.email !== undefined) viewer.email = body.email
      if (body.introduction !== undefined) viewer.introduction = body.introduction
      if (body.major !== undefined) viewer.major = body.major
      if (body.title !== undefined) viewer.title = body.title
      if (body.avatar !== undefined) viewer.avatar = body.avatar
      if (Array.isArray(body.awardsHistory)) viewer.awardsHistory = body.awardsHistory
      return sendJson(res, 200, serializeUserProfile(viewer, viewer.uid))
    }
    if (route === '/users/me/profile-tags' && method === 'PUT') {
      if (Array.isArray(body.selectedCapabilityIds)) {
        viewer.selectedCapabilityIds = body.selectedCapabilityIds.map(Number)
      }
      return sendJson(res, 200, buildTagProfile(viewer))
    }
    if (route === '/users/me/earned-awards' && method === 'GET') {
      return sendJson(res, 200, viewer.awardsHistory || [])
    }
    if (route === '/users/me/change-password' && method === 'POST') {
      return sendJson(res, 200, { message: '演示模式：密码修改仅做界面流程模拟，不会写入持久化存储' })
    }
    if (route.match(/^\/users\/([^/]+)\/(profile|card)$/) && method === 'GET') {
      const uid = decodeURIComponent(route.split('/')[2])
      const target = getUserByUid(uid)
      if (!target) return sendJson(res, 404, { message: '未找到用户' })
      return sendJson(res, 200, serializeUserProfile(target, viewer.uid))
    }
    if (route.match(/^\/users\/([^/]+)\/review-domains$/) && method === 'PUT') {
      const uid = decodeURIComponent(route.split('/')[2])
      const target = getUserByUid(uid)
      if (target && Array.isArray(body.reviewDomainIds)) {
        target.reviewDomainIds = body.reviewDomainIds.map(Number)
        return sendJson(res, 200, buildTagProfile(target))
      }
      return sendJson(res, 404, { message: '未找到用户' })
    }
    if (route === '/admin/users' && method === 'GET') {
      const kw = (params.get('keyword') || params.get('search') || '').trim().toLowerCase()
      const role = params.get('role') || ''
      const page = Number(params.get('page') || 0)
      const size = Number(params.get('size') || 20)
      let list = state.users.map((u) => serializeUserProfile(u, viewer.uid))
      if (kw) {
        list = list.filter(
          (u) =>
            u.uid.toLowerCase().includes(kw) ||
            (u.realName || '').toLowerCase().includes(kw) ||
            (u.nickname || '').toLowerCase().includes(kw) ||
            (u.email || '').toLowerCase().includes(kw)
        )
      }
      if (role) list = list.filter((u) => u.roles.includes(role))
      const slice = list.slice(page * size, (page + 1) * size)
      return sendJson(res, 200, {
        content: slice,
        totalElements: list.length,
        totalPages: Math.max(1, Math.ceil(list.length / size)),
        number: page,
        size
      })
    }
    if (route === '/admin/users' && method === 'POST') {
      const newUser = {
        uid: String(body.uid || nextId()),
        email: body.email || `demo${state.nextId}@scms.demo`,
        phone: body.phone || '',
        nickname: body.nickname || body.realName || '演示用户',
        realName: body.realName || body.nickname || '演示用户',
        avatar: `https://api.dicebear.com/7.x/initials/svg?seed=${encodeURIComponent(body.realName || 'Demo')}`,
        roles: Array.isArray(body.roles) && body.roles.length ? body.roles : ['ROLE_STUDENT'],
        status: 1,
        departmentId: Number(body.departmentId || 1),
        college: state.departments.find((d) => d.id === Number(body.departmentId || 1))?.college || '计算机学院',
        major: body.major || '软件工程',
        title: body.title || '本科生',
        grade: '2024级',
        introduction: '演示模式新建用户',
        lastLoginTime: nowIso(),
        createTime: nowIso(),
        selectedCapabilityIds: Array.isArray(body.selectedCapabilityIds) ? body.selectedCapabilityIds.map(Number) : [],
        reviewDomainIds: Array.isArray(body.reviewDomainIds) ? body.reviewDomainIds.map(Number) : [],
        xpMap: {},
        verifiedIds: [],
        endorsements: {},
        awardsHistory: []
      }
      state.users.unshift(newUser)
      return sendJson(res, 200, serializeUserProfile(newUser, viewer.uid))
    }
    if (route.match(/^\/admin\/users\/([^/]+)$/) && method === 'PUT') {
      const uid = decodeURIComponent(route.split('/')[3])
      const target = getUserByUid(uid)
      if (!target) return sendJson(res, 404, { message: '未找到用户' })
      if (body.status !== undefined) target.status = Number(body.status)
      if (body.realName !== undefined) target.realName = body.realName
      if (body.nickname !== undefined) target.nickname = body.nickname
      if (body.major !== undefined) target.major = body.major
      if (body.title !== undefined) target.title = body.title
      if (Array.isArray(body.roles)) target.roles = body.roles
      if (Array.isArray(body.selectedCapabilityIds)) target.selectedCapabilityIds = body.selectedCapabilityIds.map(Number)
      if (Array.isArray(body.reviewDomainIds)) target.reviewDomainIds = body.reviewDomainIds.map(Number)
      return sendJson(res, 200, serializeUserProfile(target, viewer.uid))
    }
    if (route.match(/^\/admin\/users\/([^/]+)$/) && method === 'DELETE') {
      const uid = decodeURIComponent(route.split('/')[3])
      state.users = state.users.filter((u) => u.uid !== uid)
      return sendJson(res, 200, { message: '已删除演示用户' })
    }
    if (route.match(/^\/admin\/users\/([^/]+)\/reset-password$/) && method === 'POST') {
      return sendJson(res, 200, { message: '演示模式：重置密码操作已模拟完成' })
    }
    if (route === '/files/upload' && method === 'POST') {
      return sendJson(res, 200, {
        url: 'https://picsum.photos/seed/scms-demo-upload/800/400',
        fileName: 'demo-upload.png',
        message: '演示模式：文件上传已模拟返回示例资源'
      })
    }

    // --- COMPETITIONS ---
    if (route === '/competitions' && method === 'GET') {
      const status = params.get('status') || ''
      const keyword = (params.get('keyword') || params.get('q') || '').trim().toLowerCase()
      const page = Number(params.get('page') || 0)
      const size = Number(params.get('size') || 20)
      let list = state.competitions.map((c) => serializeCompetition(c, viewer))
      if (status && status !== 'ALL') list = list.filter((c) => c.status === status)
      if (keyword) {
        list = list.filter(
          (c) =>
            c.title.toLowerCase().includes(keyword) ||
            c.description.toLowerCase().includes(keyword) ||
            c.hostUnit.toLowerCase().includes(keyword) ||
            (c.tags || []).some((t) => t.toLowerCase().includes(keyword))
        )
      }
      const slice = list.slice(page * size, (page + 1) * size)
      return sendJson(res, 200, {
        content: slice,
        totalElements: list.length,
        totalPages: Math.max(1, Math.ceil(list.length / size)),
        number: page,
        size
      })
    }
    if (route === '/competitions/active' && method === 'GET') {
      return sendJson(
        res,
        200,
        state.competitions
          .filter((c) => !['ENDED', 'CANCELLED'].includes(c.status))
          .map((c) => serializeCompetition(c, viewer))
      )
    }
    if (route === '/competitions/my-reservations' && method === 'GET') {
      return sendJson(
        res,
        200,
        state.reservations.filter((r) => r.userId === viewer.uid).map((r) => r.competitionId)
      )
    }
    if (route === '/competitions/my-reserved' && method === 'GET') {
      const ids = new Set(state.reservations.filter((r) => r.userId === viewer.uid).map((r) => r.competitionId))
      return sendJson(
        res,
        200,
        state.competitions.filter((c) => ids.has(c.id)).map((c) => serializeCompetition(c, viewer))
      )
    }
    if ((route === '/competitions/recommend/me' || route === '/recommendations/competitions') && method === 'GET') {
      return sendJson(
        res,
        200,
        state.competitions
          .map((c) => serializeCompetition(c, viewer))
          .sort((a, b) => (b.matchScore || 0) - (a.matchScore || 0))
          .slice(0, 4)
      )
    }
    if (route === '/competitions' && method === 'POST') {
      const newComp = {
        id: nextId(),
        title: body.title || '新竞赛（演示）',
        coverUrl: body.coverUrl || 'https://picsum.photos/seed/compnew/900/420',
        coverImage: body.coverUrl || 'https://picsum.photos/seed/compnew/900/420',
        type: body.type || '学科竞赛',
        level: body.level || '校级',
        hostUnit: body.hostUnit || '计算机学院竞赛委员会',
        description: body.description || '演示模式创建的竞赛项目。',
        rules: body.rules || '按演示规则评审。',
        status: 'REGISTRATION',
        createdBy: viewer.uid,
        departmentId: Number(body.departmentId || viewer.departmentId || 1),
        departmentName: state.departments.find((d) => d.id === Number(body.departmentId || 1))?.name || '计算机学院',
        regStartTime: body.regStartTime || nowIso(),
        regEndTime: body.regEndTime || '2027-06-01T23:59:59',
        compStartTime: body.compStartTime || '2027-06-05T08:00:00',
        compEndTime: body.compEndTime || '2027-06-20T23:59:59',
        reviewStartTime: body.reviewStartTime || '2027-06-21T08:00:00',
        reviewEndTime: body.reviewEndTime || '2027-06-28T23:59:59',
        conclusionTime: body.conclusionTime || '2027-06-30T23:59:59',
        createTime: nowIso(),
        maxParticipants: Number(body.maxParticipants || 5),
        minTeamMembers: Number(body.minTeamMembers || 1),
        scoringParams: Array.isArray(body.scoringParams) ? body.scoringParams : [],
        awardParams: Array.isArray(body.awardParams) ? body.awardParams : [],
        tags: Array.isArray(body.tags) ? body.tags : ['软件开发'],
        expertTags: Array.isArray(body.expertTags) ? body.expertTags : ['软件开发'],
        domainIds: Array.isArray(body.domainIds) ? body.domainIds.map(Number) : [2]
      }
      state.competitions.unshift(newComp)
      if (newComp.scoringParams.length > 0) {
        state.reviewTemplates[newComp.id] = {
          id: nextId(),
          competitionId: newComp.id,
          title: `${newComp.title} 评审模板`,
          criteria: newComp.scoringParams.map((item) => ({
            key: item.name,
            label: item.name,
            maxScore: 100,
            weight: Math.round((Number(item.weight) || 0.33) * 100),
            type: 'SCORE'
          }))
        }
      }
      return sendJson(res, 200, serializeCompetition(newComp, viewer))
    }
    if (route.match(/^\/competitions\/(\d+)$/) && method === 'GET') {
      const id = Number(route.split('/')[2])
      const comp = state.competitions.find((c) => c.id === id)
      if (!comp) return sendJson(res, 404, { message: '竞赛不存在' })
      return sendJson(res, 200, serializeCompetition(comp, viewer))
    }
    if (route.match(/^\/competitions\/(\d+)$/) && method === 'PUT') {
      const id = Number(route.split('/')[2])
      const comp = state.competitions.find((c) => c.id === id)
      if (!comp) return sendJson(res, 404, { message: '竞赛不存在' })
      Object.assign(comp, body)
      return sendJson(res, 200, serializeCompetition(comp, viewer))
    }
    if (route.match(/^\/competitions\/(\d+)\/reserve$/) && method === 'POST') {
      const compId = Number(route.split('/')[2])
      if (!state.reservations.some((r) => r.userId === viewer.uid && r.competitionId === compId)) {
        state.reservations.push({ userId: viewer.uid, competitionId: compId })
      }
      return sendJson(res, 200, { message: '预约成功', competitionId: compId, userUid: viewer.uid })
    }
    if (route.match(/^\/competitions\/(\d+)\/reserve$/) && method === 'DELETE') {
      const compId = Number(route.split('/')[2])
      state.reservations = state.reservations.filter((r) => !(r.userId === viewer.uid && r.competitionId === compId))
      return sendJson(res, 200, { message: '已取消预约' })
    }
    if (route.match(/^\/competitions\/(\d+)\/(announce|cancel|start-review|auto-score)$/) && method === 'POST') {
      const parts = route.split('/')
      const comp = state.competitions.find((c) => c.id === Number(parts[2]))
      if (!comp) return sendJson(res, 404, { message: '竞赛不存在' })
      const action = parts[3]
      if (action === 'announce') {
        comp.status = 'RESULT_ANNOUNCED'
        const compTeams = state.teams.filter((t) => t.competitionId === comp.id)
        const ranked = compTeams
          .map((t) => {
            const w = state.works.find((wk) => wk.teamId === t.id)
            return { team: t, score: w?.score ?? t.score ?? 0 }
          })
          .sort((a, b) => b.score - a.score)
        const awardsPool = []
        ;(comp.awardParams || []).forEach((ap) => {
          const cnt = Math.max(1, Number(ap.count || 1))
          for (let i = 0; i < cnt; i += 1) awardsPool.push(ap.name)
        })
        ranked.forEach((entry, idx) => {
          if (entry.score > 0) {
            entry.team.score = entry.score
            entry.team.award = awardsPool[idx] || entry.team.award || '优胜奖'
            entry.team.status = 'ENDED'
            entry.team.isRecruiting = false
          }
        })
      }
      if (action === 'cancel') comp.status = 'CANCELLED'
      if (action === 'start-review') comp.status = 'REVIEWING'
      return sendJson(res, 200, serializeCompetition(comp, viewer))
    }

    // --- TEAMS & RECRUITMENTS ---
    if (route === '/teams/my' && method === 'GET') {
      const includeEnded = params.get('includeEnded') === 'true'
      const myTeams = state.teams.filter(
        (t) =>
          t.members.some((m) => m.uid === viewer.uid) &&
          (includeEnded || !['ENDED', 'DISBANDED'].includes(t.status))
      )
      return sendJson(res, 200, myTeams.map(serializeTeam))
    }
    if (route === '/teams/all' && method === 'GET') {
      return sendJson(res, 200, state.teams.map(serializeTeam))
    }
    if (route.match(/^\/teams\/competition\/(\d+)$/) && method === 'GET') {
      const compId = Number(route.split('/')[3])
      return sendJson(
        res,
        200,
        state.teams.filter((t) => t.competitionId === compId).map(serializeTeam)
      )
    }
    if (route === '/teams' && method === 'POST') {
      const newTeam = {
        id: nextId(),
        competitionId: Number(body.competitionId),
        name: body.name || '新组建队伍',
        slogan: body.slogan || '齐心协力，共创佳绩',
        status: 'GATHERING',
        award: null,
        score: null,
        isRecruiting: true,
        chatGroupId: null,
        members: [{ uid: viewer.uid, role: 'CAPTAIN' }]
      }
      state.teams.unshift(newTeam)
      return sendJson(res, 200, serializeTeam(newTeam))
    }
    if (route.match(/^\/teams\/(\d+)$/) && method === 'PUT') {
      const team = state.teams.find((t) => t.id === Number(route.split('/')[2]))
      if (!team) return sendJson(res, 404, { message: '队伍不存在' })
      if (body.name !== undefined) team.name = body.name
      if (body.slogan !== undefined) team.slogan = body.slogan
      if (body.isRecruiting !== undefined) team.isRecruiting = Boolean(body.isRecruiting)
      return sendJson(res, 200, serializeTeam(team))
    }
    if (route.match(/^\/teams\/(\d+)\/apply$/) && method === 'POST') {
      const teamId = Number(route.split('/')[2])
      const app = {
        id: nextId(),
        teamId,
        userUid: viewer.uid,
        status: 'PENDING',
        message: body.message || '希望加入队伍一起参赛！',
        createTime: nowIso()
      }
      state.teamApplications.unshift(app)
      return sendJson(res, 200, { ...app, message: '入队申请已提交（演示模式）', applyMessage: app.message })
    }
    if (route.match(/^\/teams\/(\d+)\/applications$/) && method === 'GET') {
      const teamId = Number(route.split('/')[2])
      return sendJson(
        res,
        200,
        state.teamApplications
          .filter((a) => a.teamId === teamId)
          .map((a) => {
            const u = getUserByUid(a.userUid)
            return {
              id: a.id,
              userUid: a.userUid,
              nickname: u?.realName || u?.nickname || a.userUid,
              avatar: u?.avatar || '',
              status: a.status,
              message: a.message,
              createTime: a.createTime,
              roles: u?.roles || []
            }
          })
      )
    }
    if (route.match(/^\/teams\/applications\/(\d+)\/(handle|respond)$/) && method === 'POST') {
      const appId = Number(route.split('/')[3])
      const app = state.teamApplications.find((a) => a.id === appId)
      if (app) {
        app.status = body.accept ? 'APPROVED' : 'REJECTED'
        if (body.accept) {
          const team = state.teams.find((t) => t.id === app.teamId)
          if (team && !team.members.some((m) => m.uid === app.userUid)) {
            team.members.push({ uid: app.userUid, role: 'MEMBER' })
          }
        }
      }
      return sendJson(res, 200, { message: '已处理申请' })
    }
    if (route.match(/^\/teams\/(\d+)\/(join|leave|dissolve|register|invite)$/) && method === 'POST') {
      const parts = route.split('/')
      const team = state.teams.find((t) => t.id === Number(parts[2]))
      const action = parts[3]
      if (!team) return sendJson(res, 404, { message: '队伍不存在' })
      if (action === 'join' && !team.members.some((m) => m.uid === viewer.uid)) {
        team.members.push({ uid: viewer.uid, role: 'MEMBER' })
      } else if (action === 'leave') {
        team.members = team.members.filter((m) => m.uid !== viewer.uid)
      } else if (action === 'dissolve') {
        team.status = 'DISBANDED'
      } else if (action === 'register') {
        team.status = 'REGISTERED'
      } else if (action === 'invite' && body.uid) {
        if (!team.members.some((m) => m.uid === body.uid)) {
          const target = getUserByUid(body.uid)
          const role = target?.roles.includes('ROLE_TEACHER') ? 'ADVISOR' : 'MEMBER'
          team.members.push({ uid: body.uid, role })
        }
      }
      return sendJson(res, 200, serializeTeam(team))
    }
    if (route.match(/^\/teams\/(\d+)\/members\/([^/]+)$/) && method === 'DELETE') {
      const parts = route.split('/')
      const team = state.teams.find((t) => t.id === Number(parts[2]))
      if (team) team.members = team.members.filter((m) => m.uid !== decodeURIComponent(parts[4]))
      return sendJson(res, 200, { message: '已移除成员' })
    }
    if (route.match(/^\/teams\/(\d+)\/transfer\/([^/]+)$/) && method === 'POST') {
      const parts = route.split('/')
      const team = state.teams.find((t) => t.id === Number(parts[2]))
      const newCap = decodeURIComponent(parts[4])
      if (team) {
        team.members.forEach((m) => {
          if (m.role === 'CAPTAIN') m.role = 'MEMBER'
          if (m.uid === newCap) m.role = 'CAPTAIN'
        })
      }
      return sendJson(res, 200, { message: '已移交队长' })
    }
    if (route === '/teams/users/search' && method === 'GET') {
      const q = (params.get('query') || '').trim().toLowerCase()
      const role = params.get('role') || ''
      let list = state.users.filter((u) => u.uid !== viewer.uid)
      if (role === 'TEACHER') list = list.filter((u) => u.roles.includes('ROLE_TEACHER'))
      if (role === 'STUDENT') list = list.filter((u) => u.roles.includes('ROLE_STUDENT'))
      if (q) {
        list = list.filter(
          (u) =>
            u.uid.toLowerCase().includes(q) ||
            (u.realName || '').toLowerCase().includes(q) ||
            (u.nickname || '').toLowerCase().includes(q)
        )
      }
      return sendJson(res, 200, list.slice(0, 10).map((u) => serializeUserProfile(u, viewer.uid)))
    }
    if (route === '/teams/users/friends' && method === 'GET') {
      const role = params.get('role') || ''
      const friendUids = state.friendships
        .filter((f) => f.status === 'ACCEPTED' && (f.requesterId === viewer.uid || f.addresseeId === viewer.uid))
        .map((f) => (f.requesterId === viewer.uid ? f.addresseeId : f.requesterId))
      let list = friendUids.map(getUserByUid).filter(Boolean)
      if (role === 'TEACHER') list = list.filter((u) => u.roles.includes('ROLE_TEACHER'))
      return sendJson(res, 200, list.map((u) => serializeUserProfile(u, viewer.uid)))
    }
    if (route === '/admin/teams/batch-status' && method === 'POST') {
      const ids = new Set((body.ids || []).map(Number))
      state.teams.forEach((t) => {
        if (ids.has(t.id) && body.status) t.status = body.status
      })
      return sendJson(res, 200, { message: '已批量更新队伍状态' })
    }

    if (route === '/recruitments' && method === 'GET') {
      const compId = params.get('competitionId') ? Number(params.get('competitionId')) : null
      const tag = (params.get('tag') || '').trim().toLowerCase()
      let list = state.recruitments.filter((r) => r.status === 1).map(serializeRecruitment)
      if (compId) list = list.filter((r) => r.competitionId === compId)
      if (tag) list = list.filter((r) => r.requiredTags.some((t) => t.toLowerCase().includes(tag)))
      return sendJson(res, 200, list)
    }
    if (route === '/recruitments/my' && method === 'GET') {
      const myTeamIds = new Set(state.teams.filter((t) => t.members.some((m) => m.uid === viewer.uid)).map((t) => t.id))
      return sendJson(
        res,
        200,
        state.recruitments.filter((r) => myTeamIds.has(r.teamId)).map(serializeRecruitment)
      )
    }
    if (route === '/recruitments' && method === 'POST') {
      const capIds = Array.isArray(body.requiredCapabilityIds) && body.requiredCapabilityIds.length
        ? body.requiredCapabilityIds.map(Number)
        : (body.requiredTags || [])
            .map((name) => state.capabilities.find((c) => c.name === name)?.id)
            .filter(Boolean)
      const created = {
        id: nextId(),
        teamId: Number(body.teamId),
        requirementDesc: body.requirementDesc || '招募志同道合的参赛伙伴',
        requiredCapabilityIds: capIds.length ? capIds : [4, 5],
        status: 1,
        createTime: nowIso()
      }
      state.recruitments.unshift(created)
      return sendJson(res, 200, serializeRecruitment(created))
    }
    if (route.match(/^\/recruitments\/(\d+)\/stop$/) && method === 'POST') {
      const teamId = Number(route.split('/')[2])
      state.recruitments.forEach((r) => {
        if (r.teamId === teamId) r.status = 0
      })
      return sendJson(res, 200, { message: '已停止招募' })
    }
    if (route.match(/^\/recruitments\/stop\/(\d+)$/) && method === 'POST') {
      const recId = Number(route.split('/')[3])
      const rec = state.recruitments.find((r) => r.id === recId)
      if (rec) rec.status = 0
      return sendJson(res, 200, { message: '已停止招募' })
    }

    // --- RECOMMENDATIONS & EXPERTS & ENDORSEMENTS ---
    if (route.match(/^\/recommendations\/teammates\/(\d+)$/) && method === 'GET') {
      const recId = Number(route.split('/')[3])
      const rec = state.recruitments.find((r) => r.id === recId)
      const neededIds = new Set(rec?.requiredCapabilityIds || [4, 5, 7])
      const candidates = state.users
        .filter((u) => u.roles.includes('ROLE_STUDENT') && u.uid !== viewer.uid)
        .map((u) => {
          const matched = (u.selectedCapabilityIds || []).filter((id) => neededIds.has(id)).map((id) => getCapById(id)?.name).filter(Boolean)
          const score = Math.min(98, 62 + matched.length * 16 + (u.awardsHistory.length > 0 ? 8 : 0))
          const reasons = []
          if (matched.length) reasons.push(`补位技能命中：${matched.join('、')}`)
          if (u.awardsHistory.length) reasons.push(`历届获奖经验（${u.awardsHistory.length} 项）`)
          if (!reasons.length) reasons.push(`同院系/跨专业协作互补（${u.major}）`)
          return {
            user: serializeUserProfile(u, viewer.uid),
            matchScore: score,
            matchReasons: reasons
          }
        })
        .sort((a, b) => b.matchScore - a.matchScore)
        .slice(0, 6)
      return sendJson(res, 200, candidates)
    }

    if (route.startsWith('/recommendations/advisors') && method === 'GET') {
      const teachers = state.users
        .filter((u) => u.roles.includes('ROLE_TEACHER'))
        .map((u, idx) => ({
          user: serializeUserProfile(u, viewer.uid),
          userId: u.uid,
          nickname: u.realName || u.nickname,
          avatar: u.avatar,
          title: u.title,
          college: u.college,
          matchScore: 92 - idx * 6,
          matchReasons: ['擅长对应赛道核心技能指导', '历届优秀指导教师记录']
        }))
      return sendJson(res, 200, teachers)
    }

    if (route.match(/^\/experts\/match\/competition\/(\d+)$/) && method === 'GET') {
      const experts = state.users
        .filter((u) => u.roles.includes('ROLE_EXPERT') || u.roles.includes('ROLE_TEACHER'))
        .map((u, idx) => ({
          ...serializeUserProfile(u, viewer.uid),
          matchScore: 94 - idx * 5,
          matchReason: '领域标签与竞赛评审方向高度匹配（已回避利益冲突）'
        }))
      return sendJson(res, 200, experts)
    }

    if (route === '/experts/match/me' && method === 'GET') {
      return sendJson(
        res,
        200,
        state.competitions
          .filter((c) => ['REVIEWING', 'RESULT_ANNOUNCED', 'ENDED'].includes(c.status))
          .map((c, idx) => ({
            ...serializeCompetition(c, viewer),
            matchScore: 95 - idx * 7,
            matchReason: '符合您的评审领域标签且无指导队伍利益冲突'
          }))
      )
    }

    if (route === '/endorsements' && method === 'POST') {
      const target = getUserByUid(body.recipientId)
      if (target && body.skillTag) {
        target.endorsements[body.skillTag] = (target.endorsements[body.skillTag] || 0) + 1
      }
      return sendJson(res, 200, { message: '技能背书已记录（演示模式）' })
    }

    // --- WORKS, REVIEWS & APPEALS ---
    if (route === '/works' && method === 'POST') {
      const team = state.teams.find((t) => t.id === Number(body.teamId))
      const created = {
        id: nextId(),
        teamId: Number(body.teamId),
        competitionId: team?.competitionId || 101,
        title: body.title || '新提交演示作品',
        description: body.description || '',
        fileUrl: body.fileUrl || '/files/work/demo-work.zip',
        status: 'SUBMITTED',
        score: null,
        feedback: '',
        versions: [
          {
            id: nextId(),
            versionNumber: 1,
            fileUrl: body.fileUrl || '/files/work/demo-work.zip',
            submitTime: nowIso(),
            isFinal: true,
            remark: '首次提交'
          }
        ]
      }
      state.works.unshift(created)
      return sendJson(res, 200, serializeWork(created, viewer.uid))
    }
    if (route.match(/^\/works\/competition\/(\d+)$/) && method === 'GET') {
      const compId = Number(route.split('/')[3])
      return sendJson(
        res,
        200,
        state.works.filter((w) => w.competitionId === compId).map((w) => serializeWork(w, viewer.uid))
      )
    }
    if (route.match(/^\/works\/(\d+)$/) && method === 'GET') {
      const work = state.works.find((w) => w.id === Number(route.split('/')[2]))
      if (!work) return sendJson(res, 404, { message: '作品不存在' })
      return sendJson(res, 200, serializeWork(work, viewer.uid))
    }
    if (route.match(/^\/works\/(\d+)\/grade$/) && method === 'POST') {
      const work = state.works.find((w) => w.id === Number(route.split('/')[2]))
      if (work) {
        work.score = Number(body.score ?? 90)
        work.feedback = body.feedback || '评审已完成'
        work.status = 'REVIEWED'
      }
      return sendJson(res, 200, work ? serializeWork(work, viewer.uid) : { message: 'ok' })
    }
    if (route.match(/^\/works\/(\d+)\/versions\/(\d+)\/(set-final|rollback)$/) && method === 'POST') {
      const parts = route.split('/')
      const work = state.works.find((w) => w.id === Number(parts[2]))
      const vid = Number(parts[4])
      if (work) {
        work.versions.forEach((v) => {
          v.isFinal = v.id === vid
          if (v.id === vid) work.fileUrl = v.fileUrl
        })
      }
      return sendJson(res, 200, work ? serializeWork(work, viewer.uid) : { message: 'ok' })
    }

    if (route.match(/^\/review-templates\/competition\/(\d+)$/) && method === 'GET') {
      const compId = Number(route.split('/')[3])
      return sendJson(res, 200, state.reviewTemplates[compId] || state.reviewTemplates[100])
    }
    if (route === '/reviews' && method === 'POST') {
      const workId = Number(body.workId)
      const scoresObj = body.scores || {}
      const vals = Object.values(scoresObj).map(Number).filter((n) => !Number.isNaN(n))
      const avg = vals.length ? Number((vals.reduce((a, b) => a + b, 0) / vals.length).toFixed(1)) : 90
      const review = {
        id: nextId(),
        workId,
        judgeId: viewer.uid,
        judgeNickname: viewer.realName || viewer.nickname,
        score: avg,
        comment: body.comment || '演示评审意见已提交。',
        scores: scoresObj,
        values: body.values || {}
      }
      state.reviews.push(review)
      const work = state.works.find((w) => w.id === workId)
      if (work) {
        const wReviews = state.reviews.filter((r) => r.workId === workId)
        work.score = Number((wReviews.reduce((s, r) => s + r.score, 0) / wReviews.length).toFixed(1))
        work.status = 'REVIEWED'
      }
      return sendJson(res, 200, review)
    }
    if (route.match(/^\/reviews\/work\/(\d+)\/public$/) && method === 'GET') {
      const workId = Number(route.split('/')[3])
      return sendJson(res, 200, state.reviews.filter((r) => r.workId === workId))
    }
    if (route.match(/^\/reviews\/robot\/one-click\/(\d+)$/) && method === 'POST') {
      return sendJson(res, 200, { message: '演示模式：AI 辅助一键初评已模拟完成' })
    }

    if (route === '/appeals' && method === 'GET') {
      return sendJson(res, 200, state.appeals)
    }
    if (route === '/appeals/assigned' && method === 'GET') {
      return sendJson(
        res,
        200,
        state.appeals.filter((a) => a.arbitratorId === viewer.uid || viewer.roles.includes('ROLE_TEACHER') || viewer.roles.includes('ROLE_EXPERT'))
      )
    }
    if (route === '/appeals' && method === 'POST') {
      const work = state.works.find((w) => w.id === Number(body.workId))
      const created = {
        id: nextId(),
        workId: Number(body.workId),
        workTitle: work?.title || '演示作品',
        studentId: viewer.uid,
        studentName: viewer.realName || viewer.nickname,
        reason: body.reason || '申请复核评审分数',
        fileUrl: body.fileUrl || '',
        status: 'PENDING',
        adminFeedback: '',
        arbitratorId: null,
        arbitratorName: null,
        createTime: nowIso()
      }
      state.appeals.unshift(created)
      return sendJson(res, 200, created)
    }
    if (route.match(/^\/appeals\/(\d+)\/(handle|assign|arbitrate)$/) && method === 'POST') {
      const parts = route.split('/')
      const appeal = state.appeals.find((a) => a.id === Number(parts[2]))
      if (!appeal) return sendJson(res, 404, { message: '申诉不存在' })
      const action = parts[3]
      if (action === 'handle') {
        appeal.status = body.status || 'RESOLVED'
        appeal.adminFeedback = body.feedback || '已处理'
      } else if (action === 'assign') {
        const arb = getUserByUid(body.arbitratorId)
        appeal.arbitratorId = body.arbitratorId
        appeal.arbitratorName = arb?.realName || arb?.nickname || body.arbitratorId
        appeal.status = 'PROCESSING'
      } else if (action === 'arbitrate') {
        appeal.status = 'RESOLVED'
        appeal.adminFeedback = body.reason || '仲裁复核完成'
      }
      return sendJson(res, 200, appeal)
    }
    if (route.match(/^\/appeals\/remind\/(\d+)$/) && method === 'POST') {
      return sendJson(res, 200, { message: '已提醒队长发起申诉' })
    }

    // --- NOTIFICATIONS ---
    if (route === '/notifications' && method === 'GET') {
      return sendJson(res, 200, state.notifications.filter((n) => n.userId === viewer.uid))
    }
    if (route === '/notifications/unread-count' && method === 'GET') {
      return sendJson(res, 200, state.notifications.filter((n) => n.userId === viewer.uid && !n.read).length)
    }
    if (route === '/notifications/read-all' && method === 'PUT') {
      state.notifications.forEach((n) => {
        if (n.userId === viewer.uid) n.read = true
      })
      return sendJson(res, 200, { message: 'ok' })
    }
    if (route.match(/^\/notifications\/(\d+)\/read$/) && method === 'PUT') {
      const id = Number(route.split('/')[2])
      const n = state.notifications.find((item) => item.id === id)
      if (n) n.read = true
      return sendJson(res, 200, { message: 'ok' })
    }
    if (route === '/notifications/batch' && method === 'DELETE') {
      const ids = new Set(Array.isArray(body) ? body.map(Number) : [])
      state.notifications = state.notifications.filter((n) => !ids.has(n.id))
      return sendJson(res, 200, { message: 'ok' })
    }
    if (route.match(/^\/notifications\/(\d+)$/) && method === 'DELETE') {
      const id = Number(route.split('/')[2])
      state.notifications = state.notifications.filter((n) => n.id !== id)
      return sendJson(res, 200, { message: 'ok' })
    }

    // --- FRIENDS ---
    if (route === '/friends/list' && method === 'GET') {
      const friendUids = state.friendships
        .filter((f) => f.status === 'ACCEPTED' && (f.requesterId === viewer.uid || f.addresseeId === viewer.uid))
        .map((f) => (f.requesterId === viewer.uid ? f.addresseeId : f.requesterId))
      return sendJson(res, 200, friendUids.map(getUserByUid).filter(Boolean).map((u) => serializeUserProfile(u, viewer.uid)))
    }
    if (route === '/friends/requests' && method === 'GET') {
      const pending = state.friendships
        .filter((f) => f.status === 'PENDING' && f.addresseeId === viewer.uid)
        .map((f) => ({
          id: f.id,
          requester: serializeUserProfile(getUserByUid(f.requesterId) || state.users[0], viewer.uid),
          message: f.message,
          createTime: f.createTime,
          status: f.status
        }))
      return sendJson(res, 200, pending)
    }
    if (route === '/friends/recommendations' && method === 'GET') {
      const exclude = new Set([viewer.uid])
      state.friendships.forEach((f) => {
        if (f.requesterId === viewer.uid) exclude.add(f.addresseeId)
        if (f.addresseeId === viewer.uid) exclude.add(f.requesterId)
      })
      const recs = state.users
        .filter((u) => !exclude.has(u.uid) && u.roles.includes('ROLE_STUDENT'))
        .slice(0, 5)
        .map((u, idx) => ({
          ...serializeUserProfile(u, viewer.uid),
          matchScore: 89 - idx * 5,
          matchReason: '同院系或能力标签互补，适合作为竞赛搭档'
        }))
      return sendJson(res, 200, recs)
    }
    if (route.match(/^\/friends\/status\/([^/]+)$/) && method === 'GET') {
      const uid = decodeURIComponent(route.split('/')[3])
      const target = getUserByUid(uid)
      return sendJson(res, 200, target ? serializeUserProfile(target, viewer.uid).friendshipStatus : 'NONE')
    }
    if (route.match(/^\/friends\/request\/([^/]+)$/) && method === 'POST') {
      const targetUid = decodeURIComponent(route.split('/')[3])
      state.friendships.push({
        id: nextId(),
        requesterId: viewer.uid,
        addresseeId: targetUid,
        status: 'PENDING',
        message: params.get('message') || '你好，希望加为好友交流竞赛！',
        createTime: nowIso()
      })
      return sendJson(res, 200, { message: '好友请求已发送' })
    }
    if (route.match(/^\/friends\/respond\/(\d+)$/) && method === 'POST') {
      const reqId = Number(route.split('/')[3])
      const rel = state.friendships.find((f) => f.id === reqId)
      if (rel) rel.status = params.get('accept') === 'true' ? 'ACCEPTED' : 'REJECTED'
      return sendJson(res, 200, { message: '已处理好友请求' })
    }

    // --- CHAT ---
    if (route === '/chat/contacts' && method === 'GET') {
      const contacts = []
      state.chatGroups
        .filter((g) => g.members.includes(viewer.uid))
        .forEach((g) => {
          const msgs = state.chatMessages.filter((m) => m.groupId === g.id)
          const last = msgs[msgs.length - 1]
          contacts.push({
            uid: String(g.id),
            nickname: g.name,
            avatar: g.avatar,
            roles: [],
            lastMessage: last ? last.content : '暂无消息',
            lastMessageTime: last ? last.createTime : nowIso(),
            unreadCount: msgs.filter((m) => !m.isRead && m.senderId !== viewer.uid).length,
            type: 'GROUP',
            creatorId: g.creatorId,
            teamId: g.teamId,
            isTop: true,
            isMuted: false,
            isBlocked: false
          })
        })
      const friendUids = state.friendships
        .filter((f) => f.status === 'ACCEPTED' && (f.requesterId === viewer.uid || f.addresseeId === viewer.uid))
        .map((f) => (f.requesterId === viewer.uid ? f.addresseeId : f.requesterId))
      friendUids.forEach((fuid) => {
        const u = getUserByUid(fuid)
        if (!u) return
        const msgs = state.chatMessages.filter(
          (m) =>
            !m.groupId &&
            ((m.senderId === viewer.uid && m.receiverId === fuid) || (m.senderId === fuid && m.receiverId === viewer.uid))
        )
        const last = msgs[msgs.length - 1]
        contacts.push({
          uid: u.uid,
          nickname: u.realName || u.nickname,
          avatar: u.avatar,
          roles: u.roles,
          lastMessage: last ? last.content : '点击开始对话（演示模式）',
          lastMessageTime: last ? last.createTime : u.lastLoginTime,
          unreadCount: msgs.filter((m) => !m.isRead && m.senderId !== viewer.uid).length,
          lastLoginTime: u.lastLoginTime,
          type: 'USER',
          isTop: false,
          isMuted: false,
          isBlocked: false
        })
      })
      return sendJson(res, 200, contacts)
    }
    if (route === '/chat/unread-count' && method === 'GET') {
      const count = state.chatMessages.filter((m) => !m.isRead && m.receiverId === viewer.uid).length
      return sendJson(res, 200, count)
    }
    if (route.match(/^\/chat\/history\/group\/(\d+)$/) && method === 'GET') {
      const gid = Number(route.split('/')[4])
      return sendJson(res, 200, state.chatMessages.filter((m) => m.groupId === gid).map(serializeChatMessage))
    }
    if (route.match(/^\/chat\/history\/([^/]+)$/) && method === 'GET') {
      const otherUid = decodeURIComponent(route.split('/')[3])
      const msgs = state.chatMessages.filter(
        (m) =>
          !m.groupId &&
          ((m.senderId === viewer.uid && m.receiverId === otherUid) || (m.senderId === otherUid && m.receiverId === viewer.uid))
      )
      return sendJson(res, 200, msgs.map(serializeChatMessage))
    }
    if (route === '/chat/send' && method === 'POST') {
      const created = {
        id: nextId(),
        senderId: viewer.uid,
        receiverId: body.groupId ? null : body.receiverId || null,
        groupId: body.groupId ? Number(body.groupId) : null,
        content: String(body.content || ''),
        createTime: nowIso(),
        isRead: true,
        isRecalled: false,
        replyToId: body.replyToId || null
      }
      state.chatMessages.push(created)
      return sendJson(res, 200, serializeChatMessage(created))
    }
    if (route.match(/^\/chat\/recall\/(\d+)$/) && method === 'POST') {
      const m = state.chatMessages.find((item) => item.id === Number(route.split('/')[3]))
      if (m) m.isRecalled = true
      return sendJson(res, 200, { message: '已撤回' })
    }
    if (route.match(/^\/chat\/read\/([^/]+)$/) && method === 'POST') {
      const cid = decodeURIComponent(route.split('/')[3])
      const type = params.get('type') || 'USER'
      state.chatMessages.forEach((m) => {
        if (type === 'GROUP' && String(m.groupId) === cid) m.isRead = true
        if (type === 'USER' && m.senderId === cid && m.receiverId === viewer.uid) m.isRead = true
      })
      return sendJson(res, 200, { message: 'ok' })
    }
    if (route.match(/^\/chat\/group\/members\/(\d+)$/) && method === 'GET') {
      const gid = Number(route.split('/')[4])
      const g = state.chatGroups.find((item) => item.id === gid)
      const list = (g?.members || []).map(getUserByUid).filter(Boolean).map((u) => ({
        uid: u.uid,
        nickname: u.realName || u.nickname,
        avatar: u.avatar,
        roles: u.roles,
        role: g.creatorId === u.uid ? 'OWNER' : 'MEMBER'
      }))
      return sendJson(res, 200, list)
    }
    if (route.startsWith('/chat/group/') || route.startsWith('/chat/settings/')) {
      return sendJson(res, 200, { message: '演示模式群组/会话设置已更新' })
    }

    // --- AI ASSISTANT ---
    if (route === '/ai-assistant/suggested-questions' && method === 'GET') {
      return sendJson(res, 200, {
        mode: 'CONSULT',
        questions: [
          { label: '适合我的竞赛推荐', prompt: '结合我的技能标签推荐适合参加的竞赛', contextTag: 'competition' },
          { label: '如何补齐队伍技能缺口', prompt: '分析当前队伍缺少哪些能力并给出组队建议', contextTag: 'team' },
          { label: '能力画像优化建议', prompt: '请根据我的技能画像给出提升建议', contextTag: 'profile' }
        ]
      })
    }
    if (route === '/ai-assistant/profile-analysis' && method === 'GET') {
      const tp = buildTagProfile(viewer)
      const names = tp.selectedCapabilities.map((c) => c.name)
      return sendJson(res, 200, {
        summary: `演示模式画像分析：${viewer.realName || viewer.nickname} 当前已点亮 ${names.length} 项核心能力标签（${names.join('、') || '待完善'}），在软件工程与智能应用类竞赛中具备良好基础。`,
        responseSource: 'FALLBACK',
        degraded: true,
        warning: '演示模式：当前使用内置规则降级引擎（未配置外部 LLM API Key）',
        assistantUid: 'SYS_AST_99',
        strengths: names.length ? names : ['具备跨专业协作潜力'],
        weaknesses: ['建议补充数据可视化或产品表达相关能力标签'],
        suggestedTags: tp.recommendedCapabilities.map((c) => c.name),
        suitableCompetitionTypes: ['学科竞赛', '创意实践'],
        profileCompletionSuggestions: ['补充个人简介与项目履历', '在招募广场关联所需能力标签以提升推荐精准度'],
        references: [{ type: 'COMPETITION', id: '101', title: '2026年校级全栈协同开发赛', url: '/competition/101' }]
      })
    }
    if (route === '/ai-assistant/team-suggestions' && method === 'GET') {
      return sendJson(res, 200, {
        teamId: 511,
        recruitmentId: 2,
        summary: '演示模式组队建议：当前队伍后端与算法能力较强，建议优先补充 Vue3 前端交互与 UI 设计方向队友，实现前后端完整闭环。',
        responseSource: 'FALLBACK',
        degraded: true,
        warning: '演示模式：当前使用内置规则降级引擎',
        assistantUid: 'SYS_AST_99',
        missingSkills: ['Vue3', 'UI设计', '项目管理'],
        nextSteps: ['前往招募广场发布缺口技能需求', '邀请匹配度靠前的候选同学加入队伍'],
        references: [{ type: 'RECRUITMENT', id: '2', title: '星河架构组招募需求', url: '/recruitments' }],
        recommendations: state.users
          .filter((u) => ['2024013002', '2024013106'].includes(u.uid))
          .map((u, i) => ({
            user: serializeUserProfile(u, viewer.uid),
            matchScore: 94 - i * 4,
            matchReasons: ['精准补位团队缺失的 Vue3 / UI设计 技能']
          }))
      })
    }
    if (route === '/ai-assistant/chat' && method === 'POST') {
      const msg = String(body.message || '')
      return sendJson(res, 200, {
        reply: `【演示模式 · 内置规则助手】收到您的问题：“${msg || '竞赛咨询'}”。当前在线演示版未配置外部大模型 API Key，已按 SCMS 原生降级策略切换为规则回答：建议优先关注报名中的《2026年校级全栈协同开发赛》，并可在「招募广场」与「个人资料」页体验余弦相似度匹配与能力雷达图。`,
        mode: body.mode || 'CONSULT',
        responseSource: 'FALLBACK',
        degraded: true,
        warning: '演示模式：规则降级回复（无外部 LLM 密钥）',
        assistantUid: 'SYS_AST_99',
        references: [
          { type: 'COMPETITION', id: '101', title: '2026年校级全栈协同开发赛', description: '当前处于报名阶段', url: '/competition/101' }
        ],
        suggestions: ['查看报名中竞赛', '前往招募广场寻找队友', '查看我的能力画像'],
        modelName: 'demo-rule-fallback'
      })
    }

    // --- STATISTICS ---
    if (route === '/statistics/overview' && method === 'GET') {
      return sendJson(res, 200, {
        totalUsers: state.users.length,
        totalCompetitions: state.competitions.length,
        totalTeams: state.teams.length,
        totalWorks: state.works.length
      })
    }
    if (route === '/statistics/charts' && method === 'GET') {
      return sendJson(res, 200, {
        competitionTrend: { '2026-01': 1, '2026-02': 2, '2026-03': 3, '2026-04': 4 },
        collegeDistribution: { '计算机学院': 8, '信息工程学院': 3, '创新创业中心': 2 },
        awardDistribution: { '一等奖': 3, '二等奖': 3, '三等奖': 2 },
        crossMajorAnalysis: { '跨专业队伍': 4, '单专业队伍': 2 }
      })
    }
    if (route === '/statistics/insights' && method === 'GET') {
      return sendJson(res, 200, {
        seniorPresenceRate: 0.67,
        avgSkillCount: 2.6,
        avgTeamSize: 3.1,
        crossMajorRate: 0.67,
        winningTeamSampleSize: 6,
        successFactors: { '跨专业互补': 0.88, '技能缺口覆盖率': 0.92, '导师参与率': 0.95, '早期版本迭代': 0.81 }
      })
    }

    return sendJson(res, 404, { message: `演示接口未定义: ${method} ${pathname}` })
  })()
}

function serveStatic(req, res, urlObj) {
  const safePath = path.normalize(decodeURIComponent(urlObj.pathname)).replace(/^(\.\.[/\\])+/, '')
  let filePath = path.join(PUBLIC_DIR, safePath === '/' ? 'index.html' : safePath)

  if (!filePath.startsWith(PUBLIC_DIR)) {
    res.writeHead(403)
    res.end('Forbidden')
    return
  }

  fs.stat(filePath, (err, stats) => {
    if (err || !stats.isFile()) {
      // SPA history fallback for frontend routes
      filePath = path.join(PUBLIC_DIR, 'index.html')
    }

    fs.readFile(filePath, (readErr, data) => {
      if (readErr) {
        res.writeHead(500, { 'Content-Type': 'text/plain; charset=utf-8' })
        res.end('SCMS demo frontend bundle missing')
        return
      }
      const ext = path.extname(filePath).toLowerCase()
      const headers = {
        'Content-Type': MIME_TYPES[ext] || 'application/octet-stream',
        'Cache-Control': filePath.includes(`${path.sep}assets${path.sep}`)
          ? 'public, max-age=31536000, immutable'
          : 'no-cache'
      }
      res.writeHead(200, headers)
      res.end(data)
    })
  })
}

export function handleDemoRequest(req, res) {
  const urlObj = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`)

  if (urlObj.pathname === '/healthz') {
    return sendJson(res, 200, { status: 'ok', mode: 'demo' })
  }

  if (urlObj.pathname.startsWith('/api/')) {
    return handleApi(req, res, urlObj).catch((err) => {
      console.error('Demo API error:', err)
      sendJson(res, 500, { message: '演示服务内部错误' })
    })
  }

  return serveStatic(req, res, urlObj)
}

export function createDemoServer() {
  return http.createServer(handleDemoRequest)
}

const isMainModule =
  process.argv[1] && path.resolve(process.argv[1]) === path.resolve(__filename)

if (isMainModule) {
  const server = createDemoServer()
  server.listen(PORT, '0.0.0.0', () => {
    console.log(`SCMS Demo Server listening on http://0.0.0.0:${PORT}`)
  })
}

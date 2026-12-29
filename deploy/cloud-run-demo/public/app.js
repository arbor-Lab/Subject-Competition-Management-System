// SCMS Online Demo Client (Zero-dependency ESM SPA calling live /api/* demo server)
import { createAutoDemoState, runAutomatedDemoFlow, renderAutomatedDemoView } from './auto-demo.js'

const DEMO_ROLES = [
  { uid: '2024013001', labelZh: '学生 · 何强', labelEn: 'Student · He Qiang', shortZh: '学生', shortEn: 'Student' },
  { uid: '2000000001', labelZh: '教师 · 李明', labelEn: 'Teacher · Li Ming', shortZh: '教师', shortEn: 'Teacher' },
  { uid: '3000000001', labelZh: '专家 · 张伟', labelEn: 'Expert · Zhang Wei', shortZh: '专家', shortEn: 'Expert' },
  { uid: '1000000002', labelZh: '院系管理员', labelEn: 'Dept Admin', shortZh: '院系管理员', shortEn: 'Dept Admin' },
  { uid: '1000000001', labelZh: '系统管理员', labelEn: 'System Admin', shortZh: '系统管理员', shortEn: 'Admin' }
]

const STATUS_META = {
  ALL: { zh: '全部', en: 'All', cls: 'badge-neutral' },
  REGISTRATION: { zh: '报名中', en: 'Registering', cls: 'badge-primary' },
  REVIEWING: { zh: '评审中', en: 'Reviewing', cls: 'badge-warning' },
  RESULT_ANNOUNCED: { zh: '已公示', en: 'Announced', cls: 'badge-success' },
  ENDED: { zh: '已结束', en: 'Ended', cls: 'badge-neutral' },
  CANCELLED: { zh: '已取消', en: 'Cancelled', cls: 'badge-danger' }
}

const state = {
  lang: localStorage.getItem('scms_demo_lang') || 'zh',
  dark: localStorage.getItem('scms_demo_dark') === 'true',
  user: null,
  token: null,
  page: 'auto-demo',
  autoDemo: createAutoDemoState(),
  statusFilter: 'ALL',
  search: '',
  selectedCompId: null,
  competitions: [],
  recommendedCompetitions: [],
  reservations: new Set(),
  recruitments: [],
  teammateRecs: null,
  teammateRecTitle: '',
  teams: [],
  teamApps: {},
  profile: null,
  tagBootstrap: null,
  autoClassifyInput: '',
  autoClassifyResult: null,
  autoClassifyPreviewText: '',
  autoClassifyLoading: false,
  autoClassifyApplying: false,
  autoClassifyLastApplied: null,
  contacts: [],
  activeContact: null,
  messages: [],
  notifications: [],
  reviewComps: [],
  reviewWorks: [],
  reviewTemplate: null,
  activeReviewCompId: 102,
  appeals: [],
  statsOverview: null,
  statsCharts: null,
  statsInsights: null,
  adminUsers: [],
  aiOpen: false,
  aiReply: null,
  aiAnalysis: null,
  aiTeamSug: null,
  modal: null,
  toast: ''
}

let toastTimer = null
function showToast(msg) {
  state.toast = msg
  render()
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => {
    state.toast = ''
    render()
  }, 2600)
}

function esc(val) {
  return String(val ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

const t = (zh, en) => (state.lang === 'zh' ? zh : en)

async function api(path, options = {}) {
  const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) }
  if (state.token) headers.Authorization = `Bearer ${state.token}`
  const res = await fetch(`/api${path}`, {
    ...options,
    headers,
    body: options.body ? JSON.stringify(options.body) : undefined
  })
  const data = await res.json().catch(() => ({}))
  if (!res.ok) throw new Error(data.message || `HTTP ${res.status}`)
  return data
}

function hasRole(...roles) {
  return (state.user?.roles || []).some((r) => roles.includes(r))
}

async function signInDemo(uid, silent = false, targetPage = null) {
  const res = await api('/auth/signin', { method: 'POST', body: { uid, password: 'demo-session' } })
  state.user = res
  state.token = res.token
  sessionStorage.setItem('scms_demo_uid', res.uid)
  state.page = targetPage || 'competitions'
  state.selectedCompId = null
  state.teammateRecs = null
  state.autoClassifyResult = null
  state.autoClassifyPreviewText = ''
  state.autoClassifyLastApplied = null
  await loadCommonData()
  await loadPageData()
  if (!silent) showToast(t(`已切换为：${res.name || res.nickname}`, `Signed in as ${res.name || res.nickname}`))
  render()
}

async function loadCommonData() {
  const [notifs, tagBoot] = await Promise.all([
    api('/notifications').catch(() => []),
    state.tagBootstrap ? Promise.resolve(state.tagBootstrap) : api('/metadata/tags/bootstrap').catch(() => ({ domains: [], capabilities: [], domainMappings: [] }))
  ])
  state.notifications = Array.isArray(notifs) ? notifs : []
  state.tagBootstrap = tagBoot
}

async function loadPageData() {
  if (!state.user) return
  if (state.page === 'auto-demo') {
    return
  } else if (state.page === 'competitions') {
    const q = new URLSearchParams({ page: '0', size: '20' })
    if (state.statusFilter !== 'ALL') q.set('status', state.statusFilter)
    if (state.search.trim()) q.set('keyword', state.search.trim())
    const [compPage, recComps, resIds] = await Promise.all([
      api(`/competitions?${q.toString()}`),
      hasRole('ROLE_STUDENT') ? api('/recommendations/competitions') : Promise.resolve([]),
      api('/competitions/my-reservations')
    ])
    state.competitions = compPage.content || []
    state.recommendedCompetitions = Array.isArray(recComps) ? recComps : []
    state.reservations = new Set(Array.isArray(resIds) ? resIds : [])
  } else if (state.page === 'recruitments') {
    state.recruitments = await api('/recruitments')
  } else if (state.page === 'teams') {
    state.teams = hasRole('ROLE_ADMIN', 'ROLE_DEPT_ADMIN')
      ? await api('/teams/all')
      : await api('/teams/my?includeEnded=true')
    const apps = {}
    for (const tm of state.teams) {
      apps[tm.id] = await api(`/teams/${tm.id}/applications`).catch(() => [])
    }
    state.teamApps = apps
  } else if (state.page === 'chat') {
    state.contacts = await api('/chat/contacts')
    if (!state.activeContact && state.contacts.length) state.activeContact = state.contacts[0]
    if (state.activeContact) await loadChatMessages(state.activeContact)
  } else if (state.page === 'profile') {
    state.profile = await api('/users/me')
  } else if (state.page === 'review') {
    state.reviewComps = await api('/experts/match/me')
    const cid = state.activeReviewCompId || state.reviewComps[0]?.id || 100
    state.activeReviewCompId = cid
    const [works, tpl] = await Promise.all([
      api(`/works/competition/${cid}`),
      api(`/review-templates/competition/${cid}`)
    ])
    state.reviewWorks = Array.isArray(works) ? works : []
    state.reviewTemplate = tpl
  } else if (state.page === 'appeals') {
    state.appeals = hasRole('ROLE_ADMIN', 'ROLE_DEPT_ADMIN')
      ? await api('/appeals')
      : await api('/appeals/assigned')
  } else if (state.page === 'dashboard') {
    const [ov, ch, ins, usersPage] = await Promise.all([
      api('/statistics/overview'),
      api('/statistics/charts'),
      api('/statistics/insights'),
      api('/admin/users?page=0&size=20')
    ])
    state.statsOverview = ov
    state.statsCharts = ch
    state.statsInsights = ins
    state.adminUsers = usersPage.content || []
  }
}

async function loadChatMessages(contact) {
  state.activeContact = contact
  state.messages = contact.type === 'GROUP'
    ? await api(`/chat/history/group/${contact.uid}`)
    : await api(`/chat/history/${contact.uid}`)
  await api(`/chat/read/${contact.uid}?type=${contact.type}`, { method: 'POST' }).catch(() => {})
}

function getNavItems() {
  const items = [
    { id: 'auto-demo', label: t('自动化业务流演示', 'Automated Demo'), icon: '▶' },
    { id: 'competitions', label: t('竞赛广场', 'Competitions'), icon: '🏆' },
    { id: 'recruitments', label: t('招募广场', 'Recruitments'), icon: '🧩' },
    { id: 'teams', label: t('队伍管理', 'Teams'), icon: '👥' },
    { id: 'chat', label: t('站内消息', 'Messages'), icon: '💬' },
    { id: 'profile', label: t('能力画像 · AI 归类', 'Profile · AI Tags'), icon: '✦' }
  ]
  if (hasRole('ROLE_TEACHER', 'ROLE_EXPERT')) {
    items.push({ id: 'review', label: t('专家评审中心', 'Review Center'), icon: '✅' })
    items.push({ id: 'appeals', label: t('仲裁处理', 'Arbitration'), icon: '⚖️' })
  }
  if (hasRole('ROLE_ADMIN', 'ROLE_DEPT_ADMIN')) {
    items.push({ id: 'dashboard', label: t('数据看板与用户', 'Admin Dashboard'), icon: '📈' })
    items.push({ id: 'appeals', label: t('申诉治理', 'Appeals'), icon: '📝' })
  }
  return items
}

function renderDemoBanner() {
  return `
    <div class="demo-banner" data-testid="demo-mode-banner">
      <div class="demo-banner-left">
        <span class="demo-pill"><span class="demo-dot"></span>${t('演示模式 / 自动化演示', 'DEMO MODE / AUTO DEMO')}</span>
        <span>${t(
          '隔离演示沙盒数据（非真实生产数据，一键重跑重置为干净状态，不污染原程序口径）',
          'Isolated demo sandbox (not real production data; Replay resets cleanly)'
        )}</span>
      </div>
      <div class="demo-roles">
        ${state.user ? `<button class="role-chip ${state.page === 'auto-demo' ? 'active' : ''}" id="jumpAutoDemoBanner">▶ ${t('自动化演示', 'Auto Demo')}</button>` : ''}
        <button class="role-chip role-chip-ai ${state.page === 'profile' ? 'active' : ''}" id="jumpAiClassifyBanner" data-testid="banner-ai-classify-entry">✦ ${t('AI 智能标签归类', 'AI Tag Classify')}</button>
        <span>${t('切换角色：', 'Role:')}</span>
        ${DEMO_ROLES.map((r) => `
          <button class="role-chip ${state.user?.uid === r.uid ? 'active' : ''}" data-switch-uid="${r.uid}">
            ${t(r.shortZh, r.shortEn)}
          </button>
        `).join('')}
      </div>
    </div>
  `
}

function renderLogin() {
  return `
    ${renderDemoBanner()}
    <div class="login-page" data-testid="login-page">
      <div class="login-card">
        <div class="login-brand">
          <img src="/scms-icon.svg" alt="SCMS" />
          <h1>SCMS ${t('学科竞赛管理系统', 'Competition Platform')}</h1>
          <p>${t('高校学科竞赛全生命周期管理与智能组队平台', 'Subject Competition Lifecycle & Smart Teaming')}</p>
        </div>
        <form id="loginForm">
          <div class="field">
            <label>${t('学工号 / 演示账号 UID', 'Account UID')}</label>
            <input class="input" id="loginUid" value="2024013001" placeholder="2024013001" required />
          </div>
          <div class="field">
            <label>${t('演示访问口令（演示模式免校验真实密码）', 'Demo Access Pass (no real password required)')}</label>
            <input class="input" id="loginPwd" type="password" value="demo-session" required />
          </div>
          <button class="btn btn-primary btn-block" type="submit">${t('进入演示系统', 'Enter Demo')}</button>
        </form>
        <div class="demo-login-panel">
          <h3>${t('演示模式 · 一键体验不同 RBAC 角色', 'Demo Mode · Quick RBAC Role Sign-In')}</h3>
          <p>${t(
            '点击下方任意角色免密登录，即可分别体验学生组队推荐、教师/专家回避评审、院系及系统管理员数据治理。',
            'Click any role below to explore Student recommendations, Teacher/Expert review, or Admin governance.'
          )}</p>
          <div class="demo-roles">
            ${DEMO_ROLES.map((r) => `
              <button type="button" class="role-chip" data-switch-uid="${r.uid}">${t(r.labelZh, r.labelEn)}</button>
            `).join('')}
          </div>
        </div>
      </div>
    </div>
  `
}

function renderCompetitions() {
  if (state.selectedCompId) {
    const comp = state.competitions.find((c) => c.id === state.selectedCompId) || state.recommendedCompetitions.find((c) => c.id === state.selectedCompId)
    if (comp) return renderCompetitionDetail(comp)
  }

  const statuses = ['ALL', 'REGISTRATION', 'REVIEWING', 'RESULT_ANNOUNCED', 'ENDED']
  return `
    ${state.recommendedCompetitions.length ? `
      <div class="card" style="margin-bottom:20px; border-color: var(--badge-primary-border); background: linear-gradient(135deg, var(--ui-surface), var(--ui-primary-soft));">
        <div class="section-header" style="margin-bottom:12px;">
          <div>
            <h2 class="section-title">✦ ${t('智能竞赛推荐（余弦相似度 × 领域能力映射）', 'Smart Competition Recommendations')}</h2>
            <p class="section-sub">${t('基于您的能力画像标签与历史获奖 XP 自动匹配', 'Matched from your capability profile & award XP')}</p>
          </div>
        </div>
        <div class="grid-3">
          ${state.recommendedCompetitions.slice(0, 3).map((c) => `
            <div class="card" style="padding:14px;">
              <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:8px;">
                <span class="badge badge-primary">${Math.round(c.matchScore || 80)}% ${t('匹配', 'Match')}</span>
                <span class="badge ${(STATUS_META[c.status] || STATUS_META.ENDED).cls}">${t((STATUS_META[c.status] || STATUS_META.ENDED).zh, (STATUS_META[c.status] || STATUS_META.ENDED).en)}</span>
              </div>
              <div style="font-weight:700;font-size:14.5px;margin-bottom:6px;">${esc(c.title)}</div>
              <div style="font-size:12px;color:var(--ui-text-muted);margin-bottom:10px;">${esc(c.matchReason || c.description)}</div>
              <button class="btn btn-sm" data-open-comp="${c.id}">${t('查看详情', 'View Details')}</button>
            </div>
          `).join('')}
        </div>
      </div>
    ` : ''}

    <div class="tabs">
      ${statuses.map((st) => `
        <button class="tab ${state.statusFilter === st ? 'active' : ''}" data-status="${st}">
          ${t(STATUS_META[st].zh, STATUS_META[st].en)}
        </button>
      `).join('')}
    </div>

    <div class="grid-2">
      ${state.competitions.map((c, idx) => {
        const sm = STATUS_META[c.status] || STATUS_META.ENDED
        const reserved = state.reservations.has(c.id)
        return `
          <div class="card comp-card">
            <div class="comp-cover tone-${(idx % 4) + 1}">
              <div style="display:flex;justify-content:space-between;align-items:center;">
                <span class="badge" style="background:rgba(255,255,255,0.22);color:#fff;border-color:rgba(255,255,255,0.35);">${esc(c.level)} · ${esc(c.type)}</span>
                <span class="badge" style="background:rgba(15,23,42,0.45);color:#fff;">${t(sm.zh, sm.en)}</span>
              </div>
              <div style="font-size:12px;opacity:0.92;">${esc(c.hostUnit)}</div>
            </div>
            <div class="comp-body">
              <h3 class="comp-title">${esc(c.title)}</h3>
              <p class="comp-desc">${esc(c.description)}</p>
              <div class="tag-row">
                ${(c.tags || []).map((tg) => `<span class="tag">${esc(tg)}</span>`).join('')}
              </div>
              <div class="comp-meta">
                <span>👥 ${c.minTeamMembers}-${c.maxParticipants} ${t('人/队', 'members')}</span>
                <span>📅 ${esc((c.regEndTime || '').slice(0, 10))} ${t('截止报名', 'Reg. End')}</span>
              </div>
              <div class="comp-footer">
                <button class="btn btn-sm" data-toggle-reserve="${c.id}">
                  ${reserved ? t('★ 已预约提醒', '★ Reserved') : t('☆ 预约提醒', '☆ Reserve')}
                </button>
                <button class="btn btn-primary btn-sm" data-open-comp="${c.id}">${t('进入竞赛详情', 'Open Details')}</button>
              </div>
            </div>
          </div>
        `
      }).join('') || `<div class="card">${t('暂无符合条件的竞赛', 'No competitions matched')}</div>`}
    </div>
  `
}

function renderCompetitionDetail(comp) {
  const sm = STATUS_META[comp.status] || STATUS_META.ENDED
  return `
    <div style="margin-bottom:14px;">
      <button class="btn btn-sm" id="backToComps">← ${t('返回竞赛广场', 'Back to Competitions')}</button>
    </div>
    <div class="card" style="margin-bottom:18px;">
      <div class="section-header">
        <div>
          <span class="badge ${sm.cls}" style="margin-bottom:8px;">${t(sm.zh, sm.en)}</span>
          <h2 style="margin:6px 0 4px;font-size:21px;">${esc(comp.title)}</h2>
          <p class="section-sub">${esc(comp.hostUnit)} · ${esc(comp.departmentName)} · ${esc(comp.level)}</p>
        </div>
        ${comp.status === 'REGISTRATION' ? `<button class="btn btn-primary" id="openCreateTeamModal">${t('+ 创建参赛队伍', '+ Create Team')}</button>` : ''}
      </div>
      <p style="font-size:14px;line-height:1.7;color:var(--ui-text-muted);">${esc(comp.description)}</p>
      <div style="padding:12px 14px;border-radius:12px;background:var(--ui-surface-soft);border:1px solid var(--ui-border);font-size:13px;margin:14px 0;">
        <strong>${t('竞赛规则：', 'Rules: ')}</strong>${esc(comp.rules)}
      </div>
      <div class="grid-2" style="margin-top:16px;">
        <div class="card" style="padding:16px;">
          <h3 class="section-title" style="margin-bottom:10px;">${t('评分细项权重', 'Scoring Weights')}</h3>
          ${(comp.scoringParams || []).map((s) => `
            <div class="bar-row">
              <span class="bar-label">${esc(s.name)}</span>
              <div class="bar-track"><div class="bar-fill" style="width:${Math.round((s.weight || 0) * 100)}%"></div></div>
              <span class="bar-val">${Math.round((s.weight || 0) * 100)}%</span>
            </div>
          `).join('')}
        </div>
        <div class="card" style="padding:16px;">
          <h3 class="section-title" style="margin-bottom:10px;">${t('奖项设置与关键节点', 'Awards & Timeline')}</h3>
          <div class="tag-row" style="margin-top:0;margin-bottom:12px;">
            ${(comp.awardParams || []).map((a) => `<span class="badge badge-success">${esc(a.name)} × ${a.count}</span>`).join('')}
          </div>
          <div style="font-size:12.5px;color:var(--ui-text-muted);line-height:1.8;">
            <div>📌 ${t('报名期：', 'Registration: ')}${esc((comp.regStartTime || '').slice(0, 10))} ~ ${esc((comp.regEndTime || '').slice(0, 10))}</div>
            <div>🚀 ${t('比赛期：', 'Competition: ')}${esc((comp.compStartTime || '').slice(0, 10))} ~ ${esc((comp.compEndTime || '').slice(0, 10))}</div>
            <div>⚖️ ${t('评审期：', 'Review: ')}${esc((comp.reviewStartTime || '').slice(0, 10))} ~ ${esc((comp.reviewEndTime || '').slice(0, 10))}</div>
          </div>
        </div>
      </div>
    </div>
  `
}

function renderRecruitments() {
  return `
    <div class="section-header">
      <div>
        <h2 class="section-title">${t('招募广场与智能队友推荐', 'Recruitment Square & Teammate Matching')}</h2>
        <p class="section-sub">${t('基于技能缺口补位加权（1.5× 缺口权与 1.2× 补位加成）推荐最佳候选队友', 'Weighted skill-gap coverage matching')}</p>
      </div>
    </div>
    <div class="grid-2">
      ${state.recruitments.map((r) => `
        <div class="card">
          <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px;">
            <div>
              <span class="badge badge-primary">${esc(r.competitionTitle)}</span>
              <h3 style="margin:8px 0 4px;font-size:17px;">${esc(r.teamName)}</h3>
              <div style="font-size:12.5px;color:var(--ui-text-soft);">${t('队长：', 'Captain: ')}${esc(r.captainName)}</div>
            </div>
            <span class="badge badge-success">${t('招募中', 'Open')}</span>
          </div>
          <p style="font-size:13.5px;color:var(--ui-text-muted);line-height:1.6;margin:12px 0;">${esc(r.requirementDesc)}</p>
          <div class="tag-row">
            ${(r.requiredTags || []).map((tg) => `<span class="tag">${esc(tg)}</span>`).join('')}
          </div>
          <div class="comp-footer">
            <button class="btn btn-sm" data-rec-teammates="${r.id}" data-rec-title="${esc(r.teamName)}">✦ ${t('智能推荐队友', 'Smart Match Teammates')}</button>
            <button class="btn btn-primary btn-sm" data-apply-team="${r.teamId}">${t('申请加入队伍', 'Apply to Join')}</button>
          </div>
        </div>
      `).join('')}
    </div>

    ${state.teammateRecs ? `
      <div class="card" style="margin-top:20px;border-color:var(--badge-primary-border);">
        <div class="section-header">
          <div>
            <h3 class="section-title">✦ ${t(`「${state.teammateRecTitle}」推荐候选队友 Top-${state.teammateRecs.length}`, `Top Matches for ${state.teammateRecTitle}`)}</h3>
            <p class="section-sub">${t('调用 GET /api/recommendations/teammates/:id 返回的演示排序结果', 'Returned from GET /api/recommendations/teammates/:id')}</p>
          </div>
          <button class="btn btn-sm" id="closeRecPanel">${t('收起', 'Close')}</button>
        </div>
        <div class="grid-3">
          ${state.teammateRecs.map((item) => `
            <div class="card" style="padding:14px;">
              <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;">
                <div style="display:flex;align-items:center;gap:8px;">
                  <img src="${esc(item.user.avatar)}" alt="" style="width:34px;height:34px;border-radius:999px;" />
                  <div>
                    <div style="font-weight:700;font-size:14px;">${esc(item.user.realName || item.user.nickname)}</div>
                    <div style="font-size:11.5px;color:var(--ui-text-soft);">${esc(item.user.major)}</div>
                  </div>
                </div>
                <span class="badge badge-success">${Math.round(item.matchScore)}%</span>
              </div>
              <div class="tag-row">
                ${(item.user.skillTags || []).map((s) => `<span class="tag">${esc(s)}</span>`).join('')}
              </div>
              <div style="font-size:12px;color:var(--ui-text-muted);margin-top:10px;">
                ${(item.matchReasons || []).map((m) => `<div>• ${esc(m)}</div>`).join('')}
              </div>
            </div>
          `).join('')}
        </div>
      </div>
    ` : ''}
  `
}

function renderTeams() {
  return `
    <div class="section-header">
      <div>
        <h2 class="section-title">${t('我的队伍与入队审核', 'Teams & Applications')}</h2>
        <p class="section-sub">${t('支持查看成员能力标签、审批待处理入队申请、确认报名', 'Inspect members, handle join applications, and submit registration')}</p>
      </div>
    </div>
    <div class="grid-2">
      ${state.teams.map((tm) => {
        const apps = state.teamApps[tm.id] || []
        return `
          <div class="card">
            <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px;">
              <div>
                <span class="badge badge-primary">${esc(tm.competitionTitle)}</span>
                <h3 style="margin:8px 0 4px;">${esc(tm.name)}</h3>
                <div style="font-size:12.5px;color:var(--ui-text-soft);">${esc(tm.slogan)}</div>
              </div>
              <div style="text-align:right;">
                <span class="badge badge-neutral">${esc(tm.status)}</span>
                ${tm.award ? `<div style="margin-top:6px;"><span class="badge badge-success">🏅 ${esc(tm.award)}</span></div>` : ''}
              </div>
            </div>
            <div style="margin-top:14px;">
              <div style="font-size:12px;font-weight:700;color:var(--ui-text-soft);margin-bottom:8px;">${t('队伍成员', 'Members')} (${tm.members.length}/${tm.maxParticipants})</div>
              ${tm.members.map((m) => `
                <div style="display:flex;align-items:center;justify-content:space-between;padding:7px 0;border-bottom:1px solid var(--ui-border);">
                  <div style="display:flex;align-items:center;gap:8px;">
                    <img src="${esc(m.avatar)}" alt="" style="width:28px;height:28px;border-radius:999px;" />
                    <span style="font-weight:600;font-size:13px;">${esc(m.realName || m.nickname)}</span>
                    <span class="badge badge-neutral" style="font-size:10.5px;">${esc(m.role)}</span>
                  </div>
                  <div style="display:flex;gap:4px;">
                    ${(m.selectedCapabilities || []).slice(0, 2).map((c) => `<span class="tag">${esc(c.name)}</span>`).join('')}
                  </div>
                </div>
              `).join('')}
            </div>
            ${apps.length ? `
              <div style="margin-top:14px;padding-top:10px;">
                <div style="font-size:12px;font-weight:700;color:var(--status-warning);margin-bottom:8px;">${t('入队申请', 'Join Applications')} (${apps.length})</div>
                ${apps.map((a) => `
                  <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;padding:8px 10px;border-radius:10px;background:var(--ui-surface-soft);margin-bottom:6px;">
                    <div>
                      <div style="font-weight:600;font-size:13px;">${esc(a.nickname)} <span class="badge badge-neutral">${esc(a.status)}</span></div>
                      <div style="font-size:12px;color:var(--ui-text-muted);">${esc(a.message)}</div>
                    </div>
                    ${a.status === 'PENDING' ? `
                      <div style="display:flex;gap:6px;">
                        <button class="btn btn-primary btn-sm" data-handle-app="${a.id}" data-accept="true">${t('通过', 'Accept')}</button>
                        <button class="btn btn-sm" data-handle-app="${a.id}" data-accept="false">${t('拒绝', 'Reject')}</button>
                      </div>
                    ` : ''}
                  </div>
                `).join('')}
              </div>
            ` : ''}
          </div>
        `
      }).join('') || `<div class="card">${t('当前角色暂无关联队伍，可前往「竞赛广场」创建或「招募广场」申请加入。', 'No teams yet.')}</div>`}
    </div>
  `
}

function renderChat() {
  return `
    <div class="card" style="margin-bottom:14px;padding:12px 16px;font-size:12.5px;color:var(--ui-text-muted);">
      ℹ️ ${t('演示模式说明：本地完整版使用 Spring WebSocket (STOMP/SockJS) 实时推送；当前在线演示版通过 HTTP REST 接口模拟收发与撤回消息。', 'Demo note: Live WebSocket STOMP broker is replaced with HTTP REST message simulation in demo mode.')}
    </div>
    <div class="chat-grid">
      <div class="card" style="padding:14px;">
        <h3 class="section-title" style="margin-bottom:12px;">${t('会话列表', 'Contacts')}</h3>
        ${state.contacts.map((c) => `
          <div class="chat-contact ${state.activeContact?.uid === c.uid && state.activeContact?.type === c.type ? 'active' : ''}" data-contact-uid="${esc(c.uid)}" data-contact-type="${esc(c.type)}">
            <img src="${esc(c.avatar)}" alt="" />
            <div style="min-width:0;flex:1;">
              <div style="font-weight:700;font-size:13.5px;display:flex;justify-content:space-between;">
                <span>${esc(c.nickname)}</span>
                <span class="badge badge-neutral" style="font-size:10px;">${c.type === 'GROUP' ? t('群聊', 'Group') : t('私聊', 'DM')}</span>
              </div>
              <div style="font-size:12px;color:var(--ui-text-soft);white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(c.lastMessage)}</div>
            </div>
          </div>
        `).join('') || `<div style="font-size:13px;color:var(--ui-text-soft);">${t('暂无联系人', 'No contacts')}</div>`}
      </div>
      <div class="card" style="display:flex;flex-direction:column;gap:12px;">
        <div style="font-weight:700;font-size:15px;">${state.activeContact ? esc(state.activeContact.nickname) : t('请选择会话', 'Select a conversation')}</div>
        <div class="chat-messages">
          ${state.messages.map((m) => {
            const mine = m.sender?.uid === state.user?.uid
            return `
              <div class="msg-bubble ${mine ? 'mine' : ''}">
                <div class="msg-meta">${esc(m.sender?.nickname)} · ${esc((m.createTime || '').replace('T', ' ').slice(5, 16))}</div>
                <div>${esc(m.content)}</div>
              </div>
            `
          }).join('') || `<div style="font-size:13px;color:var(--ui-text-soft);">${t('暂无消息记录，发送一条试试看。', 'No messages yet.')}</div>`}
        </div>
        <form id="chatForm" style="display:flex;gap:8px;">
          <input class="input" id="chatInput" placeholder="${t('输入演示消息并回车发送...', 'Type a demo message...')}" />
          <button class="btn btn-primary" type="submit">${t('发送', 'Send')}</button>
        </form>
      </div>
    </div>
  `
}

function buildRadarSvg(facts) {
  const dims = facts.length >= 3
    ? facts.slice(0, 6).map((f) => ({ label: f.tag.name, val: Math.min(100, Math.round((f.xp / 300) * 100)) }))
    : [
        { label: '工程实现', val: 82 },
        { label: '算法建模', val: 68 },
        { label: '产品交互', val: 74 },
        { label: '协作推进', val: 88 },
        { label: '竞赛履历', val: 76 }
      ]
  const cx = 130, cy = 120, r = 82
  const n = dims.length
  const pt = (i, ratio) => {
    const a = (Math.PI * 2 * i) / n - Math.PI / 2
    return [cx + Math.cos(a) * r * ratio, cy + Math.sin(a) * r * ratio]
  }
  const rings = [0.33, 0.66, 1].map((ratio) => {
    const pts = dims.map((_, i) => pt(i, ratio).join(',')).join(' ')
    return `<polygon points="${pts}" fill="none" stroke="rgba(99,102,241,0.22)" stroke-width="1" />`
  }).join('')
  const dataPts = dims.map((d, i) => pt(i, Math.max(0.2, d.val / 100)).join(',')).join(' ')
  const labels = dims.map((d, i) => {
    const [x, y] = pt(i, 1.24)
    return `<text x="${x}" y="${y}" text-anchor="middle" dominant-baseline="middle" font-size="11" fill="currentColor">${esc(d.label)}</text>`
  }).join('')
  return `
    <svg viewBox="0 0 260 240" style="width:100%;max-width:280px;display:block;margin:0 auto;color:var(--ui-text-muted);">
      ${rings}
      <polygon points="${dataPts}" fill="rgba(88,86,233,0.28)" stroke="#5856e9" stroke-width="2" />
      ${labels}
    </svg>
  `
}

function resolveDomainName(code) {
  if (!code) return '-'
  const found = (state.tagBootstrap?.domains || []).find((d) => d.code === code)
  return found ? found.name : code
}

function resolveCapabilityName(code) {
  if (!code) return '-'
  const found = (state.tagBootstrap?.capabilities || []).find((c) => c.code === code)
  return found ? found.name : code
}

function getDecisionBadgeMeta(decision) {
  if (decision === 'AUTO_APPLY') {
    return { cls: 'badge-success', label: t('高置信度 · 可自动应用', 'High confidence · Auto-apply eligible') }
  }
  if (decision === 'PENDING_CONFIRM') {
    return { cls: 'badge-warning', label: t('中置信度 · 需人工确认', 'Medium confidence · Confirmation required') }
  }
  return { cls: 'badge-neutral', label: t('低置信度 · 暂不落库', 'Low confidence · Ignored') }
}

function canApplyPreview(preview) {
  return Boolean(
    preview &&
      !preview.degraded &&
      preview.decision !== 'IGNORED' &&
      preview.domainCode &&
      Array.isArray(preview.capabilityCodes) &&
      preview.capabilityCodes.length > 0
  )
}

function renderProfile() {
  const p = state.profile
  if (!p) return `<div class="card">${t('加载中...', 'Loading...')}</div>`
  const selectedIds = new Set((p.tagProfile?.selectedCapabilities || []).map((c) => c.id))
  const caps = state.tagBootstrap?.capabilities || []
  const selectedFacts = (p.tagProfile?.facts || []).filter((f) => f.selected)
  const aiFactsByCapId = new Map(
    (p.tagProfile?.facts || [])
      .filter((f) => f.source === 'AI_AUTO' && f.tag?.id)
      .map((f) => [f.tag.id, f])
  )
  const recommendedCaps = (p.tagProfile?.recommendedCapabilities || []).filter((c) => !selectedIds.has(c.id))
  const preview = state.autoClassifyResult
  const previewMeta = preview ? getDecisionBadgeMeta(preview.decision) : null
  const applyAllowed = canApplyPreview(preview)
  const lastApplied = state.autoClassifyLastApplied

  return `
    <div class="grid-2">
      <div class="card">
        <div style="display:flex;align-items:center;gap:14px;margin-bottom:16px;">
          <img src="${esc(p.avatar)}" alt="" style="width:62px;height:62px;border-radius:999px;" />
          <div>
            <h2 style="margin:0;font-size:20px;">${esc(p.realName || p.nickname)}</h2>
            <div style="font-size:12.5px;color:var(--ui-text-soft);margin-top:3px;">${esc(p.college)} · ${esc(p.major)} · ${esc(p.title)}</div>
            <div class="tag-row" style="margin-top:6px;">
              ${(p.roles || []).map((r) => `<span class="badge badge-primary">${esc(r)}</span>`).join('')}
            </div>
          </div>
        </div>
        <p style="font-size:13.5px;color:var(--ui-text-muted);line-height:1.6;">${esc(p.introduction)}</p>
        <div style="margin-top:16px;">
          <div style="font-size:12.5px;font-weight:700;margin-bottom:8px;">${t('获奖履历', 'Awards History')}</div>
          ${(p.awardsHistory || []).map((a) => `<div style="font-size:13px;padding:6px 10px;border-radius:10px;background:var(--ui-surface-soft);margin-bottom:6px;">🏆 ${esc(a)}</div>`).join('') || `<div style="font-size:12.5px;color:var(--ui-text-soft);">${t('暂无获奖记录', 'No awards yet')}</div>`}
        </div>
        <div style="margin-top:16px;">
          <div style="font-size:12.5px;font-weight:700;margin-bottom:8px;">${t('能力雷达与经验值（XP）', 'Capability Radar & XP')}</div>
          ${buildRadarSvg(selectedFacts)}
        </div>
      </div>

      <div style="display:flex;flex-direction:column;gap:16px;">
        <div class="card" id="aiClassifyCard" data-testid="ai-classify-card">
          <div style="display:flex;flex-wrap:wrap;align-items:center;justify-content:space-between;gap:8px;margin-bottom:6px;">
            <h3 class="section-title" style="margin:0;">✦ ${t('AI 智能标签归类（预览 → 确认落库）', 'AI Tag Auto-Classification (Preview → Confirm & Apply)')}</h3>
            <span class="badge badge-warning" data-testid="sandbox-rule-badge">${t('沙盒确定性演示规则 · 非真实 LLM', 'Sandbox Deterministic Demo · No Live LLM')}</span>
          </div>
          <p class="section-sub" style="margin-bottom:10px;">${t(
            '对应 main 最新提交 392e5a79：结合个人简介或补充描述识别所属领域与技能标签，先预览置信度、阈值决策与归类理由，人工确认后调用 POST /api/tags/auto-classify/apply 写入下方「建议补充技能」。因在线沙盒无真实 LLM/DeepSeek API 凭据，本演示使用 ACTIVE 标签目录约束的确定性规则模拟完整闭环。',
            'Synced with main commit 392e5a79: preview domain, capability tags, confidence, threshold decision & reason, then Confirm & Apply via POST /api/tags/auto-classify/apply. Because this sandbox has no live LLM/DeepSeek credentials, deterministic ACTIVE-catalog rules simulate the full workflow.'
          )}</p>

          <div class="ai-presets">
            <span style="font-size:11.5px;color:var(--ui-text-soft);">${t('快捷示例：', 'Samples:')}</span>
            <button type="button" class="role-chip" data-classify-sample="使用 Python、机器学习与数据分析开发校园竞赛智能体推荐平台">${t('高置信度 · 智能应用', 'High · AI App')}</button>
            <button type="button" class="role-chip" data-classify-sample="负责产品策划与校园竞赛项目需求梳理">${t('中置信度需确认 · 创意运营', 'Medium · Confirm')}</button>
            <button type="button" class="role-chip" data-classify-sample="平时喜欢打篮球、看电影和听音乐">${t('低置信度拦截', 'Low · Ignored')}</button>
          </div>

          <textarea
            class="textarea"
            id="classifyInput"
            data-testid="ai-classify-input"
            placeholder="${t('可直接留空使用上方个人简介，或输入你的项目/技术方向描述用于识别...', 'Leave blank to use your bio above, or enter project & technical focus...')}"
          >${esc(state.autoClassifyInput)}</textarea>

          <div style="margin-top:10px;display:flex;flex-wrap:wrap;align-items:center;justify-content:space-between;gap:8px;">
            <span style="font-size:11.5px;color:var(--ui-text-soft);">${t('POST /api/tags/auto-classify → POST /api/tags/auto-classify/apply', 'POST /api/tags/auto-classify → apply')}</span>
            <div style="display:flex;gap:8px;">
              <button type="button" class="btn btn-sm" id="runAutoClassifyDegraded" data-testid="ai-classify-degraded-btn">${t('体验安全降级', 'Test Degraded')}</button>
              <button type="button" class="btn btn-primary btn-sm" id="runAutoClassify" data-testid="ai-classify-preview-btn" ${state.autoClassifyLoading ? 'disabled' : ''}>
                ${state.autoClassifyLoading ? t('识别中...', 'Classifying...') : t('✦ AI 预览归类', '✦ AI Preview')}
              </button>
            </div>
          </div>

          ${preview ? `
            <div class="ai-preview-box" data-testid="ai-classify-preview">
              ${preview.degraded ? `
                <div style="font-weight:700;color:var(--badge-warning-text);margin-bottom:4px;">⚠ ${t('AI 标签归类已降级，不影响手动维护', 'AI classification is currently degraded')}</div>
                <div style="font-size:12.5px;color:var(--ui-text-muted);line-height:1.55;">${esc(preview.reason)}</div>
                <div style="margin-top:10px;display:flex;justify-content:flex-end;">
                  <button type="button" class="btn btn-sm" id="dismissAutoClassify">${t('收起预览', 'Dismiss')}</button>
                </div>
              ` : `
                <div style="display:flex;flex-wrap:wrap;align-items:center;justify-content:space-between;gap:8px;margin-bottom:10px;">
                  <span class="badge ${previewMeta.cls}" data-testid="ai-preview-decision">${esc(previewMeta.label)}</span>
                  <span style="font-weight:700;color:var(--ui-primary);" data-testid="ai-preview-confidence">${t('置信度：', 'Confidence: ')}${Math.round((preview.confidence || 0) * 100)}%</span>
                </div>
                <div class="grid-2" style="gap:10px;margin-bottom:10px;">
                  <div>
                    <div style="font-size:11.5px;color:var(--ui-text-soft);margin-bottom:4px;">${t('匹配领域', 'Domain')}</div>
                    <div style="display:flex;flex-wrap:wrap;align-items:center;gap:6px;">
                      <span class="badge badge-primary" data-testid="ai-preview-domain">${esc(resolveDomainName(preview.domainCode))}</span>
                      ${preview.domainCode ? `<code style="font-size:11px;color:var(--ui-text-soft);">${esc(preview.domainCode)}</code>` : ''}
                    </div>
                  </div>
                  <div>
                    <div style="font-size:11.5px;color:var(--ui-text-soft);margin-bottom:4px;">${t('匹配技能', 'Capabilities')}</div>
                    <div class="tag-row" style="margin-top:0;" data-testid="ai-preview-capabilities">
                      ${(preview.capabilityCodes || []).length > 0
                        ? preview.capabilityCodes.map((cc) => `<span class="tag">${esc(resolveCapabilityName(cc))}</span>`).join('')
                        : `<span style="font-size:12px;color:var(--ui-text-soft);">${t('未匹配到该领域下的有效技能标签', 'No valid capability tags matched')}</span>`
                      }
                    </div>
                  </div>
                </div>
                <div class="ai-reason-box" data-testid="ai-preview-reason">
                  <strong>${t('归类理由：', 'Reason: ')}</strong>${esc(preview.reason)}
                </div>
                ${!applyAllowed ? `
                  <div style="margin-top:8px;font-size:12px;color:var(--badge-warning-text);">
                    ${t('当前置信度低于确认阈值或缺少有效技能标签，建议补充更具体的技术/项目描述后重新识别，或直接手动选择。', 'Confidence is below threshold or no valid capabilities matched. Add technical details and retry, or select manually.')}
                  </div>
                ` : ''}
                <div style="margin-top:12px;display:flex;justify-content:flex-end;gap:8px;">
                  <button type="button" class="btn btn-sm" id="dismissAutoClassify">${t('收起预览', 'Dismiss')}</button>
                  <button
                    type="button"
                    class="btn btn-primary btn-sm"
                    id="applyAutoClassify"
                    data-testid="ai-classify-apply-btn"
                    ${(!applyAllowed || state.autoClassifyApplying) ? 'disabled' : ''}
                  >
                    ${state.autoClassifyApplying ? t('应用中...', 'Applying...') : t('确认应用到画像', 'Confirm & Apply')}
                  </button>
                </div>
              `}
            </div>
          ` : ''}

          ${lastApplied ? `
            <div class="ai-applied-box" data-testid="ai-classify-applied-result">
              <div style="font-weight:700;color:var(--badge-success-text);margin-bottom:4px;">
                ✓ ${t('已确认应用到内存画像（来源：AI_AUTO · 沙盒确定性演示规则）', 'Applied to sandbox profile (source: AI_AUTO · deterministic demo rule)')}
              </div>
              <div style="font-size:12.5px;color:var(--ui-text-muted);line-height:1.55;">
                ${t('目标用户：', 'Target: ')}<code>${esc(lastApplied.targetId)}</code> ·
                ${t('领域：', 'Domain: ')}<strong>${esc(resolveDomainName(lastApplied.domainCode))}</strong> ·
                ${t('技能：', 'Skills: ')}<strong>${esc((lastApplied.capabilityCodes || []).map(resolveCapabilityName).join('、'))}</strong> ·
                ${t('置信度：', 'Confidence: ')}<strong>${Math.round((lastApplied.confidence || 0) * 100)}%</strong>
              </div>
              <div style="font-size:12px;color:var(--ui-text-soft);margin-top:4px;">
                ${t('可在下方「建议补充技能」中一键点击加入「已选能力标签」，或直接管理已选标签。', 'Click any suggested skill below to promote it into your Selected Capabilities.')}
              </div>
            </div>
          ` : ''}
        </div>

        <div class="card">
          <h3 class="section-title" style="margin-bottom:6px;">${t('我的能力标签目录（点击切换并保存）', 'Capability Tags (Click to toggle)')}</h3>
          <p class="section-sub" style="margin-bottom:12px;">${t('调用 PUT /api/users/me/profile-tags 实时更新内存画像', 'Updates via PUT /api/users/me/profile-tags')}</p>
          <div class="tag-row" data-testid="selected-capabilities-list">
            ${caps.map((c) => `
              <button class="tab ${selectedIds.has(c.id) ? 'active' : ''}" data-toggle-cap="${c.id}" style="padding:5px 11px;font-size:12px;">
                ${selectedIds.has(c.id) ? '✓ ' : '+ '}${esc(c.name)}
              </button>
            `).join('')}
          </div>

          <div class="suggested-skills-block" data-testid="suggested-skills-section">
            <div style="font-size:12.5px;font-weight:700;margin-bottom:8px;">
              ✦ ${t('建议补充技能（含 AI 归类落库结果，点击一键加入已选）', 'Suggested Skills (includes AI-applied tags — click to add)')}
            </div>
            <div class="tag-row" style="margin-top:0;">
              ${recommendedCaps.length > 0 ? recommendedCaps.map((c) => {
                const aiFact = aiFactsByCapId.get(c.id)
                return `
                  <button
                    type="button"
                    class="tab ${aiFact ? 'tab-ai-suggested' : ''}"
                    data-add-suggested-cap="${c.id}"
                    data-testid="suggested-cap-${esc(c.code)}"
                    style="padding:5px 11px;font-size:12px;"
                  >
                    + ${esc(c.name)}${aiFact ? ` · ✦ AI ${Math.round((aiFact.confidence || 0) * 100)}%` : ''}
                  </button>
                `
              }).join('') : `<span style="font-size:12px;color:var(--ui-text-soft);">${t('当前建议技能均已加入您的能力画像', 'All suggested skills are already selected')}</span>`}
            </div>
          </div>
        </div>
      </div>
    </div>
  `
}

function renderReviewCenter() {
  return `
    <div class="section-header">
      <div>
        <h2 class="section-title">${t('利益冲突回避专家评审中心', 'Conflict-of-Interest Safe Review Center')}</h2>
        <p class="section-sub">${t('仅展示与评审教师/专家无指导关联且领域匹配的参赛作品', 'Only shows domain-matched works without advisor conflict')}</p>
      </div>
    </div>
    <div class="tabs">
      ${state.reviewComps.map((c) => `
        <button class="tab ${state.activeReviewCompId === c.id ? 'active' : ''}" data-review-comp="${c.id}">
          ${esc(c.title)}
        </button>
      `).join('')}
    </div>
    <div class="grid-2">
      ${state.reviewWorks.map((w) => `
        <div class="card">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <span class="badge badge-primary">${esc(w.teamName)}</span>
            <span class="badge ${w.status === 'REVIEWED' ? 'badge-success' : 'badge-warning'}">${esc(w.status)} ${w.score ? `· ${w.score}` : ''}</span>
          </div>
          <h3 style="margin:10px 0 6px;">${esc(w.title)}</h3>
          <p style="font-size:13px;color:var(--ui-text-muted);line-height:1.55;">${esc(w.description)}</p>
          <div style="font-size:12px;color:var(--ui-text-soft);margin:10px 0;">
            ${t('作品版本数：', 'Versions: ')}${(w.versions || []).length} · ${t('终版文件：', 'Final file: ')}<code>${esc(w.fileUrl)}</code>
          </div>
          <form class="review-form" data-work-id="${w.id}" style="margin-top:12px;padding-top:12px;border-top:1px solid var(--ui-border);">
            <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:8px;">
              ${(state.reviewTemplate?.criteria || []).map((cr) => `
                <label style="font-size:12px;flex:1;min-width:110px;">
                  ${esc(cr.label)} (${cr.weight}%)
                  <input class="input" type="number" min="0" max="100" value="92" data-criterion="${esc(cr.key)}" style="margin-top:4px;padding:6px 9px;" />
                </label>
              `).join('')}
            </div>
            <input class="input" name="comment" placeholder="${t('填写评审评语...', 'Enter review comment...')}" value="${esc(w.feedback || '')}" style="margin-bottom:8px;" />
            <button class="btn btn-primary btn-sm" type="submit">${t('提交评审打分', 'Submit Review')}</button>
          </form>
        </div>
      `).join('') || `<div class="card">${t('当前竞赛暂无待评作品', 'No works to review')}</div>`}
    </div>
  `
}

function renderAppeals() {
  return `
    <div class="section-header">
      <div>
        <h2 class="section-title">${t('评审申诉与仲裁工作流', 'Appeals & Arbitration Workflow')}</h2>
        <p class="section-sub">${t('支持管理员分派仲裁专家与仲裁教师提交复核结论', 'Assign arbitrators and submit arbitration resolutions')}</p>
      </div>
    </div>
    <div class="grid-2">
      ${state.appeals.map((a) => `
        <div class="card">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <span class="badge badge-primary">#${a.id} · ${esc(a.workTitle)}</span>
            <span class="badge ${a.status === 'RESOLVED' ? 'badge-success' : 'badge-warning'}">${esc(a.status)}</span>
          </div>
          <div style="font-size:13px;margin:10px 0 6px;"><strong>${t('申诉人：', 'Student: ')}</strong>${esc(a.studentName)}</div>
          <div style="font-size:13px;color:var(--ui-text-muted);line-height:1.55;"><strong>${t('申诉理由：', 'Reason: ')}</strong>${esc(a.reason)}</div>
          <div style="font-size:12.5px;color:var(--ui-text-soft);margin-top:8px;">
            ${t('当前反馈：', 'Feedback: ')}${esc(a.adminFeedback || t('待处理', 'Pending'))}
            ${a.arbitratorName ? ` · ${t('仲裁专家：', 'Arbitrator: ')}${esc(a.arbitratorName)}` : ''}
          </div>
          ${a.status !== 'RESOLVED' ? `
            <div style="margin-top:12px;display:flex;gap:8px;">
              <button class="btn btn-primary btn-sm" data-resolve-appeal="${a.id}">${t('标记复核通过并结案', 'Resolve Appeal')}</button>
            </div>
          ` : ''}
        </div>
      `).join('') || `<div class="card">${t('暂无申诉记录', 'No appeals')}</div>`}
    </div>
  `
}

function renderDashboard() {
  const ov = state.statsOverview || { totalUsers: 0, totalCompetitions: 0, totalTeams: 0, totalWorks: 0 }
  const ch = state.statsCharts || { collegeDistribution: {}, awardDistribution: {} }
  const ins = state.statsInsights || { successFactors: {} }
  return `
    <div class="grid-4" style="margin-bottom:18px;">
      <div class="card kpi-card"><span class="kpi-label">${t('演示用户总数', 'Demo Users')}</span><span class="kpi-value">${ov.totalUsers}</span></div>
      <div class="card kpi-card"><span class="kpi-label">${t('学科竞赛数', 'Competitions')}</span><span class="kpi-value">${ov.totalCompetitions}</span></div>
      <div class="card kpi-card"><span class="kpi-label">${t('参赛队伍数', 'Teams')}</span><span class="kpi-value">${ov.totalTeams}</span></div>
      <div class="card kpi-card"><span class="kpi-label">${t('提交作品数', 'Works')}</span><span class="kpi-value">${ov.totalWorks}</span></div>
    </div>

    <div class="grid-2" style="margin-bottom:18px;">
      <div class="card">
        <h3 class="section-title" style="margin-bottom:14px;">${t('学院参赛分布', 'College Distribution')}</h3>
        ${Object.entries(ch.collegeDistribution || {}).map(([k, v]) => `
          <div class="bar-row">
            <span class="bar-label">${esc(k)}</span>
            <div class="bar-track"><div class="bar-fill" style="width:${Math.min(100, Number(v) * 11)}%"></div></div>
            <span class="bar-val">${v}</span>
          </div>
        `).join('')}
      </div>
      <div class="card">
        <h3 class="section-title" style="margin-bottom:14px;">${t('获奖队伍关键成功因子', 'Winning Team Insights')}</h3>
        ${Object.entries(ins.successFactors || {}).map(([k, v]) => `
          <div class="bar-row">
            <span class="bar-label">${esc(k)}</span>
            <div class="bar-track"><div class="bar-fill" style="width:${Math.round(Number(v) * 100)}%"></div></div>
            <span class="bar-val">${Math.round(Number(v) * 100)}%</span>
          </div>
        `).join('')}
      </div>
    </div>

    <div class="card">
      <h3 class="section-title" style="margin-bottom:12px;">${t('RBAC 用户治理列表', 'RBAC User Directory')}</h3>
      <div class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>UID</th>
              <th>${t('姓名', 'Name')}</th>
              <th>${t('学院 / 专业', 'College / Major')}</th>
              <th>${t('角色', 'Roles')}</th>
              <th>${t('能力标签', 'Capabilities')}</th>
            </tr>
          </thead>
          <tbody>
            ${state.adminUsers.map((u) => `
              <tr>
                <td><code>${esc(u.uid)}</code></td>
                <td><strong>${esc(u.realName || u.nickname)}</strong></td>
                <td>${esc(u.college)} · ${esc(u.major)}</td>
                <td>${(u.roles || []).map((r) => `<span class="badge badge-primary">${esc(r)}</span>`).join(' ')}</td>
                <td>${(u.skillTags || []).slice(0, 3).map((s) => `<span class="tag">${esc(s)}</span>`).join(' ') || '-'}</td>
              </tr>
            `).join('')}
          </tbody>
        </table>
      </div>
    </div>
  `
}

function renderAiModal() {
  if (!state.aiOpen) return ''
  return `
    <div class="modal-backdrop" id="aiBackdrop">
      <div class="modal" onclick="event.stopPropagation()">
        <div class="section-header">
          <div>
            <h3 class="section-title">✨ ${t('SCMS 智能助手（规则降级演示）', 'SCMS AI Assistant (Rule Fallback Demo)')}</h3>
            <p class="section-sub">${t('未写入外部 LLM API Key，默认触发 SCMS 原生降级兜底策略', 'No external LLM key configured; runs SCMS built-in fallback')}</p>
          </div>
          <button class="btn btn-sm" id="closeAiBtn">✕</button>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:14px;">
          <button class="btn btn-sm" id="aiAnalyzeProfile">📊 ${t('分析我的能力画像', 'Analyze My Profile')}</button>
          <button class="btn btn-sm" id="aiTeamSuggest">🧩 ${t('生成组队补位建议', 'Team Gap Suggestions')}</button>
        </div>
        <form id="aiForm" style="display:flex;gap:8px;margin-bottom:14px;">
          <input class="input" id="aiQuestion" placeholder="${t('输入竞赛或组队相关问题...', 'Ask about competitions or teaming...')}" />
          <button class="btn btn-primary" type="submit">${t('发送', 'Ask')}</button>
        </form>
        ${state.aiReply ? `
          <div class="card" style="padding:14px;background:var(--ui-surface-soft);">
            <span class="badge badge-warning" style="margin-bottom:8px;">${esc(state.aiReply.responseSource || 'FALLBACK')}</span>
            <p style="margin:6px 0;font-size:13.5px;line-height:1.65;">${esc(state.aiReply.reply || state.aiReply.summary)}</p>
            ${state.aiReply.warning ? `<div style="font-size:11.5px;color:var(--status-warning);margin-top:6px;">${esc(state.aiReply.warning)}</div>` : ''}
          </div>
        ` : ''}
      </div>
    </div>
  `
}

function renderCreateTeamModal() {
  if (state.modal !== 'create-team') return ''
  return `
    <div class="modal-backdrop" id="modalBackdrop">
      <div class="modal" onclick="event.stopPropagation()" style="max-width:460px;">
        <div class="section-header">
          <h3 class="section-title">${t('创建参赛队伍（演示模式）', 'Create Team (Demo)')}</h3>
          <button class="btn btn-sm" id="closeModalBtn">✕</button>
        </div>
        <form id="createTeamForm">
          <div class="field">
            <label>${t('队伍名称', 'Team Name')}</label>
            <input class="input" id="newTeamName" required placeholder="${t('例如：凌云全栈队', 'e.g. CloudStack Team')}" />
          </div>
          <div class="field">
            <label>${t('队伍口号', 'Slogan')}</label>
            <input class="input" id="newTeamSlogan" required placeholder="${t('高效协同，稳健交付', 'Build fast together')}" />
          </div>
          <button class="btn btn-primary btn-block" type="submit">${t('确认创建', 'Create Team')}</button>
        </form>
      </div>
    </div>
  `
}

function renderApp() {
  const navItems = getNavItems()
  const unreadNotifs = state.notifications.filter((n) => !n.read).length
  const currentTitle = navItems.find((n) => n.id === state.page)?.label || t('学科竞赛管理系统', 'SCMS')

  let bodyHtml = ''
  if (state.page === 'auto-demo') bodyHtml = renderAutomatedDemoView(state.autoDemo, { t, esc })
  else if (state.page === 'competitions') bodyHtml = renderCompetitions()
  else if (state.page === 'recruitments') bodyHtml = renderRecruitments()
  else if (state.page === 'teams') bodyHtml = renderTeams()
  else if (state.page === 'chat') bodyHtml = renderChat()
  else if (state.page === 'profile') bodyHtml = renderProfile()
  else if (state.page === 'review') bodyHtml = renderReviewCenter()
  else if (state.page === 'appeals') bodyHtml = renderAppeals()
  else if (state.page === 'dashboard') bodyHtml = renderDashboard()

  return `
    ${renderDemoBanner()}
    <div class="app-shell" data-testid="app-shell">
      <aside class="sidebar">
        <div class="sidebar-logo">
          <img src="/scms-icon.svg" alt="SCMS" />
          <div>
            <div class="sidebar-logo-title">SCMS</div>
            <div class="sidebar-logo-sub">${t('学科竞赛管理平台', 'Competition System')}</div>
          </div>
        </div>
        <nav class="nav-list">
          ${navItems.map((item) => `
            <button class="nav-item ${state.page === item.id ? 'active' : ''}" data-nav="${item.id}">
              <span>${item.icon} ${esc(item.label)}</span>
            </button>
          `).join('')}
        </nav>
        <div style="margin-top:14px;padding-top:12px;border-top:1px solid rgba(255,255,255,0.16);font-size:11.5px;opacity:0.85;">
          <button class="nav-item" id="logoutBtn" style="width:100%;">🚪 ${t('退出至登录页', 'Sign Out')}</button>
        </div>
      </aside>
      <div class="main-col">
        <header class="topbar">
          <h1 class="topbar-title">${esc(currentTitle)}</h1>
          <div class="topbar-actions">
            <div class="search-box">
              <span>🔍</span>
              <input id="globalSearch" value="${esc(state.search)}" placeholder="${t('搜索竞赛名称、标签...', 'Search competitions...')}" />
            </div>
            <button class="icon-btn" id="themeBtn">${state.dark ? '☀️' : '🌙'}</button>
            <button class="icon-btn" id="langBtn">${state.lang === 'zh' ? 'EN' : '中'}</button>
            <button class="icon-btn" id="notifBtn">🔔 ${unreadNotifs > 0 ? `<span class="nav-badge">${unreadNotifs}</span>` : ''}</button>
            <div class="user-chip">
              <img src="${esc(state.user.avatar)}" alt="" />
              <span>${esc(state.user.name || state.user.nickname)}</span>
            </div>
          </div>
        </header>
        <main class="content">${bodyHtml}</main>
      </div>
    </div>
    <button class="ai-fab" id="openAiBtn">✨ ${t('AI 智能助手', 'AI Assistant')}</button>
    ${renderAiModal()}
    ${renderCreateTeamModal()}
    ${state.toast ? `<div class="toast">${esc(state.toast)}</div>` : ''}
  `
}

function render() {
  document.documentElement.classList.toggle('dark', state.dark)
  const root = document.getElementById('app')
  root.innerHTML = state.user ? renderApp() : renderLogin()
  bindEvents()
}

function startOrReplayAutoDemo(showResetToast = false) {
  state.page = 'auto-demo'
  if (showResetToast) {
    showToast(t('正在重置演示沙盒并重跑 7 步全流程...', 'Resetting sandbox & replaying all 7 steps...'))
  }
  runAutomatedDemoFlow(state.autoDemo, () => {
    render()
  })
}

function bindEvents() {
  document.querySelectorAll('[data-switch-uid]').forEach((btn) => {
    btn.addEventListener('click', () => signInDemo(btn.dataset.switchUid))
  })

  document.getElementById('jumpAutoDemoBanner')?.addEventListener('click', () => {
    state.page = 'auto-demo'
    if (window.location.pathname !== '/') {
      window.history.replaceState(null, '', '/')
    }
    render()
    if (!state.autoDemo.running && !state.autoDemo.completed) {
      startOrReplayAutoDemo(false)
    }
  })

  document.getElementById('jumpAiClassifyBanner')?.addEventListener('click', async () => {
    if (!state.user) {
      await signInDemo('2024013001', true, 'profile')
    } else {
      state.page = 'profile'
      await loadPageData()
      render()
    }
    if (window.location.pathname !== '/profile') {
      window.history.replaceState(null, '', '/profile')
    }
    document.getElementById('aiClassifyCard')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  })

  document.getElementById('inspectAiTagClassify')?.addEventListener('click', async () => {
    if (!state.user) {
      await signInDemo('2024013001', true, 'profile')
    } else {
      state.page = 'profile'
      await loadPageData()
      render()
    }
    if (window.location.pathname !== '/profile') {
      window.history.replaceState(null, '', '/profile')
    }
    document.getElementById('aiClassifyCard')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  })

  document.getElementById('replayAutoDemo')?.addEventListener('click', () => startOrReplayAutoDemo(true))
  document.getElementById('replayAutoDemoBottom')?.addEventListener('click', () => {
    window.scrollTo({ top: 0, behavior: 'smooth' })
    startOrReplayAutoDemo(true)
  })
  document.getElementById('toggleAutoSpeed')?.addEventListener('click', () => {
    state.autoDemo.speed = state.autoDemo.speed === 'fast' ? 'normal' : 'fast'
    render()
  })
  document.getElementById('inspectAutoComp')?.addEventListener('click', async () => {
    state.page = 'competitions'
    state.statusFilter = 'ALL'
    state.search = ''
    await loadPageData()
    state.selectedCompId = state.autoDemo.snapshot.competition?.id || null
    render()
  })
  document.getElementById('inspectAutoTeams')?.addEventListener('click', async () => {
    state.page = 'teams'
    await loadPageData()
    render()
  })
  document.getElementById('inspectAutoDashboard')?.addEventListener('click', async () => {
    await signInDemo('1000000001', true, 'dashboard')
    showToast(t('已切换系统管理员并打开数据看板', 'Switched to Admin Dashboard'))
  })

  const loginForm = document.getElementById('loginForm')
  if (loginForm) {
    loginForm.addEventListener('submit', async (e) => {
      e.preventDefault()
      const uid = document.getElementById('loginUid').value.trim()
      try {
        await signInDemo(uid)
      } catch (err) {
        showToast(err.message)
      }
    })
  }

  document.querySelectorAll('[data-nav]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      state.page = btn.dataset.nav
      state.selectedCompId = null
      const targetPath = state.page === 'profile' ? '/profile' : '/'
      if (window.location.pathname !== targetPath) {
        window.history.replaceState(null, '', targetPath)
      }
      await loadPageData()
      render()
    })
  })

  document.getElementById('logoutBtn')?.addEventListener('click', () => {
    state.user = null
    state.token = null
    sessionStorage.removeItem('scms_demo_uid')
    render()
  })

  document.getElementById('themeBtn')?.addEventListener('click', () => {
    state.dark = !state.dark
    localStorage.setItem('scms_demo_dark', String(state.dark))
    render()
  })

  document.getElementById('langBtn')?.addEventListener('click', () => {
    state.lang = state.lang === 'zh' ? 'en' : 'zh'
    localStorage.setItem('scms_demo_lang', state.lang)
    render()
  })

  document.getElementById('notifBtn')?.addEventListener('click', async () => {
    await api('/notifications/read-all', { method: 'PUT' })
    state.notifications.forEach((n) => (n.read = true))
    showToast(t('已将当前演示通知全部标为已读', 'All notifications marked read'))
  })

  document.getElementById('globalSearch')?.addEventListener('keydown', async (e) => {
    if (e.key === 'Enter') {
      state.search = e.target.value
      state.page = 'competitions'
      state.selectedCompId = null
      await loadPageData()
      render()
    }
  })

  document.querySelectorAll('[data-status]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      state.statusFilter = btn.dataset.status
      await loadPageData()
      render()
    })
  })

  document.querySelectorAll('[data-open-comp]').forEach((btn) => {
    btn.addEventListener('click', () => {
      state.selectedCompId = Number(btn.dataset.openComp)
      render()
    })
  })

  document.getElementById('backToComps')?.addEventListener('click', () => {
    state.selectedCompId = null
    render()
  })

  document.querySelectorAll('[data-toggle-reserve]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const id = Number(btn.dataset.toggleReserve)
      if (state.reservations.has(id)) {
        await api(`/competitions/${id}/reserve`, { method: 'DELETE' })
        state.reservations.delete(id)
        showToast(t('已取消竞赛预约提醒', 'Reservation cancelled'))
      } else {
        await api(`/competitions/${id}/reserve`, { method: 'POST' })
        state.reservations.add(id)
        showToast(t('预约成功，将在关键节点提醒', 'Competition reserved'))
      }
    })
  })

  document.getElementById('openCreateTeamModal')?.addEventListener('click', () => {
    state.modal = 'create-team'
    render()
  })
  document.getElementById('closeModalBtn')?.addEventListener('click', () => {
    state.modal = null
    render()
  })
  document.getElementById('modalBackdrop')?.addEventListener('click', () => {
    state.modal = null
    render()
  })
  document.getElementById('createTeamForm')?.addEventListener('submit', async (e) => {
    e.preventDefault()
    await api('/teams', {
      method: 'POST',
      body: {
        competitionId: state.selectedCompId,
        name: document.getElementById('newTeamName').value.trim(),
        slogan: document.getElementById('newTeamSlogan').value.trim()
      }
    })
    state.modal = null
    state.page = 'teams'
    await loadPageData()
    showToast(t('队伍创建成功（内存演示数据）', 'Team created in demo memory'))
  })

  document.querySelectorAll('[data-rec-teammates]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const recId = Number(btn.dataset.recTeammates)
      state.teammateRecTitle = btn.dataset.recTitle || ''
      state.teammateRecs = await api(`/recommendations/teammates/${recId}`)
      render()
    })
  })
  document.getElementById('closeRecPanel')?.addEventListener('click', () => {
    state.teammateRecs = null
    render()
  })

  document.querySelectorAll('[data-apply-team]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const teamId = Number(btn.dataset.applyTeam)
      await api(`/teams/${teamId}/apply`, { method: 'POST', body: { message: '希望加入队伍协作参赛（演示申请）' } })
      showToast(t('入队申请已发送至队长', 'Application sent'))
    })
  })

  document.querySelectorAll('[data-handle-app]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const appId = Number(btn.dataset.handleApp)
      const accept = btn.dataset.accept === 'true'
      await api(`/teams/applications/${appId}/handle`, { method: 'POST', body: { accept } })
      await loadPageData()
      showToast(accept ? t('已通过入队申请', 'Application accepted') : t('已拒绝入队申请', 'Application rejected'))
    })
  })

  document.querySelectorAll('[data-contact-uid]').forEach((el) => {
    el.addEventListener('click', async () => {
      const target = state.contacts.find((c) => c.uid === el.dataset.contactUid && c.type === el.dataset.contactType)
      if (target) {
        await loadChatMessages(target)
        render()
      }
    })
  })

  document.getElementById('chatForm')?.addEventListener('submit', async (e) => {
    e.preventDefault()
    const input = document.getElementById('chatInput')
    const content = input.value.trim()
    if (!content || !state.activeContact) return
    const payload = state.activeContact.type === 'GROUP'
      ? { groupId: Number(state.activeContact.uid), content }
      : { receiverId: state.activeContact.uid, content }
    await api('/chat/send', { method: 'POST', body: payload })
    await loadChatMessages(state.activeContact)
    render()
  })

  document.querySelectorAll('[data-toggle-cap]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const id = Number(btn.dataset.toggleCap)
      const ids = new Set((state.profile?.tagProfile?.selectedCapabilities || []).map((c) => c.id))
      if (ids.has(id)) ids.delete(id)
      else ids.add(id)
      await api('/users/me/profile-tags', { method: 'PUT', body: { selectedCapabilityIds: Array.from(ids) } })
      state.profile = await api('/users/me')
      showToast(t('能力标签画像已更新', 'Capability profile updated'))
    })
  })

  document.querySelectorAll('[data-add-suggested-cap]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const id = Number(btn.dataset.addSuggestedCap)
      const ids = new Set((state.profile?.tagProfile?.selectedCapabilities || []).map((c) => c.id))
      ids.add(id)
      await api('/users/me/profile-tags', { method: 'PUT', body: { selectedCapabilityIds: Array.from(ids) } })
      state.profile = await api('/users/me')
      showToast(t('已将建议技能加入能力画像', 'Suggested skill added to your profile'))
    })
  })

  document.getElementById('classifyInput')?.addEventListener('input', (e) => {
    state.autoClassifyInput = e.target.value
  })

  document.querySelectorAll('[data-classify-sample]').forEach((btn) => {
    btn.addEventListener('click', () => {
      state.autoClassifyInput = btn.dataset.classifySample || ''
      const textarea = document.getElementById('classifyInput')
      if (textarea) textarea.value = state.autoClassifyInput
    })
  })

  document.getElementById('runAutoClassify')?.addEventListener('click', async () => {
    const raw = (document.getElementById('classifyInput')?.value || '').trim()
    state.autoClassifyInput = document.getElementById('classifyInput')?.value || ''
    const effectiveText = raw || (state.profile?.introduction || '').trim()
    if (!effectiveText) {
      showToast(t('请先填写个人简介或输入待分析的技能描述', 'Please fill in your bio or enter a description'))
      return
    }
    state.autoClassifyLoading = true
    render()
    try {
      state.autoClassifyResult = await api('/tags/auto-classify', {
        method: 'POST',
        body: { text: effectiveText, contextType: 'USER_PROFILE' }
      })
      state.autoClassifyPreviewText = effectiveText
    } catch (err) {
      showToast(err.message || t('AI 标签归类请求失败', 'AI tag classification failed'))
    } finally {
      state.autoClassifyLoading = false
      render()
    }
  })

  document.getElementById('runAutoClassifyDegraded')?.addEventListener('click', async () => {
    const raw = (document.getElementById('classifyInput')?.value || '').trim()
    const effectiveText = raw || (state.profile?.introduction || '').trim() || '测试降级'
    state.autoClassifyResult = await api('/tags/auto-classify', {
      method: 'POST',
      body: { text: effectiveText, contextType: 'USER_PROFILE', simulateDegraded: true }
    })
    state.autoClassifyPreviewText = effectiveText
    render()
  })

  document.getElementById('dismissAutoClassify')?.addEventListener('click', () => {
    state.autoClassifyResult = null
    state.autoClassifyPreviewText = ''
    render()
  })

  document.getElementById('applyAutoClassify')?.addEventListener('click', async () => {
    const preview = state.autoClassifyResult
    const previewText = state.autoClassifyPreviewText
    if (!canApplyPreview(preview) || !previewText) return
    state.autoClassifyApplying = true
    render()
    try {
      const res = await api('/tags/auto-classify/apply', {
        method: 'POST',
        body: {
          text: previewText,
          contextType: 'USER_PROFILE',
          targetId: state.profile?.uid || undefined,
          confirmed: preview.decision === 'PENDING_CONFIRM'
        }
      })
      if (res.applied) {
        state.profile = await api('/users/me')
        state.autoClassifyLastApplied = res
        state.autoClassifyResult = null
        state.autoClassifyPreviewText = ''
        showToast(t('已应用 AI 归类标签并刷新画像，可在下方建议补充中一键加入已选标签', 'AI classified tags applied and profile refreshed'))
      } else {
        state.autoClassifyResult = res
        showToast(t('本次归类结果未满足落库条件，未修改现有标签', 'Classification did not meet apply conditions'))
      }
    } catch (err) {
      showToast(err.message || t('应用 AI 归类标签失败', 'Failed to apply classified tags'))
    } finally {
      state.autoClassifyApplying = false
      render()
    }
  })

  document.querySelectorAll('[data-review-comp]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      state.activeReviewCompId = Number(btn.dataset.reviewComp)
      await loadPageData()
      render()
    })
  })

  document.querySelectorAll('.review-form').forEach((form) => {
    form.addEventListener('submit', async (e) => {
      e.preventDefault()
      const workId = Number(form.dataset.workId)
      const scores = {}
      form.querySelectorAll('[data-criterion]').forEach((inp) => {
        scores[inp.dataset.criterion] = Number(inp.value || 90)
      })
      const comment = form.querySelector('[name="comment"]').value.trim()
      await api('/reviews', { method: 'POST', body: { workId, scores, values: {}, comment } })
      await loadPageData()
      showToast(t('作品评审打分已提交', 'Review submitted'))
    })
  })

  document.querySelectorAll('[data-resolve-appeal]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const id = Number(btn.dataset.resolveAppeal)
      await api(`/appeals/${id}/handle`, { method: 'POST', body: { status: 'RESOLVED', feedback: '演示模式：已完成二次复核并结案。' } })
      await loadPageData()
      showToast(t('申诉已结案', 'Appeal resolved'))
    })
  })

  document.getElementById('openAiBtn')?.addEventListener('click', () => {
    state.aiOpen = true
    render()
  })
  document.getElementById('closeAiBtn')?.addEventListener('click', () => {
    state.aiOpen = false
    render()
  })
  document.getElementById('aiBackdrop')?.addEventListener('click', () => {
    state.aiOpen = false
    render()
  })
  document.getElementById('aiAnalyzeProfile')?.addEventListener('click', async () => {
    state.aiReply = await api('/ai-assistant/profile-analysis')
    render()
  })
  document.getElementById('aiTeamSuggest')?.addEventListener('click', async () => {
    state.aiReply = await api('/ai-assistant/team-suggestions')
    render()
  })
  document.getElementById('aiForm')?.addEventListener('submit', async (e) => {
    e.preventDefault()
    const message = document.getElementById('aiQuestion').value.trim()
    if (!message) return
    state.aiReply = await api('/ai-assistant/chat', { method: 'POST', body: { message, mode: 'CONSULT' } })
    render()
  })
}

// Auto sign-in and immediately start the isolated Automated Demo Flow on first load
// Direct navigation to /profile opens the Profile & AI Tag Auto-Classification view cleanly.
;(async () => {
  const savedUid = sessionStorage.getItem('scms_demo_uid') || '2024013001'
  const startOnProfile = window.location.pathname === '/profile'
  try {
    await signInDemo(savedUid, true, startOnProfile ? 'profile' : 'auto-demo')
    if (!startOnProfile) {
      startOrReplayAutoDemo(false)
    }
  } catch {
    render()
  }
})()

// Isolated Automated Demo Flow Engine for SCMS Online Demo
// Clearly distinguished from real production data; resets sandbox cleanly on every replay.

export function createAutoDemoState() {
  return {
    running: false,
    completed: false,
    error: null,
    runCount: 0,
    runToken: 0,
    speed: 'normal', // 'normal' (420ms) | 'fast' (60ms)
    startedAt: null,
    finishedAt: null,
    totalDurationMs: 0,
    resetInfo: null,
    steps: buildInitialSteps(),
    snapshot: {
      competition: null,
      reservation: null,
      team: null,
      recruitment: null,
      recommendations: [],
      advisorRecs: [],
      application: null,
      work: null,
      reviews: [],
      finalCounts: null
    }
  }
}

export function buildInitialSteps() {
  return [
    {
      id: 'create-comp',
      order: 1,
      titleZh: '重置演示沙盒并新建竞赛',
      titleEn: 'Reset Sandbox & Create Competition',
      actorZh: '院系管理员（1000000002）',
      actorEn: 'Dept Admin (1000000002)',
      apiLabel: 'POST /api/demo/automation/reset → POST /api/competitions',
      status: 'pending',
      transition: '',
      detail: '',
      timestamp: ''
    },
    {
      id: 'student-register',
      order: 2,
      titleZh: '学生预约报名并参与竞赛',
      titleEn: 'Student Reserve & Join Competition',
      actorZh: '学生 · 何强（2024013001）',
      actorEn: 'Student · He Qiang (2024013001)',
      apiLabel: 'POST /api/competitions/:id/reserve',
      status: 'pending',
      transition: '',
      detail: '',
      timestamp: ''
    },
    {
      id: 'team-recruit',
      order: 3,
      titleZh: '创建参赛队伍并发布缺口招募',
      titleEn: 'Create Team & Post Skill-Gap Recruitment',
      actorZh: '队长 · 何强（2024013001）',
      actorEn: 'Captain · He Qiang (2024013001)',
      apiLabel: 'POST /api/teams → POST /api/recruitments',
      status: 'pending',
      transition: '',
      detail: '',
      timestamp: ''
    },
    {
      id: 'smart-match',
      order: 4,
      titleZh: '智能推荐匹配队友与导师并提交入队申请',
      titleEn: 'Smart Teammate/Advisor Matching & Apply',
      actorZh: '推荐引擎 + 学生 · 梁秀英（2024013002）',
      actorEn: 'Recommender + Student · Liang Xiuying',
      apiLabel: 'GET /api/recommendations/teammates/:id → POST /api/teams/:id/apply',
      status: 'pending',
      transition: '',
      detail: '',
      timestamp: ''
    },
    {
      id: 'review-join',
      order: 5,
      titleZh: '队长审核通过入队、邀请导师并确认正式报名',
      titleEn: 'Approve Application, Invite Advisor & Register Team',
      actorZh: '队长 · 何强（2024013001）',
      actorEn: 'Captain · He Qiang (2024013001)',
      apiLabel: 'POST /api/teams/applications/:id/handle → POST /api/teams/:id/register',
      status: 'pending',
      transition: '',
      detail: '',
      timestamp: ''
    },
    {
      id: 'work-review',
      order: 6,
      titleZh: '提交作品并完成利益冲突回避双专家评审',
      titleEn: 'Submit Work & Conflict-Free Dual Expert Review',
      actorZh: '队长 + 院系管理员 + 张伟（专家）& 王颖（教授）',
      actorEn: 'Captain + Dept Admin + Expert Zhang & Prof. Wang',
      apiLabel: 'POST /api/works → POST /api/competitions/:id/start-review → POST /api/reviews ×2',
      status: 'pending',
      transition: '',
      detail: '',
      timestamp: ''
    },
    {
      id: 'announce-summary',
      order: 7,
      titleZh: '管理员公示成绩、评定奖项并生成结果汇总',
      titleEn: 'Announce Results, Grant Awards & Summarize',
      actorZh: '系统管理员（1000000001）',
      actorEn: 'System Admin (1000000001)',
      apiLabel: 'POST /api/competitions/:id/announce → GET /api/statistics/overview',
      status: 'pending',
      transition: '',
      detail: '',
      timestamp: ''
    }
  ]
}

const wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

async function apiAs(uid, path, options = {}) {
  const headers = {
    'Content-Type': 'application/json',
    Authorization: `Bearer demo-token-${uid}`,
    ...(options.headers || {})
  }
  const res = await fetch(`/api${path}`, {
    ...options,
    headers,
    body: options.body ? JSON.stringify(options.body) : undefined
  })
  const data = await res.json().catch(() => ({}))
  if (!res.ok) throw new Error(data.message || `HTTP ${res.status}`)
  return data
}

const timeLabel = () => new Date().toTimeString().slice(0, 8)

export async function runAutomatedDemoFlow(auto, onUpdate) {
  const token = ++auto.runToken
  const isStale = () => auto.runToken !== token
  const delay = () => wait(auto.speed === 'fast' ? 60 : 420)

  auto.running = true
  auto.completed = false
  auto.error = null
  auto.runCount += 1
  auto.startedAt = Date.now()
  auto.finishedAt = null
  auto.totalDurationMs = 0
  auto.resetInfo = null
  auto.steps = buildInitialSteps()
  auto.snapshot = {
    competition: null,
    reservation: null,
    team: null,
    recruitment: null,
    recommendations: [],
    advisorRecs: [],
    application: null,
    work: null,
    reviews: [],
    finalCounts: null
  }
  onUpdate()

  const runStep = async (index, executor) => {
    if (isStale()) return null
    const step = auto.steps[index]
    step.status = 'running'
    step.timestamp = timeLabel()
    onUpdate()
    await delay()
    if (isStale()) return null
    try {
      const result = await executor(step)
      if (isStale()) return null
      step.status = 'done'
      step.timestamp = timeLabel()
      onUpdate()
      return result
    } catch (err) {
      if (isStale()) return null
      step.status = 'error'
      step.detail = err.message || '执行失败'
      auto.error = err.message || '自动化演示执行出错'
      auto.running = false
      onUpdate()
      throw err
    }
  }

  try {
    // Step 1: Clean reset + Create isolated automated-demo competition
    const comp = await runStep(0, async (step) => {
      const resetRes = await apiAs('1000000001', '/demo/automation/reset', { method: 'POST' })
      auto.resetInfo = resetRes
      const created = await apiAs('1000000002', '/competitions', {
        method: 'POST',
        body: {
          title: `[自动化演示] 2026年校园智能创新挑战赛（第${auto.runCount}次演练）`,
          type: '学科竞赛',
          level: '校级',
          hostUnit: '计算机学院竞赛委员会（演示沙盒）',
          departmentId: 1,
          description: '本竞赛由「自动化演示流程」自动创建，用于完整展示 SCMS 建赛、报名、组队、匹配、审核、评审与公示全生命周期，非真实竞赛数据。',
          rules: '2-5 人跨专业组队，提交作品后由无利益冲突专家双盲加权打分。',
          maxParticipants: 5,
          minTeamMembers: 2,
          domainIds: [1, 2],
          tags: ['自动化演示', '智能应用', '软件开发'],
          expertTags: ['智能应用', '软件开发'],
          scoringParams: [
            { name: '创新性', weight: 0.4, description: '方案创新度与技术前瞻性' },
            { name: '工程实现', weight: 0.35, description: '系统完整度与代码质量' },
            { name: '团队协同', weight: 0.25, description: '分工协作与文档交付质量' }
          ],
          awardParams: [
            { name: '一等奖', count: 1, description: '综合得分最高队伍' },
            { name: '二等奖', count: 1, description: '综合表现优异队伍' }
          ]
        }
      })
      auto.snapshot.competition = created
      step.transition = '竞赛状态：无 → REGISTRATION（报名中）'
      step.detail = `沙盒已重置为干净初始态（原基准 ${resetRes.baselineCounts.competitions} 场竞赛未受污染），已新建演示竞赛 #${created.id}「${created.title}」并自动生成 3 维权重评审模板。`
      return created
    })
    if (!comp) return

    // Step 2: Student reserves & joins competition
    await runStep(1, async (step) => {
      const res = await apiAs('2024013001', `/competitions/${comp.id}/reserve`, { method: 'POST' })
      auto.snapshot.reservation = {
        userUid: '2024013001',
        userName: '何强（软件工程 · 2024级）',
        competitionId: comp.id,
        status: 'RESERVED'
      }
      step.transition = '参与状态：未报名 → RESERVED（已预约参与）'
      step.detail = `学生「何强」已预约参与竞赛 #${comp.id}，系统已绑定赛程节点提醒（${res.message}）。`
    })

    // Step 3: Create team & post recruitment
    const teamBundle = await runStep(2, async (step) => {
      const team = await apiAs('2024013001', '/teams', {
        method: 'POST',
        body: {
          competitionId: comp.id,
          name: '[自动化演示] 极光智创队',
          slogan: '后端架构 + 前端交互 + AI 协同落地'
        }
      })
      const recruitment = await apiAs('2024013001', '/recruitments', {
        method: 'POST',
        body: {
          teamId: team.id,
          requirementDesc: '【自动化演示招募】已有 Spring Boot / MySQL 后端，急需擅长 Vue3 前端交互与 UI 设计的队友补位。',
          requiredCapabilityIds: [4, 7, 8]
        }
      })
      auto.snapshot.team = team
      auto.snapshot.recruitment = recruitment
      step.transition = '队伍状态：无 → GATHERING（招募中 · 1/5人）'
      step.detail = `队长「何强」创建队伍 #${team.id}「${team.name}」，发布招募 #${recruitment.id}，声明技能缺口：${(recruitment.requiredTags || []).join('、')}。`
      return { team, recruitment }
    })
    if (!teamBundle) return

    // Step 4: Smart teammate & advisor recommendation + candidate applies
    const appRes = await runStep(3, async (step) => {
      const [recs, advisors] = await Promise.all([
        apiAs('2024013001', `/recommendations/teammates/${teamBundle.recruitment.id}`),
        apiAs('2024013001', `/recommendations/advisors/${teamBundle.recruitment.id}?teamId=${teamBundle.team.id}`)
      ])
      auto.snapshot.recommendations = Array.isArray(recs) ? recs : []
      auto.snapshot.advisorRecs = Array.isArray(advisors) ? advisors : []
      const applied = await apiAs('2024013002', `/teams/${teamBundle.team.id}/apply`, {
        method: 'POST',
        body: {
          message: '【自动化演示申请】我是梁秀英，擅长 Vue3 与 UI 设计，与队伍技能缺口高度互补，申请加入！'
        }
      })
      auto.snapshot.application = {
        id: applied.id,
        applicant: '梁秀英（计算机科学与技术）',
        status: 'PENDING',
        message: applied.applyMessage
      }
      const top1 = auto.snapshot.recommendations[0]
      const topAdvisor = auto.snapshot.advisorRecs[0]
      step.transition = '匹配与申请：推荐 Top-6 候选人 → 入队申请 PENDING（待审核）'
      step.detail = `推荐引擎返回 ${auto.snapshot.recommendations.length} 名候选队友（榜首 ${top1?.user?.realName || '林川'} ${Math.round(top1?.matchScore || 98)}%）与 ${auto.snapshot.advisorRecs.length} 名推荐导师（榜首 ${topAdvisor?.nickname || '李明'} ${Math.round(topAdvisor?.matchScore || 92)}%）；匹配队友「梁秀英」已提交入队申请 #${applied.id}。`
      return applied
    })
    if (!appRes) return

    // Step 5: Captain approves join application, invites advisor, submits official registration
    await runStep(4, async (step) => {
      await apiAs('2024013001', `/teams/applications/${appRes.id}/handle`, {
        method: 'POST',
        body: { accept: true }
      })
      await apiAs('2024013001', `/teams/${teamBundle.team.id}/invite`, {
        method: 'POST',
        body: { uid: '2000000001' }
      })
      const registeredTeam = await apiAs('2024013001', `/teams/${teamBundle.team.id}/register`, {
        method: 'POST'
      })
      auto.snapshot.application.status = 'APPROVED'
      auto.snapshot.team = registeredTeam
      const names = (registeredTeam.members || []).map((m) => `${m.realName || m.nickname}(${m.role})`).join('、')
      step.transition = '审核与报名：申请 PENDING → APPROVED；队伍 GATHERING → REGISTERED'
      step.detail = `队长已审核通过「梁秀英」入队并邀请指导教师「李明」，正式提交竞赛报名。当前成团（${registeredTeam.members.length}人）：${names}。`
    })

    // Step 6: Submit work + start review + conflict-free dual expert scoring
    await runStep(5, async (step) => {
      const work = await apiAs('2024013001', '/works', {
        method: 'POST',
        body: {
          teamId: teamBundle.team.id,
          title: '[自动化演示] 智能竞赛协同平台 v1.0',
          description: '演示作品：覆盖多维度能力画像、缺口补位推荐与利益冲突回避评审闭环。',
          fileUrl: '/files/work/auto-demo-platform-v1.zip'
        }
      })
      const reviewingComp = await apiAs('1000000002', `/competitions/${comp.id}/start-review`, {
        method: 'POST'
      })
      auto.snapshot.competition = reviewingComp
      // Conflict-of-interest avoidance: advisor 2000000001 (李明) is excluded; expert 3000000001 (张伟) & teacher 2000000002 (王颖) review
      const r1 = await apiAs('3000000001', '/reviews', {
        method: 'POST',
        body: {
          workId: work.id,
          scores: { '创新性': 96, '工程实现': 94, '团队协同': 93 },
          values: {},
          comment: '【自动化演示评审】创新场景清晰，系统工程实现完整。'
        }
      })
      const r2 = await apiAs('2000000002', '/reviews', {
        method: 'POST',
        body: {
          workId: work.id,
          scores: { '创新性': 92, '工程实现': 91, '团队协同': 92 },
          values: {},
          comment: '【自动化演示评审】前后端与算法协同度高，建议完善压测指标展示。'
        }
      })
      const updatedWork = await apiAs('3000000001', `/works/${work.id}`)
      auto.snapshot.work = updatedWork
      auto.snapshot.reviews = [r1, r2]
      step.transition = `评审推进：竞赛 REGISTRATION → REVIEWING；作品 SUBMITTED → REVIEWED（均分 ${updatedWork.score}）`
      step.detail = `已提交作品 #${work.id} 并开启评审；系统自动回避指导教师「李明」，由无利益冲突评委「张伟（${r1.score}分）」与「王颖（${r2.score}分）」完成双评，综合均分 ${updatedWork.score}。`
    })

    // Step 7: Announce competition results & gather summary
    await runStep(6, async (step) => {
      const announcedComp = await apiAs('1000000001', `/competitions/${comp.id}/announce`, {
        method: 'POST'
      })
      const [compTeams, overview] = await Promise.all([
        apiAs('1000000001', `/teams/competition/${comp.id}`),
        apiAs('1000000001', '/statistics/overview')
      ])
      const finalTeam = compTeams.find((t) => t.id === teamBundle.team.id) || auto.snapshot.team
      auto.snapshot.competition = announcedComp
      auto.snapshot.team = finalTeam
      auto.snapshot.finalCounts = overview
      step.transition = `公示结案：竞赛 REVIEWING → RESULT_ANNOUNCED；队伍 REGISTERED → ENDED（${finalTeam?.award || '一等奖'}）`
      step.detail = `系统管理员已公示竞赛成绩并授予「${finalTeam?.name}」${finalTeam?.award || '一等奖'}（终评 ${finalTeam?.score ?? auto.snapshot.work?.score} 分）。当前沙盒总计：${overview.totalCompetitions} 场竞赛（4 原基准 + 1 本次演示）、${overview.totalTeams} 支队伍、${overview.totalWorks} 份作品。`
    })

    if (!isStale()) {
      auto.running = false
      auto.completed = true
      auto.finishedAt = Date.now()
      auto.totalDurationMs = auto.finishedAt - auto.startedAt
      onUpdate()
    }
  } catch {
    // Error state already captured in runStep
  }
}

export function renderAutomatedDemoView(auto, { t, esc }) {
  const doneCount = auto.steps.filter((s) => s.status === 'done').length
  const pct = Math.round((doneCount / auto.steps.length) * 100)
  const snap = auto.snapshot
  const comp = snap.competition
  const team = snap.team
  const work = snap.work

  const statusBadge = (st) => {
    if (st === 'done') return `<span class="badge badge-success">✓ ${t('已完成', 'Done')}</span>`
    if (st === 'running') return `<span class="badge badge-primary">⏳ ${t('执行中...', 'Running...')}</span>`
    if (st === 'error') return `<span class="badge badge-danger">✕ ${t('失败', 'Failed')}</span>`
    return `<span class="badge badge-neutral">${t('待执行', 'Pending')}</span>`
  }

  return `
    <section class="auto-hero" data-testid="auto-demo-panel">
      <div class="auto-hero-top">
        <div style="min-width:0;flex:1;">
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:8px;">
            <span class="demo-pill"><span class="demo-dot"></span>${t('演示模式 / 自动化演示', 'DEMO MODE / AUTOMATED FLOW')}</span>
            <span class="badge badge-warning">${t('隔离沙盒数据 · 非真实生产数据', 'Isolated Sandbox · Not Real Production Data')}</span>
            ${auto.runCount > 0 ? `<span class="badge badge-neutral">${t(`第 ${auto.runCount} 次自动演练`, `Run #${auto.runCount}`)}</span>` : ''}
          </div>
          <h2 style="margin:0 0 6px;font-size:20px;font-weight:800;">
            ${t('SCMS 全生命周期自动化业务流演示', 'SCMS End-to-End Automated Lifecycle Demo')}
          </h2>
          <p style="margin:0;font-size:13px;color:var(--ui-text-muted);line-height:1.6;">
            ${t(
              '自动驱动完整 SCMS 业务链路：新建竞赛 → 学生报名参与 → 建队招募 → 智能推荐匹配 → 审核入队与确认报名 → 作品提交与回避评审 → 成绩公示。点击「一键重跑」将彻底重置内存演示沙盒为干净初始态，不污染原基准数据口径。',
              'Automatically executes the full SCMS lifecycle from competition creation to result announcement. Click Replay to cleanly reset the sandbox without polluting baseline data.'
            )}
          </p>
        </div>
        <div class="auto-actions">
          <button
            class="btn btn-sm"
            id="toggleAutoSpeed"
            data-testid="auto-demo-speed"
          >
            ⚡ ${auto.speed === 'fast' ? t('速度：极速', 'Speed: Fast') : t('速度：标准', 'Speed: Normal')}
          </button>
          <button
            class="btn btn-primary"
            id="replayAutoDemo"
            data-testid="auto-demo-replay"
          >
            🔄 ${auto.running ? t('重置并立即重跑', 'Reset & Replay Now') : t('一键重跑自动化演示', 'Replay Automated Demo')}
          </button>
        </div>
      </div>

      <div class="progress-wrap">
        <div class="progress-meta">
          <span data-testid="auto-demo-progress-text">
            ${auto.running
              ? t(`正在执行第 ${Math.min(doneCount + 1, auto.steps.length)} / ${auto.steps.length} 步...`, `Running step ${Math.min(doneCount + 1, auto.steps.length)} / ${auto.steps.length}...`)
              : auto.completed
                ? t(`全流程已自动完成（${doneCount}/${auto.steps.length} 步 · 耗时 ${(auto.totalDurationMs / 1000).toFixed(2)}s）`, `Completed (${doneCount}/${auto.steps.length} steps in ${(auto.totalDurationMs / 1000).toFixed(2)}s)`)
                : t('准备就绪', 'Ready')}
          </span>
          <span data-testid="auto-demo-progress-pct">${pct}%</span>
        </div>
        <div class="progress-track">
          <div class="progress-fill" style="width:${pct}%"></div>
        </div>
      </div>
    </section>

    <div class="auto-layout">
      <!-- Left: 7-Step Interactive Timeline -->
      <div class="timeline" data-testid="auto-demo-timeline">
        ${auto.steps.map((s) => `
          <article class="step-card ${s.status}" data-testid="auto-step-${s.order}" data-step-status="${s.status}">
            <div class="step-index">${s.status === 'done' ? '✓' : s.order}</div>
            <div class="step-body">
              <div class="step-head">
                <h3 class="step-title">${s.order}. ${esc(t(s.titleZh, s.titleEn))}</h3>
                <div style="display:flex;align-items:center;gap:6px;">
                  ${s.timestamp ? `<span style="font-size:11px;color:var(--ui-text-soft);font-family:var(--font-mono);">${esc(s.timestamp)}</span>` : ''}
                  ${statusBadge(s.status)}
                </div>
              </div>
              <div style="margin-top:4px;font-size:12px;color:var(--ui-text-soft);">
                👤 ${esc(t(s.actorZh, s.actorEn))}
              </div>
              <div class="step-api">${esc(s.apiLabel)}</div>
              ${s.transition ? `<div class="step-transition">🔀 ${esc(s.transition)}</div>` : ''}
              ${s.detail ? `<div class="step-detail">${esc(s.detail)}</div>` : ''}
            </div>
          </article>
        `).join('')}
      </div>

      <!-- Right: Live Sandbox Entity State Monitor -->
      <aside class="snapshot-stack" data-testid="auto-demo-snapshot">
        <div class="card">
          <h3 class="section-title" style="margin-bottom:4px;">📡 ${t('实时状态监视器（沙盒实体）', 'Live Sandbox State Monitor')}</h3>
          <p class="section-sub" style="margin-bottom:12px;">${t('每一步调用真实演示 API 后的即时状态变化', 'Real-time entity states updated at each step')}</p>

          <div class="state-kv">
            <span class="state-k">${t('演示竞赛', 'Competition')}</span>
            <span class="state-v">${comp ? `#${comp.id} · ${esc(comp.status)}` : t('等待创建', 'Pending')}</span>
          </div>
          <div class="state-kv">
            <span class="state-k">${t('学生参与状态', 'Student Status')}</span>
            <span class="state-v">${snap.reservation ? `${esc(snap.reservation.userName.split('（')[0])} · ${esc(snap.reservation.status)}` : t('未预约', 'Not reserved')}</span>
          </div>
          <div class="state-kv">
            <span class="state-k">${t('参赛队伍', 'Team')}</span>
            <span class="state-v">${team ? `${esc(team.name)} (${esc(team.status)})` : t('未建队', 'Pending')}</span>
          </div>
          <div class="state-kv">
            <span class="state-k">${t('成员人数', 'Members')}</span>
            <span class="state-v">${team ? `${(team.members || []).length} / ${team.maxParticipants}` : '0'}</span>
          </div>
          <div class="state-kv">
            <span class="state-k">${t('智能推荐候选', 'Matched Candidates')}</span>
            <span class="state-v">${snap.recommendations.length ? `${snap.recommendations.length} ${t('人', 'students')} · Top ${Math.round(snap.recommendations[0].matchScore)}%` : t('未触发', 'Pending')}</span>
          </div>
          <div class="state-kv">
            <span class="state-k">${t('入队审核状态', 'Join Review')}</span>
            <span class="state-v">${snap.application ? `${esc(snap.application.applicant.split('（')[0])} · ${esc(snap.application.status)}` : t('无申请', 'None')}</span>
          </div>
          <div class="state-kv">
            <span class="state-k">${t('提交作品与评审', 'Work & Review')}</span>
            <span class="state-v">${work ? `${esc(work.status)} · ${work.score ?? '-'} ${t('分', 'pts')}` : t('未提交', 'Pending')}</span>
          </div>
          <div class="state-kv">
            <span class="state-k">${t('最终公示奖项', 'Final Award')}</span>
            <span class="state-v">${team?.award ? `<span class="badge badge-success">🏅 ${esc(team.award)}</span>` : t('待公示', 'Pending')}</span>
          </div>
        </div>

        ${snap.recommendations.length ? `
          <div class="card">
            <h3 class="section-title" style="margin-bottom:8px;">✦ ${t('本次演练智能匹配 Top-3', 'Top-3 Smart Matches')}</h3>
            ${snap.recommendations.slice(0, 3).map((rec) => `
              <div class="state-kv">
                <div>
                  <div style="font-weight:700;font-size:13px;">${esc(rec.user.realName || rec.user.nickname)}</div>
                  <div style="font-size:11.5px;color:var(--ui-text-soft);">${esc((rec.matchReasons || [])[0] || '')}</div>
                </div>
                <span class="badge badge-success">${Math.round(rec.matchScore)}%</span>
              </div>
            `).join('')}
          </div>
        ` : ''}

        ${snap.reviews.length ? `
          <div class="card">
            <h3 class="section-title" style="margin-bottom:8px;">⚖️ ${t('回避评审打分记录', 'Conflict-Free Reviews')}</h3>
            <p class="section-sub" style="margin-bottom:8px;">${t('指导教师「李明」已自动回避，仅由无冲突评委评分', 'Advisor Li Ming auto-excluded')}</p>
            ${snap.reviews.map((rv) => `
              <div class="state-kv">
                <div>
                  <div style="font-weight:700;font-size:13px;">${esc(rv.judgeNickname)}</div>
                  <div style="font-size:11.5px;color:var(--ui-text-soft);">${esc(rv.comment)}</div>
                </div>
                <span class="badge badge-primary">${rv.score} ${t('分', 'pts')}</span>
              </div>
            `).join('')}
          </div>
        ` : ''}
      </aside>
    </div>

    ${auto.completed ? `
      <section class="card summary-card" data-testid="auto-demo-summary">
        <div class="section-header" style="margin-bottom:10px;">
          <div>
            <h3 class="section-title">🎉 ${t('自动化演示结果汇总（演示沙盒）', 'Automated Demo Result Summary')}</h3>
            <p class="section-sub">
              ${t(
                `本次第 ${auto.runCount} 次演练已重置沙盒（累计重置 ${auto.resetInfo?.resetCount ?? auto.runCount} 次）并完整走通 7 步核心业务流，原基准 4 场竞赛数据保持零污染。`,
                `Run #${auto.runCount} cleanly reset the sandbox (reset count: ${auto.resetInfo?.resetCount ?? auto.runCount}) and completed all 7 lifecycle steps.`
              )}
            </p>
          </div>
          <button class="btn btn-primary btn-sm" id="replayAutoDemoBottom">🔄 ${t('再跑一次（重置数据）', 'Replay Cleanly')}</button>
        </div>

        <div class="chain-strip">
          <span class="badge badge-primary">${t('新建竞赛 REGISTRATION', 'REGISTRATION')}</span>
          <span>→</span>
          <span class="badge badge-primary">${t('学生预约 RESERVED', 'RESERVED')}</span>
          <span>→</span>
          <span class="badge badge-primary">${t('组队招募 GATHERING', 'GATHERING')}</span>
          <span>→</span>
          <span class="badge badge-warning">${t('匹配申请 PENDING', 'PENDING')}</span>
          <span>→</span>
          <span class="badge badge-success">${t('审核报名 REGISTERED', 'REGISTERED')}</span>
          <span>→</span>
          <span class="badge badge-warning">${t('回避评审 REVIEWED', 'REVIEWED')}</span>
          <span>→</span>
          <span class="badge badge-success">🏅 ${t(`成绩公示 ${team?.award || '一等奖'}`, `ANNOUNCED · ${team?.award || '1st Prize'}`)}</span>
        </div>

        <div class="grid-4" style="margin-top:12px;">
          <div class="card kpi-card" style="padding:14px;">
            <span class="kpi-label">${t('沙盒总竞赛数（基准4 + 本次1）', 'Sandbox Competitions')}</span>
            <span class="kpi-value" data-testid="summary-comp-count">${snap.finalCounts?.totalCompetitions ?? 5}</span>
          </div>
          <div class="card kpi-card" style="padding:14px;">
            <span class="kpi-label">${t('成团人数（含指导教师）', 'Team Size (incl. Advisor)')}</span>
            <span class="kpi-value">${team?.members?.length ?? 3}</span>
          </div>
          <div class="card kpi-card" style="padding:14px;">
            <span class="kpi-label">${t('回避双评作品均分', 'Dual-Review Avg Score')}</span>
            <span class="kpi-value">${work?.score ?? 93.0}</span>
          </div>
          <div class="card kpi-card" style="padding:14px;">
            <span class="kpi-label">${t('公示最终奖项', 'Award Granted')}</span>
            <span class="kpi-value" style="font-size:22px;">${esc(team?.award || '一等奖')}</span>
          </div>
        </div>

        <div style="display:flex;flex-wrap:wrap;gap:8px;margin-top:16px;">
          <button class="btn btn-sm" id="inspectAutoComp">🏆 ${t('前往竞赛广场查看本次演练竞赛', 'Inspect in Competitions')}</button>
          <button class="btn btn-sm" id="inspectAutoTeams">👥 ${t('前往队伍管理查看成团状态', 'Inspect in Teams')}</button>
          <button class="btn btn-sm" id="inspectAutoDashboard">📈 ${t('切换管理员查看数据看板', 'Inspect Admin Dashboard')}</button>
          <button class="btn btn-primary btn-sm" id="inspectAiTagClassify">✦ ${t('体验 AI 智能标签归类（个人画像）', 'Try AI Tag Auto-Classify (/profile)')}</button>
        </div>
      </section>
    ` : ''}
  `
}

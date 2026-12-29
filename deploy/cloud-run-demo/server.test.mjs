import test from 'node:test'
import assert from 'node:assert/strict'
import { EventEmitter } from 'node:events'
import { handleDemoRequest } from './server.mjs'

function invoke(urlPath, { method = 'GET', uid = '2024013001', body } = {}) {
  return new Promise((resolve, reject) => {
    const req = new EventEmitter()
    req.url = urlPath
    req.method = method
    req.headers = { host: 'localhost:8080' }
    if (uid) req.headers.authorization = `Bearer demo-token-${uid}`
    if (body !== undefined) req.headers['content-type'] = 'application/json'

    let statusCode = 200
    let headers = {}
    const chunks = []

    const res = {
      writeHead(code, hdrs = {}) {
        statusCode = code
        headers = hdrs
      },
      end(chunk) {
        if (chunk !== undefined) {
          chunks.push(Buffer.isBuffer(chunk) ? chunk : Buffer.from(String(chunk)))
        }
        const raw = Buffer.concat(chunks).toString('utf8')
        let data = raw
        if (String(headers['Content-Type'] || '').includes('application/json')) {
          try {
            data = JSON.parse(raw)
          } catch {
            // keep string
          }
        }
        resolve({ status: statusCode, headers, data, raw })
      }
    }

    try {
      handleDemoRequest(req, res)
      process.nextTick(() => {
        if (body !== undefined) {
          req.emit('data', Buffer.from(JSON.stringify(body)))
        }
        req.emit('end')
      })
    } catch (err) {
      reject(err)
    }
  })
}

const api = (route, opts = {}) => invoke(`/api${route}`, opts)

test('healthz, /profile SPA route, and boot-time auto-injected demo & tag data work', async () => {
  const health = await invoke('/healthz', { uid: null })
  assert.equal(health.status, 200)
  assert.equal(health.data.status, 'ok')
  assert.equal(health.data.mode, 'demo')

  const profileHtml = await invoke('/profile', { uid: null })
  assert.equal(profileHtml.status, 200)
  assert.match(profileHtml.raw, /SCMS/)
  assert.match(profileHtml.raw, /app\.js/)

  // Verify boot-time auto-injection populated both competition lifecycle data and AI_AUTO tag suggestions
  const comps = await api('/competitions?page=0&size=20', { uid: '2024013001' })
  assert.equal(comps.status, 200)
  assert.equal(comps.data.content.length, 5)
  assert.ok(comps.data.content.some((c) => c.id === 104 && c.status === 'RESULT_ANNOUNCED'))

  const me = await api('/users/me', { uid: '2024013001' })
  assert.equal(me.status, 200)
  const aiFacts = me.data.tagProfile.facts.filter((f) => f.source === 'AI_AUTO')
  assert.ok(aiFacts.length >= 2, 'boot-time auto-injection must populate AI_AUTO tag facts')
  assert.ok(aiFacts.every((f) => f.selected === false), 'AI_AUTO facts must stay unselected until user promotes them')
  assert.ok(
    me.data.tagProfile.recommendedCapabilities.some((c) => c.code === 'MACHINE_LEARNING'),
    'auto-injected AI_AUTO capability tags must surface in recommendedCapabilities'
  )
})

test('AUTO_APPLY preview -> apply persists AI_AUTO facts and refreshes recommendedCapabilities without overwriting selected tags', async () => {
  await api('/demo/automation/reset', { method: 'POST', uid: '1000000001', body: { skipAutoInject: true } })

  const before = await api('/users/me', { uid: '2024013001' })
  assert.equal(before.status, 200)
  const initialSelectedCodes = before.data.tagProfile.selectedCapabilities.map((c) => c.code)
  assert.deepEqual(initialSelectedCodes, ['SPRING_BOOT', 'MYSQL'])

  const text = '使用 Python、机器学习与数据分析开发校园竞赛智能体推荐平台'
  const preview = await api('/tags/auto-classify', {
    method: 'POST',
    uid: '2024013001',
    body: { text, contextType: 'USER_PROFILE' }
  })
  assert.equal(preview.status, 200)
  assert.equal(preview.data.domainCode, 'AI_LLM_APPLICATION')
  assert.equal(preview.data.decision, 'AUTO_APPLY')
  assert.equal(preview.data.degraded, false)
  assert.ok(preview.data.confidence >= 0.75)
  assert.match(preview.data.reason, /沙盒确定性演示规则/)
  assert.ok(preview.data.capabilityCodes.includes('MACHINE_LEARNING'))
  assert.ok(preview.data.capabilityCodes.includes('PYTHON'))
  assert.ok(preview.data.capabilityCodes.includes('DATA_ANALYSIS'))

  const applied = await api('/tags/auto-classify/apply', {
    method: 'POST',
    uid: '2024013001',
    body: { text, contextType: 'USER_PROFILE', targetId: '2024013001', confirmed: false }
  })
  assert.equal(applied.status, 200)
  assert.equal(applied.data.applied, true)
  assert.equal(applied.data.source, 'AI_AUTO')
  assert.equal(applied.data.targetId, '2024013001')

  const after = await api('/users/me', { uid: '2024013001' })
  assert.equal(after.status, 200)
  assert.deepEqual(
    after.data.tagProfile.selectedCapabilities.map((c) => c.code),
    initialSelectedCodes,
    'apply must not overwrite user selected capabilities'
  )
  const recCodes = after.data.tagProfile.recommendedCapabilities.map((c) => c.code)
  assert.ok(recCodes.includes('MACHINE_LEARNING'))
  assert.ok(recCodes.includes('PYTHON'))
  assert.ok(recCodes.includes('DATA_ANALYSIS'))

  const aiFacts = after.data.tagProfile.facts.filter((f) => f.source === 'AI_AUTO')
  assert.equal(aiFacts.length, 3)

  // Promote MACHINE_LEARNING (id=3) into selectedCapabilities
  const promote = await api('/users/me/profile-tags', {
    method: 'PUT',
    uid: '2024013001',
    body: { selectedCapabilityIds: [5, 6, 3] }
  })
  assert.equal(promote.status, 200)
  assert.ok(promote.data.selectedCapabilities.some((c) => c.code === 'MACHINE_LEARNING'))
  const selectedFactCodes = promote.data.facts.filter((f) => f.selected).map((f) => f.tag.code)
  assert.deepEqual(selectedFactCodes, ['SPRING_BOOT', 'MYSQL', 'MACHINE_LEARNING'])
})

test('PENDING_CONFIRM requires confirmed=true before persisting', async () => {
  await api('/demo/automation/reset', { method: 'POST', uid: '1000000001', body: { skipAutoInject: true } })
  const text = '负责产品策划与校园竞赛项目需求梳理'

  const preview = await api('/tags/auto-classify', {
    method: 'POST',
    uid: '2024013001',
    body: { text, contextType: 'USER_PROFILE' }
  })
  assert.equal(preview.status, 200)
  assert.equal(preview.data.domainCode, 'CREATIVE_PRODUCT_OPERATIONS')
  assert.deepEqual(preview.data.capabilityCodes, ['PRODUCT_PLANNING'])
  assert.equal(preview.data.decision, 'PENDING_CONFIRM')
  assert.ok(preview.data.confidence >= 0.5 && preview.data.confidence < 0.75)

  const unconfirmed = await api('/tags/auto-classify/apply', {
    method: 'POST',
    uid: '2024013001',
    body: { text, contextType: 'USER_PROFILE', confirmed: false }
  })
  assert.equal(unconfirmed.status, 200)
  assert.equal(unconfirmed.data.applied, false)

  const confirmed = await api('/tags/auto-classify/apply', {
    method: 'POST',
    uid: '2024013001',
    body: { text, contextType: 'USER_PROFILE', confirmed: true }
  })
  assert.equal(confirmed.status, 200)
  assert.equal(confirmed.data.applied, true)
  assert.equal(confirmed.data.source, 'AI_AUTO')

  const profile = await api('/users/me', { uid: '2024013001' })
  assert.ok(profile.data.tagProfile.recommendedCapabilities.some((c) => c.code === 'PRODUCT_PLANNING'))
})

test('IGNORED and degraded classifications never persist', async () => {
  await api('/demo/automation/reset', { method: 'POST', uid: '1000000001', body: { skipAutoInject: true } })

  const ignoredPreview = await api('/tags/auto-classify', {
    method: 'POST',
    uid: '2024013001',
    body: { text: '平时喜欢打篮球、看电影和听音乐', contextType: 'USER_PROFILE' }
  })
  assert.equal(ignoredPreview.status, 200)
  assert.equal(ignoredPreview.data.decision, 'IGNORED')
  assert.equal(ignoredPreview.data.domainCode, null)
  assert.deepEqual(ignoredPreview.data.capabilityCodes, [])

  const ignoredApply = await api('/tags/auto-classify/apply', {
    method: 'POST',
    uid: '2024013001',
    body: { text: '平时喜欢打篮球、看电影和听音乐', contextType: 'USER_PROFILE', confirmed: true }
  })
  assert.equal(ignoredApply.status, 200)
  assert.equal(ignoredApply.data.applied, false)

  const degradedPreview = await api('/tags/auto-classify', {
    method: 'POST',
    uid: '2024013001',
    body: { text: 'Spring Boot 与 Vue3', contextType: 'USER_PROFILE', simulateDegraded: true }
  })
  assert.equal(degradedPreview.status, 200)
  assert.equal(degradedPreview.data.degraded, true)
  assert.equal(degradedPreview.data.decision, 'IGNORED')

  const degradedApply = await api('/tags/auto-classify/apply', {
    method: 'POST',
    uid: '2024013001',
    body: { text: 'Spring Boot 与 Vue3', contextType: 'USER_PROFILE', confirmed: true, simulateDegraded: true }
  })
  assert.equal(degradedApply.status, 200)
  assert.equal(degradedApply.data.applied, false)
})

test('strict single-domain capability filtering prevents cross-domain leakage', async () => {
  const res = await api('/tags/auto-classify', {
    method: 'POST',
    uid: '2024013001',
    body: {
      text: '专注大模型智能应用、Python、机器学习、数据分析，偶尔也写一点 Vue3 页面',
      contextType: 'USER_PROFILE'
    }
  })
  assert.equal(res.status, 200)
  assert.equal(res.data.domainCode, 'AI_LLM_APPLICATION')
  assert.ok(!res.data.capabilityCodes.includes('VUE3'), 'cross-domain capability VUE3 must be filtered out')
  assert.ok(res.data.capabilityCodes.includes('MACHINE_LEARNING'))
})

test('USER_PROFILE and COMPETITION apply enforce ownership & role authorization', async () => {
  await api('/demo/automation/reset', { method: 'POST', uid: '1000000001', body: { skipAutoInject: true } })

  const studentForbidden = await api('/tags/auto-classify/apply', {
    method: 'POST',
    uid: '2024013001',
    body: { text: 'Python 与机器学习', contextType: 'USER_PROFILE', targetId: '2024013002', confirmed: true }
  })
  assert.equal(studentForbidden.status, 403)

  const deptAllowed = await api('/tags/auto-classify/apply', {
    method: 'POST',
    uid: '1000000002',
    body: { text: 'Python 与机器学习', contextType: 'USER_PROFILE', targetId: '2024013001', confirmed: true }
  })
  assert.equal(deptAllowed.status, 200)
  assert.equal(deptAllowed.data.applied, true)

  const deptForbiddenAdmin = await api('/tags/auto-classify/apply', {
    method: 'POST',
    uid: '1000000002',
    body: { text: 'Python 与机器学习', contextType: 'USER_PROFILE', targetId: '1000000001', confirmed: true }
  })
  assert.equal(deptForbiddenAdmin.status, 403)

  const studentCompForbidden = await api('/tags/auto-classify/apply', {
    method: 'POST',
    uid: '2024013001',
    body: { text: 'Python 与机器学习竞赛', contextType: 'COMPETITION', targetId: '101', confirmed: true }
  })
  assert.equal(studentCompForbidden.status, 403)

  const adminCompOk = await api('/tags/auto-classify/apply', {
    method: 'POST',
    uid: '1000000001',
    body: { text: 'Python 与机器学习竞赛', contextType: 'COMPETITION', targetId: '101', confirmed: true }
  })
  assert.equal(adminCompOk.status, 200)
  assert.equal(adminCompOk.data.applied, true)
})

test('7-step automated demo backend flow and clean reset remain intact', async () => {
  const reset = await api('/demo/automation/reset', { method: 'POST', uid: '1000000002', body: { skipAutoInject: true } })
  assert.equal(reset.status, 200)
  assert.equal(reset.data.baselineCounts.competitions, 4)

  const compRes = await api('/competitions', {
    method: 'POST',
    uid: '1000000002',
    body: {
      name: '测试自动化竞赛',
      level: '校级',
      status: 'REGISTRATION',
      domainTagIds: [1, 2],
      capabilityTagIds: [3, 4, 5, 10]
    }
  })
  assert.equal(compRes.status, 200)
  const compId = compRes.data.id

  const reserve = await api(`/competitions/${compId}/reserve`, { method: 'POST', uid: '2024013001' })
  assert.equal(reserve.status, 200)

  const team = await api('/teams', {
    method: 'POST',
    uid: '2024013001',
    body: { competitionId: compId, name: '测试小队', slogan: 'AI+全栈' }
  })
  assert.equal(team.status, 200)
  const teamId = team.data.id

  const rec = await api('/recruitments', {
    method: 'POST',
    uid: '2024013001',
    body: { teamId, title: '招募前端', requiredSkillIds: [4, 10] }
  })
  assert.equal(rec.status, 200)

  const recs = await api(`/recommendations/teammates/${rec.data.id}`, { uid: '2024013001' })
  assert.equal(recs.status, 200)
  assert.ok(Array.isArray(recs.data) && recs.data.length > 0)

  const app = await api(`/teams/${teamId}/apply`, {
    method: 'POST',
    uid: '2024013002',
    body: { message: '申请加入' }
  })
  assert.equal(app.status, 200)

  const apps = await api(`/teams/${teamId}/applications`, { uid: '2024013001' })
  const pending = apps.data.find((a) => a.status === 'PENDING')
  assert.ok(pending)
  const handle = await api(`/teams/applications/${pending.id}/handle`, {
    method: 'POST',
    uid: '2024013001',
    body: { accept: true }
  })
  assert.equal(handle.status, 200)
  const invite = await api(`/teams/${teamId}/invite`, {
    method: 'POST',
    uid: '2024013001',
    body: { userId: '2000000001' }
  })
  assert.equal(invite.status, 200)
  const reg = await api(`/teams/${teamId}/register`, { method: 'POST', uid: '2024013001' })
  assert.equal(reg.status, 200)

  const work = await api('/works', {
    method: 'POST',
    uid: '2024013001',
    body: { teamId, title: '智能竞赛系统', summary: 'AI推荐与标签归类' }
  })
  assert.equal(work.status, 200)
  const workId = work.data.id

  const startRev = await api(`/competitions/${compId}/start-review`, { method: 'POST', uid: '1000000002' })
  assert.equal(startRev.status, 200)

  const rv1 = await api('/reviews', {
    method: 'POST',
    uid: '3000000001',
    body: { workId, scores: { 技术创新性: 94, 工程完整性: 92 }, comment: '完成度高' }
  })
  const rv2 = await api('/reviews', {
    method: 'POST',
    uid: '2000000002',
    body: { workId, scores: { 技术创新性: 95, 工程完整性: 93 }, comment: '创新性强' }
  })
  assert.equal(rv1.status, 200)
  assert.equal(rv2.status, 200)

  const announce = await api(`/competitions/${compId}/announce`, { method: 'POST', uid: '1000000001' })
  assert.equal(announce.status, 200)
  const stats = await api('/statistics/overview', { uid: '1000000001' })
  assert.equal(stats.status, 200)
  assert.equal(stats.data.totalCompetitions, 5)
})

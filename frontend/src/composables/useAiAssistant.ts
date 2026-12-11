import { computed, ref, watch } from 'vue'
import type { RouteLocationNormalizedLoaded, Router } from 'vue-router'
import type { AiAssistantMode, AiChatRequest, AiChatResponse, AiReferenceDto, SuggestedQuestion, SuggestedQuestionsResponse } from '@/api/ai-assistant'
import { getSuggestedQuestions } from '@/api/ai-assistant'
import { useI18n } from 'vue-i18n'

export const SYSTEM_ASSISTANT_UID = 'SYS_AST_99'
const PANEL_STORAGE_KEY = 'scms_ai_panel_state'

export type AiPanelMessage = {
  id: string
  role: 'assistant' | 'user'
  content: string
  response?: AiChatResponse | null
  createdAt: string
}

type QuickAction = {
  label: string
  prompt: string
}

type StatusTone = 'emerald' | 'slate' | 'amber'

const restoreMessages = (): AiPanelMessage[] => {
  try {
    const raw = sessionStorage.getItem(PANEL_STORAGE_KEY)
    if (!raw) {
      return []
    }
    const parsed = JSON.parse(raw)
    if (!Array.isArray(parsed) || parsed.length === 0) {
      return []
    }
    return parsed
  } catch (error) {
    console.error('Failed to restore AI panel state:', error)
    return []
  }
}

const panelMessages = ref<AiPanelMessage[]>(restoreMessages())
const currentMode = ref<AiAssistantMode>('CONSULT')
const sending = ref(false)
const suggestedQuestions = ref<SuggestedQuestion[]>([])
const suggestedQuestionsMode = ref<AiAssistantMode>('CONSULT')
const loadingQuestions = ref(false)

const persistMessages = () => {
  sessionStorage.setItem(PANEL_STORAGE_KEY, JSON.stringify(panelMessages.value.slice(-18)))
}

export const useAiAssistant = () => {
  const { t, locale } = useI18n()

  const createWelcomeMessage = (): AiPanelMessage => ({
    id: `welcome-${Date.now()}`,
    role: 'assistant',
    content: t('aiAssistant.welcome'),
    createdAt: new Date().toISOString()
  })

  const ensurePanelMessages = () => {
    if (panelMessages.value.length === 0) {
      panelMessages.value = [createWelcomeMessage()]
      persistMessages()
      return
    }
    if (
      panelMessages.value.length === 1 &&
      panelMessages.value[0]?.id.startsWith('welcome-') &&
      panelMessages.value[0]?.role === 'assistant' &&
      !panelMessages.value[0]?.response
    ) {
      panelMessages.value = [{
        ...panelMessages.value[0],
        content: t('aiAssistant.welcome')
      }]
      persistMessages()
    }
  }

  ensurePanelMessages()
  watch(locale, ensurePanelMessages)

  const modeLabels = computed<Record<AiAssistantMode, string>>(() => ({
    CONSULT: t('aiAssistant.modes.CONSULT'),
    SKILL_ANALYSIS: t('aiAssistant.modes.SKILL_ANALYSIS'),
    TEAM_SUGGESTION: t('aiAssistant.modes.TEAM_SUGGESTION')
  }))

  const modePlaceholders = computed<Record<AiAssistantMode, string>>(() => ({
    CONSULT: t('aiAssistant.placeholders.CONSULT'),
    SKILL_ANALYSIS: t('aiAssistant.placeholders.SKILL_ANALYSIS'),
    TEAM_SUGGESTION: t('aiAssistant.placeholders.TEAM_SUGGESTION')
  }))

  const lastResponse = computed(() => {
    for (let index = panelMessages.value.length - 1; index >= 0; index -= 1) {
      const item = panelMessages.value[index]
      if (item.response) {
        return item.response
      }
    }
    return null
  })

  const recentSummary = computed(() => lastResponse.value?.reply || '')

  const recentTitle = computed(() => {
    if (!lastResponse.value) {
      return ''
    }
    return modeLabels.value[lastResponse.value.mode]
  })

  const appendUserMessage = (content: string) => {
    panelMessages.value.push({
      id: `user-${Date.now()}-${Math.random().toString(16).slice(2, 8)}`,
      role: 'user',
      content,
      createdAt: new Date().toISOString()
    })
    persistMessages()
  }

  const appendAssistantResponse = (response: AiChatResponse) => {
    panelMessages.value.push({
      id: `assistant-${Date.now()}-${Math.random().toString(16).slice(2, 8)}`,
      role: 'assistant',
      content: response.reply,
      response,
      createdAt: new Date().toISOString()
    })
    persistMessages()
  }

  const resetPanelConversation = () => {
    panelMessages.value = [createWelcomeMessage()]
    currentMode.value = 'CONSULT'
    persistMessages()
  }

  const resolveContext = (route: RouteLocationNormalizedLoaded) => {
    const queryCompetitionId = typeof route.query.competitionId === 'string' ? Number(route.query.competitionId) : NaN
    const queryTeamId = typeof route.query.teamId === 'string' ? Number(route.query.teamId) : NaN
    const routeCompetitionId = typeof route.params.id === 'string' && route.path.startsWith('/competition/')
      ? Number(route.params.id)
      : NaN

    return {
      competitionId: Number.isFinite(queryCompetitionId)
        ? queryCompetitionId
        : (Number.isFinite(routeCompetitionId) ? routeCompetitionId : undefined),
      teamId: Number.isFinite(queryTeamId) ? queryTeamId : undefined
    }
  }

  const buildChatRequest = (message: string, mode: AiAssistantMode, route: RouteLocationNormalizedLoaded): AiChatRequest => {
    const context = resolveContext(route)
    return {
      message,
      mode,
      competitionId: mode === 'CONSULT' ? context.competitionId : undefined,
      teamId: (mode === 'TEAM_SUGGESTION' || mode === 'CONSULT') ? context.teamId : undefined
    }
  }

  const buildQuickAction = (mode: AiAssistantMode, route: RouteLocationNormalizedLoaded): QuickAction => {
    const context = resolveContext(route)
    if (mode === 'SKILL_ANALYSIS') {
      return {
        label: t('aiAssistant.quickActions.skill.label'),
        prompt: t('aiAssistant.quickActions.skill.prompt')
      }
    }
    if (mode === 'TEAM_SUGGESTION') {
      return {
        label: t('aiAssistant.quickActions.team.label'),
        prompt: context.teamId
          ? t('aiAssistant.quickActions.team.promptWithTeam')
          : t('aiAssistant.quickActions.team.promptWithoutTeam')
      }
    }
    return {
      label: t('aiAssistant.quickActions.consult.label'),
      prompt: context.competitionId
        ? t('aiAssistant.quickActions.consult.promptWithCompetition')
        : t('aiAssistant.quickActions.consult.promptDefault')
    }
  }

  const getQuickQuestions = (mode: AiAssistantMode, route: RouteLocationNormalizedLoaded): QuickAction[] => {
    return suggestedQuestions.value.map(q => ({ label: q.label, prompt: q.prompt }))
  }

  const fetchSuggestedQuestions = async (route: RouteLocationNormalizedLoaded) => {
    const context = resolveContext(route)
    loadingQuestions.value = true
    try {
      const res: SuggestedQuestionsResponse = await getSuggestedQuestions(context.competitionId, context.teamId)
      suggestedQuestions.value = res.questions
      suggestedQuestionsMode.value = res.mode
    } catch {
      suggestedQuestions.value = []
    } finally {
      loadingQuestions.value = false
    }
  }


  const isModeAvailable = (mode: AiAssistantMode, roles: string[] = []) => {
    const isStudent = roles.includes('ROLE_STUDENT')
    const isTeacherOrExpert = roles.includes('ROLE_TEACHER') || roles.includes('ROLE_EXPERT')
    const isAdmin = roles.includes('ROLE_ADMIN') || roles.includes('ROLE_DEPT_ADMIN')

    if (mode === 'CONSULT') {
      return true
    }
    if (mode === 'SKILL_ANALYSIS') {
      return isStudent || isTeacherOrExpert
    }
    if (mode === 'TEAM_SUGGESTION') {
      return isStudent && !isAdmin
    }
    return false
  }

  const getModeDisabledReason = (mode: AiAssistantMode, roles: string[] = []) => {
    if (isModeAvailable(mode, roles)) {
      return ''
    }
    if (mode === 'SKILL_ANALYSIS') {
      return t('aiAssistant.permissions.skillUnavailable')
    }
    if (mode === 'TEAM_SUGGESTION') {
      return t('aiAssistant.permissions.teamUnavailable')
    }
    return ''
  }

  const getStatusMeta = (response?: AiChatResponse | null): { label: string; detail: string; tone: StatusTone } => {
    if (!response) {
      return {
        label: t('aiAssistant.status.rulesLabel'),
        detail: t('aiAssistant.status.rulesDetail'),
        tone: 'slate'
      }
    }
    if (response.responseSource === 'LLM' && !response.degraded) {
      return {
        label: response.modelName || t('aiAssistant.status.connectedLabel'),
        detail: t('aiAssistant.status.connectedDetail'),
        tone: 'emerald'
      }
    }
    if (response.responseSource === 'FALLBACK' && !response.degraded) {
      return {
        label: t('aiAssistant.status.rulesLabel'),
        detail: t('aiAssistant.status.rulesDataDetail'),
        tone: 'slate'
      }
    }
    if (response.warning?.includes('当前仅启用规则助理')) {
      return {
        label: t('aiAssistant.status.rulesLabel'),
        detail: t('aiAssistant.status.rulesOnlyDetail'),
        tone: 'slate'
      }
    }
    return {
      label: t('aiAssistant.status.degradedLabel'),
      detail: t('aiAssistant.status.degradedDetail'),
      tone: 'amber'
    }
  }

  const openReference = (router: Router, reference: AiReferenceDto) => {
    if (!reference.url) {
      return
    }
    if (reference.url.startsWith('/')) {
      router.push(reference.url)
      return
    }
    window.open(reference.url, '_blank', 'noopener,noreferrer')
  }

  return {
    currentMode,
    panelMessages,
    sending,
    recentSummary,
    recentTitle,
    modeLabels,
    modePlaceholders,
    appendUserMessage,
    appendAssistantResponse,
    resetPanelConversation,
    resolveContext,
    buildChatRequest,
    buildQuickAction,
    getQuickQuestions,
    suggestedQuestions,
    suggestedQuestionsMode,
    loadingQuestions,
    fetchSuggestedQuestions,
    isModeAvailable,
    getModeDisabledReason,
    getStatusMeta,
    openReference
  }
}

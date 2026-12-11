<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ChatDotRound, MagicStick, Minus, Promotion, Reading } from '@element-plus/icons-vue'
import { aiChat, type AiAssistantMode, type AiChatRequest } from '@/api/ai-assistant'
import { useAiAssistant, SYSTEM_ASSISTANT_UID } from '@/composables/useAiAssistant'
import { useAuthStore } from '@/stores/auth'
import AiResponseCard from '@/components/AiResponseCard.vue'
import { useI18n } from 'vue-i18n'
import { useAiAssistantFloating } from '@/composables/useAiAssistantFloating'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const { t } = useI18n()
const { getStoredAiAssistantPosition, persistAiAssistantPosition } = useAiAssistantFloating()

const visible = ref(false)
const input = ref('')
const bodyRef = ref<HTMLElement | null>(null)
const panelRef = ref<HTMLElement | null>(null)

const FLOATING_MARGIN = 16
const LAUNCHER_SIZE = 64
const DRAG_THRESHOLD = 6

const {
  panelMessages,
  sending,
  recentSummary,
  recentTitle,
  appendUserMessage,
  appendAssistantResponse,
  resetPanelConversation,
  resolveContext,
  buildChatRequest,
  getQuickQuestions,
  fetchSuggestedQuestions,
  loadingQuestions,
  getStatusMeta,
} = useAiAssistant()

const userRoles = computed(() => authStore.user?.roles || [])
const quickQuestions = computed(() => getQuickQuestions('CONSULT', route))
const showRecentSummary = computed(() => Boolean(recentSummary.value) && panelMessages.value.length === 0)
const floatingPosition = reactive({
  right: 24,
  bottom: 24
})
const dragState = reactive({
  active: false,
  suppressClick: false,
  pointerId: null as number | null,
  pressX: 0,
  pressY: 0,
  startRight: 24,
  startBottom: 24
})

const currentStatus = computed(() => {
  for (let index = panelMessages.value.length - 1; index >= 0; index -= 1) {
    const response = panelMessages.value[index]?.response
    if (response) {
      return getStatusMeta(response)
    }
  }
  return getStatusMeta(null)
})

const statusClass = computed(() => {
  if (currentStatus.value.tone === 'emerald') {
    return 'border-emerald-200 bg-emerald-50/80 text-emerald-700'
  }
  if (currentStatus.value.tone === 'amber') {
    return 'border-amber-200 bg-amber-50/90 text-amber-700'
  }
  return 'border-slate-200 bg-slate-100 text-slate-700'
})

const scrollToBottom = () => {
  if (bodyRef.value) {
    bodyRef.value.scrollTop = bodyRef.value.scrollHeight
  }
}

watch(() => panelMessages.value.length, () => nextTick(scrollToBottom))

const clampFloatingPosition = (right: number, bottom: number) => {
  if (typeof window === 'undefined') {
    return { right, bottom }
  }

  const width = LAUNCHER_SIZE
  const height = LAUNCHER_SIZE
  const maxRight = Math.max(FLOATING_MARGIN, window.innerWidth - width - FLOATING_MARGIN)
  const maxBottom = Math.max(FLOATING_MARGIN, window.innerHeight - height - FLOATING_MARGIN)

  return {
    right: Math.min(Math.max(right, FLOATING_MARGIN), maxRight),
    bottom: Math.min(Math.max(bottom, FLOATING_MARGIN), maxBottom)
  }
}

const applyFloatingPosition = (right: number, bottom: number) => {
  const next = clampFloatingPosition(right, bottom)
  floatingPosition.right = next.right
  floatingPosition.bottom = next.bottom
}

const releaseDrag = () => {
  if (dragState.active) {
    persistAiAssistantPosition({
      right: floatingPosition.right,
      bottom: floatingPosition.bottom
    })
  }
  dragState.active = false
  dragState.pointerId = null
  document.body.style.userSelect = ''
  document.body.style.cursor = ''
}

const handleGlobalPointerMove = (event: PointerEvent) => {
  if (dragState.pointerId === null) {
    return
  }

  const deltaX = event.clientX - dragState.pressX
  const deltaY = event.clientY - dragState.pressY

  if (!dragState.active && (Math.abs(deltaX) > DRAG_THRESHOLD || Math.abs(deltaY) > DRAG_THRESHOLD)) {
    dragState.active = true
    dragState.suppressClick = true
    document.body.style.userSelect = 'none'
    document.body.style.cursor = 'grabbing'
  }

  if (dragState.active) {
    applyFloatingPosition(dragState.startRight - deltaX, dragState.startBottom - deltaY)
  }
}

const handleGlobalPointerUp = () => {
  const shouldSuppress = dragState.active
  releaseDrag()
  if (shouldSuppress) {
    window.setTimeout(() => {
      dragState.suppressClick = false
    }, 120)
  }
}

const startPress = (event: PointerEvent, source: 'launcher' | 'header') => {
  const target = event.target as HTMLElement | null
  if (source === 'header' && target?.closest('button, a, input, textarea, .el-button, .el-input, .el-textarea')) {
    return
  }

  if (event.button !== undefined && event.button !== 0) {
    return
  }

  dragState.pointerId = event.pointerId
  dragState.pressX = event.clientX
  dragState.pressY = event.clientY
  dragState.startRight = floatingPosition.right
  dragState.startBottom = floatingPosition.bottom
}

const togglePanel = () => {
  if (dragState.suppressClick || dragState.active) {
    return
  }
  visible.value = !visible.value
}



const sendPrompt = async (prompt: string) => {
  if (!prompt.trim() || sending.value) {
    return
  }

  appendUserMessage(prompt)
  input.value = ''
  sending.value = true

  try {
    const response = await aiChat(buildChatRequest(prompt, 'CONSULT', route))
    appendAssistantResponse(response)
  } catch (error: any) {
    ElMessage.error(error.message || t('chat.sendFailed'))
  } finally {
    sending.value = false
  }
}

const handleTeamSelect = async (teamId: number) => {
  const lastUserMsg = [...panelMessages.value].reverse().find(m => m.role === 'user')
  if (!lastUserMsg) return
  const context = resolveContext(route)
  const request: AiChatRequest = {
    message: lastUserMsg.content,
    mode: 'CONSULT',
    competitionId: context.competitionId,
    teamId
  }
  sending.value = true
  try {
    const response = await aiChat(request)
    appendAssistantResponse(response)
  } catch (error: any) {
    ElMessage.error(error.message || t('chat.sendFailed'))
  } finally {
    sending.value = false
  }
}

const openChatPage = () => {
  const context = resolveContext(route)
  router.push({
    path: '/chat',
    query: {
      targetId: SYSTEM_ASSISTANT_UID,
      type: 'USER',
      competitionId: context.competitionId,
      teamId: context.teamId
    }
  })
}

watch(visible, async (isVisible) => {
  await nextTick()
  if (isVisible) {
    scrollToBottom()
  }
})


const handleViewportResize = async () => {
  await nextTick()
  applyFloatingPosition(floatingPosition.right, floatingPosition.bottom)
}

onMounted(() => {
  const storedPosition = getStoredAiAssistantPosition()
  if (storedPosition) {
    floatingPosition.right = storedPosition.right
    floatingPosition.bottom = storedPosition.bottom
  }

  window.addEventListener('pointermove', handleGlobalPointerMove)
  window.addEventListener('pointerup', handleGlobalPointerUp)
  window.addEventListener('pointercancel', handleGlobalPointerUp)
  window.addEventListener('resize', handleViewportResize)

  nextTick(() => {
    applyFloatingPosition(floatingPosition.right, floatingPosition.bottom)
  })
})

onBeforeUnmount(() => {
  window.removeEventListener('pointermove', handleGlobalPointerMove)
  window.removeEventListener('pointerup', handleGlobalPointerUp)
  window.removeEventListener('pointercancel', handleGlobalPointerUp)
  window.removeEventListener('resize', handleViewportResize)
  document.body.style.userSelect = ''
  document.body.style.cursor = ''
})
</script>

<template>
  <div
    class="ai-shell"
    :class="{ 'ai-shell--dragging': dragState.active }"
    :style="{ right: `${floatingPosition.right}px`, bottom: `${floatingPosition.bottom}px` }"
  >
    <transition name="ai-panel-morph">
      <div
        v-if="visible"
        ref="panelRef"
        class="ai-panel mb-4"
      >
        <div
          class="ai-panel__header ai-panel__drag-region"
          @pointerdown="startPress($event, 'header')"
        >
          <div class="flex items-start justify-between gap-4">
            <div>
              <div class="ai-panel__eyebrow">
                <el-icon><MagicStick /></el-icon>
                {{ t('aiAssistant.eyebrow') }}
              </div>
              <h3 class="ai-panel__title">{{ t('aiAssistant.title') }}</h3>
              <p class="ai-panel__subtitle line-clamp-2">{{ t('aiAssistant.subtitle') }}</p>
            </div>
            <div class="flex items-center gap-1">
              <el-button text class="!px-2 !text-[var(--ui-text-soft)] hover:!text-[var(--ui-primary)]" @click="resetPanelConversation">
                {{ t('common.reset') }}
              </el-button>
              <el-button
                text
                class="!px-2 !text-[var(--ui-text-soft)] hover:!text-[var(--ui-primary)]"
                :aria-label="t('aiAssistant.minimize')"
                @click="visible = false"
              >
                <el-icon><Minus /></el-icon>
              </el-button>
            </div>
          </div>

          <div class="mt-3 flex flex-wrap items-center gap-2">
            <span class="ai-panel__pill" :class="statusClass">
              {{ currentStatus.label }}
            </span>
          </div>

          <div v-if="loadingQuestions" class="text-xs text-[var(--ui-text-soft)] py-2">{{ t('aiAssistant.loading') }}</div>
          <div v-else-if="!quickQuestions.length" class="text-xs text-[var(--ui-text-soft)] py-2">暂无推荐问题，可直接输入提问</div>
          <div v-else class="ai-panel__question-row">
            <button
              v-for="action in quickQuestions"
              :key="action.label"
              class="ai-panel__question"
              @click="sendPrompt(action.prompt)"
            >
              {{ action.label }}
            </button>
          </div>
        </div>

          <div class="ai-panel__quick-action">
            <div class="min-w-0">
              <div class="text-xs font-semibold text-[var(--ui-text)]">开始咨询</div>
              <p class="mt-1 line-clamp-2 text-[11px] leading-4 text-[var(--ui-text-soft)]">基于竞赛和队伍上下文，智能匹配推荐问题</p>
            </div>
          </div>
        <div ref="bodyRef" class="ai-panel__body">
          <div v-if="showRecentSummary" class="ai-panel__summary">
            <div class="text-[11px] font-semibold uppercase tracking-[0.16em] text-[var(--ui-text-faint)]">{{ t('aiAssistant.recentSummary') }}</div>
            <div class="mt-2 text-sm font-semibold text-[var(--ui-text)]">{{ recentTitle }}</div>
            <p class="mt-1 line-clamp-3 text-xs leading-5 text-[var(--ui-text-soft)]">{{ recentSummary }}</p>
          </div>

          <div
            v-for="message in panelMessages"
            :key="message.id"
            class="flex"
            :class="message.role === 'user' ? 'justify-end' : 'justify-start'"
          >
            <div v-if="message.role === 'assistant' && message.response" class="max-w-[92%]">
              <AiResponseCard :response="message.response" compact @select-team="handleTeamSelect" />
            </div>
            <div
              v-else
              class="max-w-[88%] rounded-3xl px-4 py-3 text-sm leading-6 shadow-sm"
              :class="message.role === 'user' ? 'rounded-br-md bg-[var(--ui-primary)] text-white' : 'rounded-bl-md border border-[var(--ui-border)] bg-[var(--ui-surface)] text-[var(--ui-text)]'"
            >
              <p class="whitespace-pre-wrap">{{ message.content }}</p>
            </div>
          </div>

          <div v-if="sending" class="flex justify-start">
            <div class="rounded-3xl rounded-bl-md border border-[var(--ui-border)] bg-[var(--ui-surface)] px-4 py-3 text-sm text-[var(--ui-text-soft)] shadow-sm">
              {{ t('aiAssistant.loading') }}
            </div>
          </div>
        </div>

        <div class="ai-panel__footer">
          <div class="mb-3 flex items-center justify-between gap-3">
            <p class="line-clamp-1 text-xs text-[var(--ui-text-soft)]">{{ currentStatus.detail }}</p>
            <el-button text class="!px-0 !text-[var(--ui-primary)]" @click="openChatPage">
              {{ t('aiAssistant.openInChat') }}
            </el-button>
          </div>
          <div class="flex items-end gap-3">
            <el-input
              v-model="input"
              type="textarea"
              :rows="2"
              resize="none"
              :placeholder="t('aiAssistant.placeholders.CONSULT')"
              @keydown.enter.prevent="sendPrompt(input)"
            />
            <el-button
              type="primary"
              class="!h-11 !rounded-2xl !border-0 !bg-[var(--ui-primary)]"
              :disabled="sending || !input.trim()"
              @click="sendPrompt(input)"
            >
              <el-icon><Promotion /></el-icon>
            </el-button>
          </div>
        </div>
      </div>
    </transition>

    <button
      class="ai-launcher group"
      :class="{ 'ai-launcher--ghost': visible }"
      @pointerdown="startPress($event, 'launcher')"
      @click="togglePanel"
    >
      <el-icon :size="28"><ChatDotRound /></el-icon>
    </button>
  </div>
</template>

<style scoped>
.ai-shell {
  position: fixed;
  z-index: 80;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
}

.ai-shell--dragging {
  transition: none;
}

.ai-shell--dragging .ai-panel,
.ai-shell--dragging .ai-launcher {
  filter: saturate(1.06);
}

.ai-panel {
  position: relative;
  width: min(440px, calc(100vw - 24px));
  max-height: min(760px, calc(100vh - 96px));
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border-radius: 28px;
  border: 1px solid var(--ui-border);
  background: color-mix(in srgb, var(--ui-surface) 94%, white 6%);
  box-shadow: 0 28px 80px rgba(15, 23, 42, 0.14);
  backdrop-filter: blur(20px);
  transform-origin: calc(100% - 32px) calc(100% + 48px);
  transition: box-shadow 0.24s ease, border-color 0.24s ease, transform 0.24s ease, filter 0.24s ease;
}

.ai-panel::after {
  content: '';
  position: absolute;
  inset: 0;
  border-radius: inherit;
  pointer-events: none;
  opacity: 0;
  box-shadow: inset 0 0 0 1px rgba(var(--ui-primary-rgb), 0.1);
  transition: opacity 0.24s ease, box-shadow 0.24s ease;
}

.ai-shell--dragging .ai-panel {
  transform: translateY(-6px) scale(1.01);
  border-color: color-mix(in srgb, var(--ui-primary) 34%, var(--ui-border));
  box-shadow:
    0 34px 90px rgba(15, 23, 42, 0.18),
    0 0 0 10px rgba(var(--ui-primary-rgb), 0.1);
}

.ai-shell--dragging .ai-panel::after {
  opacity: 1;
  box-shadow:
    inset 0 0 0 1px rgba(var(--ui-primary-rgb), 0.16),
    inset 0 18px 36px rgba(var(--ui-primary-rgb), 0.04);
}

.ai-panel__header {
  padding: 16px 16px 12px;
  border-bottom: 1px solid var(--ui-border);
  background:
    linear-gradient(180deg, color-mix(in srgb, var(--ui-primary-soft) 42%, white) 0%, color-mix(in srgb, var(--ui-surface) 94%, white 6%) 100%);
}

.ai-panel__drag-region {
  cursor: grab;
  touch-action: none;
}

.ai-shell--dragging .ai-panel__drag-region {
  cursor: grabbing;
}

.ai-shell--dragging .ai-panel__header {
  background:
    linear-gradient(180deg, color-mix(in srgb, var(--ui-primary-soft) 58%, white) 0%, color-mix(in srgb, var(--ui-surface) 96%, white 4%) 100%);
}

.ai-panel__eyebrow {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 0.72rem;
  font-weight: 700;
  letter-spacing: 0.16em;
  text-transform: uppercase;
  color: var(--ui-primary-strong);
}

.ai-panel__title {
  margin-top: 8px;
  font-size: 1rem;
  font-weight: 700;
  color: var(--ui-text);
}

.ai-panel__subtitle {
  margin-top: 3px;
  font-size: 0.74rem;
  line-height: 1.45;
  color: var(--ui-text-soft);
}

.ai-panel__pill {
  border-radius: 999px;
  border: 1px solid var(--ui-border);
  padding: 6px 10px;
  font-size: 11px;
  font-weight: 600;
}

.ai-panel__pill--primary {
  border-color: color-mix(in srgb, var(--ui-primary) 24%, var(--ui-border));
  background: color-mix(in srgb, var(--ui-primary) 10%, transparent);
  color: var(--ui-primary-strong);
}

.ai-panel__mode-row {
  margin-top: 12px;
  display: flex;
  gap: 10px;
  overflow-x: auto;
  padding-bottom: 2px;
  scrollbar-width: none;
}

.ai-panel__mode-row::-webkit-scrollbar {
  display: none;
}

.ai-panel__mode {
  min-width: 108px;
  flex: 1 0 0;
  padding: 9px 10px;
  border-radius: 14px;
  border: 1px solid var(--ui-border);
  text-align: left;
  transition: all 0.2s ease;
}

.ai-panel__mode-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.ai-panel__mode-help {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 999px;
  color: var(--ui-text-faint);
  background: color-mix(in srgb, var(--ui-surface) 85%, white 15%);
  transition: all 0.2s ease;
}

.ai-panel__mode-help:hover {
  color: var(--ui-primary-strong);
  background: color-mix(in srgb, var(--ui-primary) 10%, white 90%);
}

.ai-panel__mode--idle {
  background: color-mix(in srgb, var(--ui-surface-soft) 88%, white 12%);
  color: var(--ui-text-soft);
}

.ai-panel__mode--idle:hover {
  border-color: color-mix(in srgb, var(--ui-primary) 18%, var(--ui-border));
  background: var(--ui-surface);
}

.ai-panel__mode--active {
  border-color: color-mix(in srgb, var(--ui-primary) 24%, var(--ui-border));
  background: color-mix(in srgb, var(--ui-primary) 10%, white 90%);
  color: var(--ui-primary-strong);
  box-shadow: var(--ui-shadow-sm);
}

.ai-panel__quick-action {
  margin-top: 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  border: 1px solid var(--ui-border);
  border-radius: 16px;
  background: color-mix(in srgb, var(--ui-surface-soft) 90%, white 10%);
  padding: 10px 12px;
}

.ai-panel__question-row {
  margin-top: 10px;
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding-bottom: 2px;
  scrollbar-width: none;
}

.ai-panel__question-row::-webkit-scrollbar {
  display: none;
}

.ai-panel__question {
  flex-shrink: 0;
  border-radius: 999px;
  border: 1px solid var(--ui-border);
  background: var(--ui-surface);
  padding: 6px 11px;
  font-size: 11px;
  color: var(--ui-text-soft);
  transition: all 0.2s ease;
}

.ai-panel__question:hover {
  border-color: color-mix(in srgb, var(--ui-primary) 24%, var(--ui-border));
  color: var(--ui-primary-strong);
}

.ai-panel__body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  background: color-mix(in srgb, var(--ui-surface-soft) 68%, white 32%);
  padding: 14px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.ai-panel__summary {
  border-radius: 18px;
  border: 1px solid var(--ui-border);
  background: color-mix(in srgb, var(--ui-surface) 94%, white 6%);
  padding: 14px;
}

.ai-panel__footer {
  border-top: 1px solid var(--ui-border);
  background: color-mix(in srgb, var(--ui-surface) 96%, white 4%);
  padding: 12px 14px 14px;
}

.ai-launcher {
  position: relative;
  display: flex;
  height: 64px;
  width: 64px;
  align-items: center;
  justify-content: center;
  border-radius: 999px;
  background: linear-gradient(135deg, var(--ui-primary-strong) 0%, var(--ui-primary) 100%);
  color: white;
  box-shadow: 0 18px 35px rgba(var(--ui-primary-rgb), 0.28);
  transition: transform 0.24s ease, border-radius 0.28s ease, box-shadow 0.24s ease, opacity 0.2s ease;
  touch-action: none;
}

.ai-launcher:hover {
  transform: translateY(-2px);
}

.ai-launcher--ghost {
  opacity: 0;
  pointer-events: none;
  transform: none;
}

.ai-launcher::after {
  content: '';
  position: absolute;
  inset: -8px;
  border-radius: 999px;
  pointer-events: none;
  opacity: 0;
  background: radial-gradient(circle, rgba(var(--ui-primary-rgb), 0.24) 0%, rgba(var(--ui-primary-rgb), 0.08) 42%, transparent 72%);
  transform: scale(0.9);
  transition: opacity 0.22s ease, transform 0.22s ease;
}

.ai-shell--dragging .ai-launcher {
  transform: translateY(-4px) scale(1.06) rotate(-5deg);
  box-shadow:
    0 26px 42px rgba(var(--ui-primary-rgb), 0.34),
    0 0 0 8px rgba(var(--ui-primary-rgb), 0.12);
}

.ai-shell--dragging .ai-launcher::after {
  opacity: 1;
  transform: scale(1.08);
}

.ai-panel-morph-enter-active,
.ai-panel-morph-leave-active {
  transition:
    opacity 0.26s ease,
    transform 0.32s cubic-bezier(0.2, 0.9, 0.2, 1),
    border-radius 0.32s cubic-bezier(0.2, 0.9, 0.2, 1),
    filter 0.26s ease;
}

.ai-panel-morph-enter-from,
.ai-panel-morph-leave-to {
  opacity: 0;
  transform: translateY(20px) scale(0.14);
  border-radius: 999px;
  filter: saturate(0.92) blur(1.5px);
}

.ai-panel-morph-enter-to,
.ai-panel-morph-leave-from {
  opacity: 1;
  transform: translateY(0) scale(1);
  border-radius: 28px;
  filter: saturate(1) blur(0);
}

@media (max-width: 640px) {
  .ai-panel {
    width: min(100vw - 20px, 440px);
    max-height: min(720px, calc(100vh - 84px));
    border-radius: 24px;
  }

  .ai-panel__quick-action {
    flex-direction: column;
    align-items: stretch;
  }

  .ai-panel__mode {
    min-width: 132px;
  }
}
</style>

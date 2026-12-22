<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import type { AiChatResponse } from '@/api/ai-assistant'
import { useAiAssistant } from '@/composables/useAiAssistant'
import { getUserDisplayName } from '@/utils/user'
import { useI18n } from 'vue-i18n'
import { getMatchPercent } from '@/utils/match'

const props = withDefaults(defineProps<{
  response: AiChatResponse
  compact?: boolean
}>(), {
  compact: false
})

const emit = defineEmits<{
  (e: 'select-team', teamId: number): void
}>()

const router = useRouter()
const { t } = useI18n()
const { getStatusMeta, openReference } = useAiAssistant()

const statusMeta = computed(() => getStatusMeta(props.response))
const visibleReferences = computed(() => (props.response.references || []).slice(0, props.compact ? 2 : 6))
const visibleStrengths = computed(() => (props.response.skillAnalysis?.strengths || []).slice(0, props.compact ? 3 : 6))
const visibleWeaknesses = computed(() => (props.response.skillAnalysis?.weaknesses || []).slice(0, props.compact ? 2 : 5))
const visibleSuggestedTags = computed(() => (props.response.skillAnalysis?.suggestedTags || []).slice(0, props.compact ? 3 : 6))
const visibleCompetitionTypes = computed(() => (props.response.skillAnalysis?.suitableCompetitionTypes || []).slice(0, props.compact ? 3 : 6))
const visibleMissingSkills = computed(() => (props.response.teamSuggestion?.missingSkills || []).slice(0, props.compact ? 3 : 6))
const visibleSuggestions = computed(() => {
  const items = props.response.teamSuggestion?.nextSteps || props.response.skillAnalysis?.profileCompletionSuggestions || props.response.suggestions || []
  return items.slice(0, props.compact ? 3 : 6)
})

const statusClass = computed(() => {
  if (statusMeta.value.tone === 'emerald') {
    return 'border-emerald-200 bg-emerald-50/80 text-emerald-700 dark:border-emerald-700/60 dark:bg-emerald-950/40 dark:text-emerald-300'
  }
  if (statusMeta.value.tone === 'amber') {
    return 'border-amber-200 bg-amber-50/90 text-amber-700 dark:border-amber-700/60 dark:bg-amber-950/40 dark:text-amber-300'
  }
  return 'border-slate-200 bg-slate-100 text-slate-700 dark:border-slate-700 dark:bg-slate-800/80 dark:text-slate-200'
})

const badgeClass = computed(() => {
  if (props.response.responseSource === 'LLM' && !props.response.degraded) {
    return 'border-emerald-200 bg-emerald-50/80 text-emerald-700 dark:border-emerald-700/60 dark:bg-emerald-950/40 dark:text-emerald-300'
  }
  return statusClass.value
})

const openCandidate = (uid: string) => {
  if (!uid) {
    ElMessage.warning(t('aiAssistant.errors.candidateMissing'))
    return
  }
  router.push(`/user/profile/${uid}`)
}
</script>

<template>
  <div
    class="w-full border border-[var(--ui-border)] bg-[var(--ui-surface-strong)]"
    :class="props.compact ? 'rounded-[20px] p-3 shadow-[0_10px_24px_rgba(15,23,42,0.06)]' : 'rounded-[24px] p-4 shadow-[0_14px_35px_rgba(15,23,42,0.08)]'"
  >
    <div class="flex flex-wrap items-center gap-2">
      <span class="rounded-full border px-2.5 py-1 text-[11px] font-medium" :class="badgeClass">
        <template v-if="response.responseSource === 'LLM' && !response.degraded && response.modelName">
          {{ response.modelName }}
        </template>
        <template v-else>
          {{ statusMeta.label }}
        </template>
      </span>
    </div>

    <p class="mt-3 whitespace-pre-wrap text-sm leading-6 text-[var(--ui-text)]">
      {{ response.reply }}
    </p>

    <p v-if="statusMeta.detail && !(response.responseSource === 'LLM' && !response.degraded) && !props.compact" class="mt-2 text-xs text-[var(--ui-text-soft)]">
      {{ statusMeta.detail }}
    </p>

    <div v-if="response.teamOptions?.length" class="mt-3 space-y-2">
      <div class="text-xs font-semibold text-[var(--ui-text-soft)]">{{ t('aiAssistant.selectTeam') }}</div>
      <button
        v-for="option in response.teamOptions"
        :key="option.teamId"
        class="w-full rounded-xl border border-[var(--ui-border)] bg-[var(--ui-surface-soft)] px-3 py-2.5 text-left text-sm transition hover:border-[var(--ui-primary)] hover:bg-[color-mix(in_srgb,var(--ui-primary)_10%,var(--ui-mix-base))]"
        @click="emit('select-team', option.teamId)"
      >
        <span class="font-semibold text-[var(--ui-text)]">{{ option.teamName }}</span>
        <span class="ml-2 text-xs text-[var(--ui-text-soft)]">{{ option.competitionTitle }}</span>
      </button>
    </div>

    <div v-if="visibleReferences.length" class="mt-3 flex flex-wrap gap-2">
      <button
        v-for="reference in visibleReferences"
        :key="`${reference.type}-${reference.id}-${reference.title}`"
        class="rounded-full border border-[var(--ui-border)] bg-[var(--ui-surface-soft)] px-3 py-1 text-xs text-[var(--ui-text-soft)] transition hover:border-[var(--ui-primary)] hover:text-[var(--ui-primary-strong)]"
        @click="openReference(router, reference)"
      >
        {{ reference.title }}
      </button>
    </div>

    <div v-if="response.skillAnalysis" class="mt-4 grid gap-3" :class="props.compact ? 'grid-cols-1' : 'md:grid-cols-2'">
      <div class="rounded-2xl bg-[var(--ui-surface-soft)] p-3">
        <div class="text-xs font-semibold text-[var(--ui-text-soft)]">{{ t('aiAssistant.cards.strengths') }}</div>
        <div class="mt-2 flex flex-wrap gap-2">
          <span v-for="item in visibleStrengths" :key="item" class="rounded-full bg-[var(--ui-surface)] px-2.5 py-1 text-xs text-[var(--ui-text)]">{{ item }}</span>
        </div>
      </div>
      <div v-if="visibleWeaknesses.length" class="rounded-2xl bg-[var(--ui-surface-soft)] p-3">
        <div class="text-xs font-semibold text-[var(--ui-text-soft)]">{{ t('aiAssistant.cards.weaknesses') }}</div>
        <ul class="mt-2 space-y-1 text-xs leading-5 text-[var(--ui-text-soft)]">
          <li v-for="item in visibleWeaknesses" :key="item">• {{ item }}</li>
        </ul>
      </div>
      <div v-if="visibleSuggestedTags.length" class="rounded-2xl bg-[color-mix(in_srgb,var(--ui-primary)_10%,var(--ui-mix-base))] p-3">
        <div class="text-xs font-semibold text-[var(--ui-primary-strong)]">{{ t('aiAssistant.cards.suggestedTags') }}</div>
        <div class="mt-2 flex flex-wrap gap-2">
          <span v-for="item in visibleSuggestedTags" :key="item" class="rounded-full bg-[var(--ui-surface)] px-2.5 py-1 text-xs text-[var(--ui-primary-strong)]">{{ item }}</span>
        </div>
      </div>
      <div v-if="visibleCompetitionTypes.length && !props.compact" class="rounded-2xl bg-[color-mix(in_srgb,var(--ui-primary)_8%,var(--ui-mix-base))] p-3">
        <div class="text-xs font-semibold text-[var(--ui-primary-strong)]">{{ t('aiAssistant.cards.suitableCompetitionTypes') }}</div>
        <div class="mt-2 flex flex-wrap gap-2">
          <span v-for="item in visibleCompetitionTypes" :key="item" class="rounded-full bg-[var(--ui-surface)] px-2.5 py-1 text-xs text-[var(--ui-primary-strong)]">{{ item }}</span>
        </div>
      </div>
    </div>

    <div v-if="response.teamSuggestion" class="mt-4 space-y-3">
      <div v-if="visibleMissingSkills.length" class="rounded-2xl bg-[var(--ui-surface-soft)] p-3">
        <div class="text-xs font-semibold text-[var(--ui-text-soft)]">{{ t('aiAssistant.cards.missingSkills') }}</div>
        <div class="mt-2 flex flex-wrap gap-2">
          <span v-for="item in visibleMissingSkills" :key="item" class="rounded-full bg-[var(--ui-surface)] px-2.5 py-1 text-xs text-[var(--ui-text)]">{{ item }}</span>
        </div>
      </div>
      <div v-if="response.teamSuggestion.recommendations?.length" class="grid gap-2">
        <div
          v-for="candidate in response.teamSuggestion.recommendations.slice(0, compact ? 2 : 3)"
          :key="candidate.user.uid"
          class="rounded-2xl border border-[var(--ui-border)] bg-[var(--ui-surface-soft)] px-3 py-3"
        >
          <div class="flex items-center justify-between gap-3">
            <button class="text-left text-sm font-semibold text-[var(--ui-primary-strong)] hover:underline" @click="openCandidate(candidate.user.uid)">
              {{ getUserDisplayName(candidate.user) }}
            </button>
            <span class="text-xs font-semibold text-[var(--ui-primary-strong)]">{{ getMatchPercent(candidate.matchScore) }}%</span>
          </div>
          <p class="mt-1 text-xs leading-5 text-[var(--ui-text-soft)]">{{ candidate.matchReasons[0] }}</p>
        </div>
      </div>
    </div>

    <div
      v-if="visibleSuggestions.length"
      class="mt-4 rounded-2xl border border-[var(--ui-border)] bg-[var(--ui-surface-soft)] p-3"
    >
      <div class="text-xs font-semibold text-[var(--ui-text-soft)]">
        {{ response.mode === 'TEAM_SUGGESTION' ? t('aiAssistant.cards.nextSteps') : t('aiAssistant.cards.suggestions') }}
      </div>
      <ul class="mt-2 space-y-1 text-xs leading-5 text-[var(--ui-text-soft)]">
        <li
          v-for="item in visibleSuggestions"
          :key="item"
        >
          • {{ item }}
        </li>
      </ul>
    </div>
  </div>
</template>

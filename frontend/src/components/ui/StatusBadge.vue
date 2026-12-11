<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    status?: string
    label?: string
    tone?: 'primary' | 'success' | 'warning' | 'danger' | 'neutral'
    variant?: 'soft' | 'outline' | 'solid'
    dot?: boolean
  }>(),
  {
    status: '',
    label: '',
    tone: undefined,
    variant: 'soft',
    dot: true
  }
)

const statusToneMap: Record<string, 'primary' | 'success' | 'warning' | 'danger' | 'neutral'> = {
  PUBLISHED: 'success',
  REGISTRATION: 'success',
  PREPARING: 'neutral',
  ONGOING: 'primary',
  REVIEWING: 'primary',
  RESULT_ANNOUNCED: 'warning',
  ENDED: 'neutral',
  CANCELLED: 'danger',
  GATHERING: 'primary',
  APPROVED: 'success',
  COMPETING: 'warning',
  DISBANDED: 'danger',
  NOT_REGISTERED: 'neutral',
  PENDING: 'warning',
  ACCEPTED: 'success',
  REJECTED: 'danger',
  INVALIDATED: 'neutral'
}

const currentTone = computed(() => props.tone || statusToneMap[props.status || ''] || 'neutral')
const text = computed(() => props.label || props.status || '')
</script>

<template>
  <span class="status-badge" :class="[`status-badge--${currentTone}`, `status-badge--${variant}`]">
    <span v-if="dot" class="status-badge__dot" />
    <span>{{ text }}</span>
  </span>
</template>

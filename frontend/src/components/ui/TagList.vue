<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(defineProps<{
  items: string[]
  limit?: number
  size?: 'large' | 'default' | 'small'
  tone?: 'neutral' | 'primary' | 'success'
  emptyLabel?: string
  compact?: boolean
  showOverflow?: boolean
}>(), {
  limit: 0,
  size: 'small',
  tone: 'neutral',
  emptyLabel: '',
  compact: false,
  showOverflow: true
})

const visibleItems = computed(() => {
  if (!props.limit || props.limit <= 0) return props.items
  return props.items.slice(0, props.limit)
})

const overflowCount = computed(() => {
  if (!props.limit || props.limit <= 0) return 0
  return Math.max(props.items.length - props.limit, 0)
})

const toneClass = computed(() => {
  switch (props.tone) {
    case 'primary':
      return '!border-primary-100 !bg-primary-50/70 !text-primary-700 dark:!border-primary-800 dark:!bg-primary-950/40 dark:!text-primary-300'
    case 'success':
      return '!border-emerald-100 !bg-emerald-50/70 !text-emerald-700 dark:!border-emerald-800 dark:!bg-emerald-950/40 dark:!text-emerald-300'
    default:
      return '!border-[var(--ui-border)] !bg-[var(--ui-surface-soft)] !text-[var(--ui-text-muted)]'
  }
})

const compactClass = computed(() => {
  if (!props.compact) return ''
  return '!text-[9px] !px-1 !h-4 !leading-4'
})
</script>

<template>
  <div v-if="visibleItems.length || emptyLabel" class="flex flex-wrap gap-1.5">
    <el-tag
      v-for="item in visibleItems"
      :key="item"
      :size="size"
      effect="plain"
      :class="[toneClass, compactClass]"
    >
      {{ item }}
    </el-tag>
    <span v-if="showOverflow && overflowCount > 0" class="text-xs text-[var(--ui-text-soft)]">
      +{{ overflowCount }}
    </span>
    <span v-if="!visibleItems.length && emptyLabel" class="text-xs italic text-[var(--ui-text-soft)]">
      {{ emptyLabel }}
    </span>
  </div>
</template>

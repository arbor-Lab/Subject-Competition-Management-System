<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { Medal } from '@element-plus/icons-vue'
import { formatTag } from '@/utils/tagUtils'

const props = withDefaults(defineProps<{
  items: string[]
  verifiedNames?: Set<string> | string[]
  limit?: number
  tone?: 'neutral' | 'success' | 'primary'
  compact?: boolean
}>(), {
  limit: 0,
  tone: 'neutral',
  compact: false
})

const { locale } = useI18n()

const visibleItems = computed(() => {
  if (!props.limit || props.limit <= 0) return props.items
  return props.items.slice(0, props.limit)
})

const verifiedSet = computed(() => {
  if (props.verifiedNames instanceof Set) return props.verifiedNames
  return new Set((props.verifiedNames || []).map(name => name.toLowerCase()))
})

const toneClass = computed(() => {
  switch (props.tone) {
    case 'primary':
      return 'verified-tag-list__tag--primary'
    case 'success':
      return 'verified-tag-list__tag--success'
    default:
      return 'verified-tag-list__tag--neutral'
  }
})
</script>

<template>
  <div class="verified-tag-list" :class="{ 'verified-tag-list--compact': compact }">
    <span
      v-for="item in visibleItems"
      :key="item"
      class="verified-tag-list__tag"
      :class="toneClass"
    >
      {{ formatTag(item, locale) }}
      <el-icon v-if="verifiedSet.has(item.toLowerCase())" class="verified-tag-list__icon"><Medal /></el-icon>
    </span>
  </div>
</template>

<style scoped>
.verified-tag-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.verified-tag-list__tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  border: 1px solid var(--ui-border);
  background: var(--ui-surface-soft);
  color: var(--ui-text-muted);
  font-size: 0.82rem;
  font-weight: 600;
}

.verified-tag-list__tag--primary {
  border-color: rgb(191 219 254);
  background: rgb(239 246 255);
  color: rgb(29 78 216);
}

.verified-tag-list__tag--success {
  border-color: rgb(167 243 208);
  background: rgb(236 253 245);
  color: rgb(4 120 87);
}

.verified-tag-list__icon {
  color: #f59e0b;
}

.verified-tag-list--compact {
  gap: 4px;
}

.verified-tag-list--compact .verified-tag-list__tag {
  min-height: 16px;
  padding: 0 4px;
  font-size: 9px;
  line-height: 16px;
}
</style>

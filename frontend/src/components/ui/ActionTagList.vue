<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { Promotion } from '@element-plus/icons-vue'
import { formatTag } from '@/utils/tagUtils'

const props = withDefaults(defineProps<{
  items: string[]
  emptyLabel?: string
}>(), {
  emptyLabel: ''
})

const emit = defineEmits<{
  select: [item: string]
}>()

const { locale } = useI18n()
</script>

<template>
  <div class="action-tag-list">
    <button
      v-for="item in items"
      :key="item"
      type="button"
      class="action-tag-list__item"
      @click="emit('select', item)"
    >
      {{ formatTag(item, locale) }}
      <el-icon class="action-tag-list__icon"><Promotion /></el-icon>
    </button>
    <div v-if="!items.length && emptyLabel" class="action-tag-list__empty">
      {{ emptyLabel }}
    </div>
  </div>
</template>

<style scoped>
.action-tag-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.action-tag-list__item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 32px;
  padding: 0 12px;
  border-radius: 999px;
  border: 1px solid var(--ui-border);
  background: var(--ui-surface-strong);
  color: var(--ui-text);
  font-size: 12px;
  font-weight: 600;
  transition: border-color 0.2s ease, transform 0.2s ease, background-color 0.2s ease;
}

.action-tag-list__item:hover {
  border-color: rgba(244, 114, 182, 0.35);
  background: rgba(244, 114, 182, 0.08);
  transform: translateY(-1px);
}

.action-tag-list__icon {
  color: #ec4899;
  transition: transform 0.2s ease;
}

.action-tag-list__item:hover .action-tag-list__icon {
  transform: scale(1.1);
}

.action-tag-list__empty {
  font-size: 12px;
  font-style: italic;
  color: var(--ui-text-soft);
}
</style>

<script setup lang="ts">
import { computed } from 'vue'

type ChartItem = {
  label: string
  value: number
}

const props = defineProps<{
  items: ChartItem[]
  barColor?: string
  textColor?: string
  class?: string
}>()

const maxValue = computed(() => Math.max(...props.items.map(item => item.value), 1))

const normalizedItems = computed(() =>
  props.items.map(item => ({
    ...item,
    percent: (item.value / maxValue.value) * 100
  }))
)
</script>

<template>
  <div :class="['simple-hbar', $props.class]">
    <div v-for="item in normalizedItems" :key="item.label" class="simple-hbar__row">
      <div class="simple-hbar__head">
        <span class="simple-hbar__label" :title="item.label">{{ item.label }}</span>
        <span class="simple-hbar__value">{{ item.value }}</span>
      </div>
      <div class="simple-hbar__track">
        <div class="simple-hbar__fill" :style="{ width: `${item.percent}%`, background: barColor || '#10b981' }"></div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.simple-hbar {
  display: flex;
  flex-direction: column;
  gap: 14px;
  width: 100%;
  height: 100%;
  padding: 8px 4px;
}

.simple-hbar__head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 6px;
}

.simple-hbar__label {
  color: var(--ui-text-muted);
  font-size: 12px;
  font-weight: 600;
  overflow: hidden; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; white-space: normal;
  max-width: 220px; line-height: 1.3;
}

.simple-hbar__value {
  color: var(--ui-text);
  font-size: 12px;
  font-weight: 700;
}

.simple-hbar__track {
  height: 10px;
  border-radius: 999px;
  background: rgba(148, 163, 184, 0.14);
  overflow: hidden;
}

.simple-hbar__fill {
  height: 100%;
  border-radius: inherit;
}
</style>

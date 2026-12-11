<script setup lang="ts">
import { computed } from 'vue'

type ChartItem = {
  label: string
  value: number
}

const props = defineProps<{
  items: ChartItem[]
  barColor?: string
  gridColor?: string
  textColor?: string
  class?: string
}>()

const width = 520
const height = 320
const padding = { top: 18, right: 18, bottom: 68, left: 42 }
const chartWidth = width - padding.left - padding.right
const chartHeight = height - padding.top - padding.bottom

const maxValue = computed(() => Math.max(...props.items.map(item => item.value), 1))
const bars = computed(() => {
  if (!props.items.length) return []
  const slot = chartWidth / props.items.length
  const barWidth = Math.min(28, slot * 0.56)
  return props.items.map((item, index) => {
    const barHeight = (item.value / maxValue.value) * chartHeight
    return {
      displayLabel: item.label.length > 6 ? item.label.slice(0, 6) + '…' : item.label,
      ...item,
      x: padding.left + slot * index + (slot - barWidth) / 2,
      y: padding.top + chartHeight - barHeight,
      width: barWidth,
      height: barHeight,
      labelX: padding.left + slot * index + slot / 2
    }
  })
})
</script>

<template>
  <div :class="['simple-chart', $props.class]">
    <svg :viewBox="`0 0 ${width} ${height}`" class="simple-chart__svg" preserveAspectRatio="none">
      <line
        :x1="padding.left"
        :x2="width - padding.right"
        :y1="padding.top + chartHeight"
        :y2="padding.top + chartHeight"
        :stroke="gridColor || 'rgba(148, 163, 184, 0.24)'"
      />
      <g v-for="bar in bars" :key="bar.label">
        <rect
          :x="bar.x"
          :y="bar.y"
          :width="bar.width"
          :height="bar.height"
          rx="6"
          :fill="barColor || '#5856e9'"
        />
        <text
          :x="bar.labelX"
          :y="bar.y - 8"
          text-anchor="middle"
          class="simple-chart__value"
          :fill="textColor || 'var(--ui-text)'"
        >
          {{ bar.value }}
        </text>
        <text
          :x="bar.labelX"
          :y="height - 18"
          text-anchor="middle"
          class="simple-chart__label"
          :fill="textColor || 'var(--ui-text-soft)'"
        >
          <title>{{ bar.label }}</title>
          {{ bar.displayLabel }}
        </text>
      </g>
    </svg>
  </div>
</template>

<style scoped>
.simple-chart {
  width: 100%;
  height: 100%;
}

.simple-chart__svg {
  width: 100%;
  height: 100%;
}

.simple-chart__label,
.simple-chart__value {
  font-size: 11px;
  font-weight: 600;
}
</style>

<script setup lang="ts">
import { computed } from 'vue'

type ChartItem = {
  label: string
  value: number
}

const props = defineProps<{
  items: ChartItem[]
  lineColor?: string
  fillColor?: string
  gridColor?: string
  textColor?: string
  class?: string
}>()

const width = 520
const height = 320
const padding = { top: 18, right: 18, bottom: 52, left: 38 }
const chartWidth = width - padding.left - padding.right
const chartHeight = height - padding.top - padding.bottom

const maxValue = computed(() => Math.max(...props.items.map(item => item.value), 1))

const points = computed(() => {
  if (!props.items.length) return []
  const step = props.items.length > 1 ? chartWidth / (props.items.length - 1) : 0
  return props.items.map((item, index) => {
    const x = padding.left + step * index
    const y = padding.top + chartHeight - (item.value / maxValue.value) * chartHeight
    const displayLabel = item.label.length > 7 ? item.label.slice(0, 7) + '…' : item.label
    return { ...item, displayLabel, x, y }
  })
})

const linePoints = computed(() => points.value.map(point => `${point.x},${point.y}`).join(' '))
const areaPoints = computed(() => {
  if (!points.value.length) return ''
  const first = points.value[0]
  const last = points.value[points.value.length - 1]
  return `${padding.left},${padding.top + chartHeight} ${linePoints.value} ${last.x},${padding.top + chartHeight} ${first.x},${padding.top + chartHeight}`
})

const gridLines = computed(() =>
  [0, 0.25, 0.5, 0.75, 1].map(level => ({
    y: padding.top + chartHeight * level
  }))
)
</script>

<template>
  <div :class="['simple-chart', $props.class]">
    <svg :viewBox="`0 0 ${width} ${height}`" class="simple-chart__svg" preserveAspectRatio="none">
      <line
        v-for="line in gridLines"
        :key="line.y"
        :x1="padding.left"
        :x2="width - padding.right"
        :y1="line.y"
        :y2="line.y"
        :stroke="gridColor || 'rgba(148, 163, 184, 0.18)'"
        stroke-width="1"
      />
      <polygon
        v-if="areaPoints"
        :points="areaPoints"
        :fill="fillColor || 'rgba(88, 86, 233, 0.14)'"
      />
      <polyline
        v-if="linePoints"
        :points="linePoints"
        fill="none"
        :stroke="lineColor || '#5856e9'"
        stroke-width="3"
        stroke-linecap="round"
        stroke-linejoin="round"
      />
      <g v-for="point in points" :key="point.label">
        <circle
          :cx="point.x"
          :cy="point.y"
          r="5"
          :fill="lineColor || '#5856e9'"
          stroke="rgba(255,255,255,0.95)"
          stroke-width="2"
        />
        <text
          :x="point.x"
          :y="height - 18"
          text-anchor="middle"
          class="simple-chart__label"
          :fill="textColor || 'var(--ui-text-soft)'"
        >
          <title>{{ point.label }}</title>
          {{ point.displayLabel || point.label }}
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

.simple-chart__label {
  font-size: 11px;
  font-weight: 600;
}
</style>

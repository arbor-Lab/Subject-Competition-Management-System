<script setup lang="ts">
import { computed } from 'vue'

type ChartItem = {
  label: string
  value: number
}

const props = defineProps<{
  items: ChartItem[]
  colors?: string[]
  textColor?: string
  class?: string
}>()

const width = 520
const height = 320
const cx = 180
const cy = 146
const radius = 72
const strokeWidth = 28

const total = computed(() => props.items.reduce((sum, item) => sum + item.value, 0))

const segments = computed(() => {
  let currentAngle = -90
  return props.items.map((item, index) => {
    const ratio = total.value ? item.value / total.value : 0
    const angle = ratio * 360
    const startAngle = currentAngle
    const endAngle = currentAngle + angle
    currentAngle = endAngle
    return {
      ...item,
      color: props.colors?.[index % (props.colors?.length || 1)] || '#5856e9',
      path: describeArc(cx, cy, radius, startAngle, endAngle),
      ratio
    }
  })
})

function polarToCartesian(centerX: number, centerY: number, radiusValue: number, angleInDegrees: number) {
  const angleInRadians = ((angleInDegrees - 90) * Math.PI) / 180
  return {
    x: centerX + radiusValue * Math.cos(angleInRadians),
    y: centerY + radiusValue * Math.sin(angleInRadians)
  }
}

function describeArc(centerX: number, centerY: number, radiusValue: number, startAngle: number, endAngle: number) {
  const start = polarToCartesian(centerX, centerY, radiusValue, endAngle)
  const end = polarToCartesian(centerX, centerY, radiusValue, startAngle)
  const largeArcFlag = endAngle - startAngle <= 180 ? '0' : '1'
  return ['M', start.x, start.y, 'A', radiusValue, radiusValue, 0, largeArcFlag, 0, end.x, end.y].join(' ')
}
</script>

<template>
  <div :class="['simple-donut', $props.class]">
    <div class="simple-donut__chart-wrap">
      <svg :viewBox="`0 0 ${width} ${height}`" class="simple-donut__svg" preserveAspectRatio="xMidYMid meet">
        <circle
          :cx="cx"
          :cy="cy"
          :r="radius"
          fill="none"
          stroke="rgba(148, 163, 184, 0.14)"
          :stroke-width="strokeWidth"
        />
        <path
          v-for="segment in segments"
          :key="segment.label"
          :d="segment.path"
          fill="none"
          :stroke="segment.color"
          :stroke-width="strokeWidth"
          stroke-linecap="round"
        />
        <text x="180" y="140" text-anchor="middle" class="simple-donut__total-label">Total</text>
        <text x="180" y="170" text-anchor="middle" class="simple-donut__total-value">{{ total }}</text>
      </svg>
    </div>

    <div class="simple-donut__legend">
      <div v-for="segment in segments" :key="`legend-${segment.label}`" class="simple-donut__legend-item">
        <span class="simple-donut__dot" :style="{ backgroundColor: segment.color }"></span>
        <span class="simple-donut__name">{{ segment.label }}</span>
        <span class="simple-donut__value">{{ Math.round(segment.ratio * 100) }}%</span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.simple-donut {
  display: grid;
  grid-template-columns: minmax(0, 1.1fr) minmax(180px, 0.9fr);
  gap: 18px;
  width: 100%;
  height: 100%;
  align-items: center;
}

.simple-donut__chart-wrap {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  aspect-ratio: 1 / 1;
}

.simple-donut__svg {
  width: 100%;
  height: 100%;
}

.simple-donut__legend {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.simple-donut__legend-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 14px;
  background: var(--ui-surface-soft);
  border: 1px solid var(--ui-border);
  min-width: 0;
}

.simple-donut__dot {
  width: 10px;
  height: 10px;
  border-radius: 999px;
  flex-shrink: 0;
}

.simple-donut__name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--ui-text-muted);
  font-size: 12px;
  font-weight: 600;
}

.simple-donut__value {
  color: var(--ui-text);
  font-size: 12px;
  font-weight: 700;
}

.simple-donut__total-label {
  fill: var(--ui-text-soft);
  font-size: 12px;
  font-weight: 600;
}

.simple-donut__total-value {
  fill: var(--ui-text);
  font-size: 28px;
  font-weight: 800;
}

@media (max-width: 720px) {
  .simple-donut {
    grid-template-columns: 1fr;
  }
}
</style>

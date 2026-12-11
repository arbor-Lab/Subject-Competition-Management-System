<script setup lang="ts">
import { computed, ref } from 'vue'

type RadarDatum = {
  name: string
  raw: number
  value: number
}

const props = defineProps<{
  data: RadarDatum[]
}>()

const activeIndex = ref<number | null>(null)
const size = 224
const center = size / 2
const radius = 76
const levels = [0.25, 0.5, 0.75, 1]
// 使用数据真实最大值做归一化，不再有虚假底线
const normalizeRatio = (value: number, max: number) => {
  if (value <= 0 || max <= 0) return 0
  return Math.min(1, value / max)
}

const polarToPoint = (ratio: number, angle: number) => {
  const currentRadius = radius * ratio
  return {
    x: center + Math.cos(angle) * currentRadius,
    y: center + Math.sin(angle) * currentRadius
  }
}

const dataMax = computed(() => {
  const values = props.data.map(d => d.value)
  return values.length > 0 ? Math.max(...values, 1) : 100
})

const chartData = computed(() => {
  const total = props.data.length || 1
  const max = dataMax.value
  return props.data.map((item, index) => {
    const angle = (-Math.PI / 2) + (Math.PI * 2 * index) / total
    const point = polarToPoint(normalizeRatio(item.value, max), angle)
    const axisEnd = polarToPoint(1, angle)
    const labelPoint = polarToPoint(1.18, angle)
    return {
      ...item,
      index,
      angle,
      point,
      axisEnd,
      labelPoint
    }
  })
})

const gridPolygons = computed(() => {
  return levels.map((level) =>
    chartData.value
      .map(item => {
        const point = polarToPoint(level, item.angle)
        return `${point.x},${point.y}`
      })
      .join(' ')
  )
})

const dataPolygon = computed(() =>
  chartData.value
    .map(item => `${item.point.x},${item.point.y}`)
    .join(' ')
)

const tooltipStyle = computed(() => {
  if (activeIndex.value === null) return {}
  const current = chartData.value[activeIndex.value]
  if (!current) return {}

  const left = Math.min(Math.max(current.point.x + 12, 16), size - 132)
  const top = Math.min(Math.max(current.point.y - 52, 8), size - 68)
  return {
    left: `${left}px`,
    top: `${top}px`
  }
})
</script>

<template>
  <div v-if="data.length === 0" class="profile-radar profile-radar--empty">
    <div class="profile-radar__empty">
      <svg width="48" height="48" viewBox="0 0 48 48" fill="none" class="profile-radar__empty-icon">
        <circle cx="24" cy="24" r="20" stroke="var(--ui-border)" stroke-width="2" stroke-dasharray="4 4"/>
        <circle cx="24" cy="24" r="12" stroke="var(--ui-border)" stroke-width="1.5" stroke-dasharray="3 3"/>
        <circle cx="24" cy="24" r="4" stroke="var(--ui-border)" stroke-width="1"/>
        <line x1="24" y1="4" x2="24" y2="8" stroke="var(--ui-border)" stroke-width="1"/>
        <line x1="24" y1="40" x2="24" y2="44" stroke="var(--ui-border)" stroke-width="1"/>
        <line x1="4" y1="24" x2="8" y2="24" stroke="var(--ui-border)" stroke-width="1"/>
        <line x1="40" y1="24" x2="44" y2="24" stroke="var(--ui-border)" stroke-width="1"/>
      </svg>
      <span class="profile-radar__empty-text">{{ $t ? $t('profile.noSkillData') : '暂无技能数据' }}</span>
    </div>
  </div>
  <div v-else class="profile-radar">
    <div class="profile-radar__canvas">
      <svg :viewBox="`0 0 ${size} ${size}`" class="profile-radar__svg" role="img" aria-label="Capability radar">
        <polygon
          v-for="polygon in gridPolygons"
          :key="polygon"
          :points="polygon"
          class="profile-radar__grid"
        />
        <line
          v-for="item in chartData"
          :key="`axis-${item.name}`"
          :x1="center"
          :y1="center"
          :x2="item.axisEnd.x"
          :y2="item.axisEnd.y"
          class="profile-radar__axis"
        />
        <polygon :points="dataPolygon" class="profile-radar__area" />
        <polyline :points="dataPolygon" class="profile-radar__line" />
        <g
          v-for="item in chartData"
          :key="item.name"
          class="profile-radar__node-group"
          @mouseenter="activeIndex = item.index"
          @mouseleave="activeIndex = null"
        >
          <circle
            :cx="item.point.x"
            :cy="item.point.y"
            r="5"
            class="profile-radar__node"
            :class="{ 'is-active': activeIndex === item.index }"
          />
          <text
            :x="item.labelPoint.x"
            :y="item.labelPoint.y"
            class="profile-radar__label"
            text-anchor="middle"
          >
            {{ item.name }}
          </text>
        </g>
      </svg>

      <div v-if="activeIndex !== null" class="profile-radar__tooltip" :style="tooltipStyle">
        <div class="profile-radar__tooltip-title">{{ chartData[activeIndex]?.name }}</div>
        <div class="profile-radar__tooltip-value">{{ Math.round(chartData[activeIndex]?.raw || 0) }}</div>
      </div>
    </div>

    <div class="profile-radar__legend">
      <div v-for="item in chartData" :key="`legend-${item.name}`" class="profile-radar__legend-item">
        <span class="profile-radar__legend-dot"></span>
        <span class="profile-radar__legend-name">{{ item.name }}</span>
        <span class="profile-radar__legend-score">{{ Math.round(item.raw) }}</span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.profile-radar {
  display: flex;
  flex-direction: column;
  gap: 12px;
  height: 100%;
}

.profile-radar__canvas {
  position: relative;
  height: 224px;
}

.profile-radar__svg {
  width: 100%;
  height: 100%;
  overflow: visible;
}

.profile-radar__grid {
  fill: rgba(148, 163, 184, 0.04);
  stroke: rgba(148, 163, 184, 0.22);
  stroke-width: 1;
}

.profile-radar__axis {
  stroke: rgba(148, 163, 184, 0.18);
  stroke-width: 1;
}

.profile-radar__area {
  fill: rgba(37, 99, 235, 0.18);
}

.profile-radar__line {
  fill: none;
  stroke: #2563eb;
  stroke-width: 2.5;
  stroke-linejoin: round;
}

.profile-radar__node {
  fill: #2563eb;
  stroke: rgba(255, 255, 255, 0.9);
  stroke-width: 2;
  transition: transform 0.18s ease, fill 0.18s ease;
  transform-origin: center;
}

.profile-radar__node.is-active {
  fill: #1d4ed8;
  transform: scale(1.18);
}

.profile-radar__label {
  fill: var(--ui-text-soft);
  font-size: 10px;
  font-weight: 700;
}

.profile-radar__tooltip {
  position: absolute;
  min-width: 96px;
  pointer-events: none;
  border: 1px solid var(--ui-border);
  border-radius: 12px;
  background: var(--ui-surface-strong);
  box-shadow: var(--ui-shadow-sm);
  padding: 8px 10px;
}

.profile-radar__tooltip-title {
  font-size: 11px;
  font-weight: 700;
  color: var(--ui-text);
}

.profile-radar__tooltip-value {
  margin-top: 4px;
  font-size: 18px;
  font-weight: 800;
  color: var(--ui-primary);
}

.profile-radar__legend {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 12px;
}

.profile-radar__legend-item {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  padding: 6px 8px;
  border: 1px solid var(--ui-border);
  border-radius: 12px;
  background: var(--ui-surface-soft);
}

.profile-radar__legend-dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: var(--ui-primary);
  flex-shrink: 0;
}

.profile-radar__legend-name {
  flex: 1;
  min-width: 0;
  font-size: 11px;
  font-weight: 600;
  color: var(--ui-text-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.profile-radar__legend-score {
  font-size: 11px;
  font-weight: 700;
  color: var(--ui-primary);
}
.profile-radar--empty {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 224px;
}

.profile-radar__empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 32px 16px;
}

.profile-radar__empty-icon {
  opacity: 0.5;
}

.profile-radar__empty-text {
  font-size: 13px;
  font-weight: 600;
  color: var(--ui-text-soft);
}
</style>

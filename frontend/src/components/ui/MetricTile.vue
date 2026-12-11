<script setup lang="ts">
import { computed, type Component } from 'vue'

const props = withDefaults(
  defineProps<{
    label: string
    value: string | number
    helper?: string
    icon?: Component
    tone?: 'primary' | 'success' | 'warning' | 'danger' | 'neutral'
  }>(),
  {
    helper: '',
    icon: undefined,
    tone: 'primary'
  }
)

const toneClass = computed(() => `metric-tile__icon--${props.tone}`)
</script>

<template>
  <article class="metric-tile">
    <div class="metric-tile__top">
      <div v-if="icon" class="metric-tile__icon" :class="toneClass">
        <el-icon :size="18">
          <component :is="icon" />
        </el-icon>
      </div>
      <span v-if="helper" class="metric-tile__helper">{{ helper }}</span>
    </div>
    <div class="metric-tile__label">{{ label }}</div>
    <div class="metric-tile__value">{{ value }}</div>
  </article>
</template>

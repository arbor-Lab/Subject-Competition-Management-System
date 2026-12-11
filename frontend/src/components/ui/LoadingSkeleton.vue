<script setup lang="ts">
withDefaults(
  defineProps<{
    rows?: number
    columns?: number
    cardHeight?: string
  }>(),
  {
    rows: 1,
    columns: 4,
    cardHeight: '220px'
  }
)
</script>

<template>
  <div
    class="loading-skeleton-grid"
    :style="{ gridTemplateColumns: `repeat(${columns}, minmax(0, 1fr))` }"
  >
    <div
      v-for="item in rows * columns"
      :key="item"
      class="loading-skeleton-card"
      :style="{ minHeight: cardHeight }"
    />
  </div>
</template>

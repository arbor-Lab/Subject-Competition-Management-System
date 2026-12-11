<script setup lang="ts">
import type { Component } from 'vue'

withDefaults(
  defineProps<{
    title: string
    description?: string
    icon?: Component
  }>(),
  {
    description: '',
    icon: undefined
  }
)
</script>

<template>
  <div class="empty-state">
    <div v-if="icon" class="empty-state__icon">
      <el-icon :size="26">
        <component :is="icon" />
      </el-icon>
    </div>
    <h3 class="empty-state__title">{{ title }}</h3>
    <p v-if="description" class="empty-state__description">{{ description }}</p>
    <div v-if="$slots.action" class="empty-state__action">
      <slot name="action" />
    </div>
  </div>
</template>

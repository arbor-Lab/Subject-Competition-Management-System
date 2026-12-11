<script setup lang="ts">
withDefaults(
  defineProps<{
    title?: string
    description?: string
    surface?: boolean
  }>(),
  {
    title: '',
    description: '',
    surface: true
  }
)
</script>

<template>
  <section class="page-section" :class="{ 'page-section--plain': !surface }">
    <header v-if="title || description || $slots.toolbar" class="page-section__header">
      <div class="page-section__copy">
        <h2 v-if="title" class="page-section__title">{{ title }}</h2>
        <p v-if="description" class="page-section__description">{{ description }}</p>
      </div>
      <div v-if="$slots.toolbar" class="page-section__toolbar">
        <slot name="toolbar" />
      </div>
    </header>
    <div class="page-section__body">
      <slot />
    </div>
  </section>
</template>

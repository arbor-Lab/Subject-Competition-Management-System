<script setup lang="ts">
import { onBeforeUnmount, watch } from 'vue'
import { usePageHeader } from '@/composables/usePageHeader'

const props = withDefaults(
  defineProps<{
    title: string
    subtitle?: string
    maxWidth?: string
    dense?: boolean
  }>(),
  {
    subtitle: '',
    maxWidth: 'var(--page-max-width)',
    dense: false
  }
)

const { setPageHeader, clearPageHeader } = usePageHeader()

watch(
  () => [props.title, props.subtitle] as const,
  ([title, subtitle]) => {
    setPageHeader(title, subtitle ?? '')
  },
  { immediate: true }
)

onBeforeUnmount(() => {
  clearPageHeader()
})
</script>

<template>
  <section class="page-shell" :class="{ 'page-shell--dense': dense }">
    <Teleport v-if="$slots.actions" to="#page-shell-header-actions" defer>
      <div class="flex items-center gap-3">
        <slot name="actions" />
      </div>
    </Teleport>
    <div class="page-shell__inner" :style="{ maxWidth }">
      <div class="page-shell__body">
        <slot />
      </div>
    </div>
  </section>
</template>

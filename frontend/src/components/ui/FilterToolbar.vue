<template>
  <div class="filter-toolbar">
    <div v-if="$slots.default" class="filter-toolbar__main">
      <slot />
    </div>
    <div v-if="$slots.actions" class="filter-toolbar__actions">
      <slot name="actions" />
    </div>
  </div>
</template>

<template>
  <section class="ui-panel ui-panel--info">
    <header v-if="$slots.header" class="ui-panel__header">
      <slot name="header" />
    </header>
    <div class="ui-panel__body">
      <slot />
    </div>
  </section>
</template>

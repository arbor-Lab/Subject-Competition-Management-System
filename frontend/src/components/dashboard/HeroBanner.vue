<script setup lang="ts">
import { computed } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { getUserDisplayName } from '@/utils/user'
import { useI18n } from 'vue-i18n'

const { t } = useI18n()
const authStore = useAuthStore()

const userName = computed(() => getUserDisplayName(authStore.user))

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 12) return t('home.goodMorning', '早上好')
  if (hour < 18) return t('home.goodAfternoon', '下午好')
  return t('home.goodEvening', '晚上好')
})
</script>

<template>
  <section class="hero-banner">
    <div class="hero-banner__grid"></div>
    <div class="hero-banner__glow hero-banner__glow--left"></div>
    <div class="hero-banner__glow hero-banner__glow--right"></div>

    <div class="hero-banner__content">
      <span class="hero-banner__eyebrow">{{ t('nav.dashboard') }}</span>
      <h1 class="hero-banner__title">
        {{ greeting }}，{{ userName }}
      </h1>
      <p class="hero-banner__subtitle">
        {{ t('home.heroSubtitle', '祝你今天工作顺利！！一切都在掌握之中。') }}
      </p>
      
      <slot name="actions"></slot>
    </div>

    <div class="hero-banner__visual" aria-hidden="true">
      <div class="hero-banner__panel hero-banner__panel--back"></div>
      <div class="hero-banner__panel hero-banner__panel--front">
        <div class="hero-banner__chip-row">
          <span class="hero-banner__chip"></span>
          <span class="hero-banner__chip hero-banner__chip--accent"></span>
        </div>
        <div class="hero-banner__lines">
          <span></span>
          <span></span>
          <span></span>
        </div>
      </div>
      <div class="hero-banner__orb"></div>
    </div>
  </section>
</template>

<style scoped>
.hero-banner {
  position: relative;
  overflow: hidden;
  display: flex;
  justify-content: space-between;
  gap: 24px;
  min-height: 248px;
  padding: 32px;
  border-radius: 28px;
  border: 1px solid rgba(129, 140, 248, 0.18);
  background:
    linear-gradient(135deg, rgba(15, 23, 42, 0.98), rgba(36, 45, 87, 0.94) 56%, rgba(88, 86, 233, 0.92));
  box-shadow: 0 28px 60px rgba(15, 23, 42, 0.18);
  color: white;
}

.hero-banner__grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.05) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.05) 1px, transparent 1px);
  background-size: 32px 32px;
  mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0.8), transparent);
  pointer-events: none;
}

.hero-banner__glow {
  position: absolute;
  width: 280px;
  height: 280px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.1);
  filter: blur(64px);
  pointer-events: none;
}

.hero-banner__glow--left {
  top: -140px;
  left: -120px;
}

.hero-banner__glow--right {
  right: -120px;
  bottom: -180px;
  background: rgba(129, 140, 248, 0.22);
}

.hero-banner__content,
.hero-banner__visual {
  position: relative;
  z-index: 1;
}

.hero-banner__content {
  max-width: 540px;
}

.hero-banner__eyebrow {
  display: inline-flex;
  align-items: center;
  min-height: 28px;
  margin-bottom: 16px;
  padding: 0 12px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.18);
  background: rgba(255, 255, 255, 0.08);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.16em;
  text-transform: uppercase;
}

.hero-banner__title {
  margin: 0 0 10px;
  font-size: clamp(1.9rem, 3vw, 2.8rem);
  line-height: 1.08;
  font-weight: 800;
  letter-spacing: -0.04em;
}

.hero-banner__subtitle {
  max-width: 420px;
  margin: 0 0 24px;
  color: rgba(255, 255, 255, 0.76);
  font-size: 15px;
  line-height: 1.7;
}

.hero-banner__visual {
  display: none;
  align-items: center;
  justify-content: center;
  min-width: 240px;
}

.hero-banner__panel {
  position: absolute;
  width: 166px;
  height: 182px;
  border-radius: 24px;
  border: 1px solid rgba(255, 255, 255, 0.14);
  backdrop-filter: blur(18px);
}

.hero-banner__panel--back {
  transform: translate(26px, -10px) rotate(10deg);
  background: rgba(15, 23, 42, 0.22);
}

.hero-banner__panel--front {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 18px;
  transform: rotate(-8deg);
  background: rgba(255, 255, 255, 0.12);
  box-shadow: 0 18px 40px rgba(15, 23, 42, 0.16);
}

.hero-banner__chip-row {
  display: flex;
  gap: 8px;
}

.hero-banner__chip {
  width: 42px;
  height: 8px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.28);
}

.hero-banner__chip--accent {
  width: 64px;
  background: rgba(165, 180, 252, 0.96);
}

.hero-banner__lines {
  display: grid;
  gap: 10px;
}

.hero-banner__lines span {
  display: block;
  height: 10px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.26);
}

.hero-banner__lines span:nth-child(2) {
  width: 82%;
}

.hero-banner__lines span:nth-child(3) {
  width: 62%;
}

.hero-banner__orb {
  position: absolute;
  top: -8px;
  right: -2px;
  width: 22px;
  height: 22px;
  border-radius: 999px;
  background: rgba(250, 204, 21, 0.92);
  box-shadow: 0 0 26px rgba(250, 204, 21, 0.56);
}

@media (min-width: 768px) {
  .hero-banner__visual {
    display: flex;
  }
}

@media (max-width: 768px) {
  .hero-banner {
    min-height: 220px;
    padding: 24px;
    border-radius: 24px;
  }
}
</style>

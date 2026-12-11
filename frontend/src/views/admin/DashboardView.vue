<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  ArrowRight,
  Connection,
  Files,
  MagicStick,
  Refresh,
  Service,
  SetUp,
  TrendCharts,
  Trophy,
  User
} from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import {
  getStatsCharts,
  getStatsOverview,
  getWinningInsightsData,
  type PredictionData,
  type StatsCharts,
  type StatsOverview
} from '@/api/statistics'
import PageShell from '@/components/ui/PageShell.vue'
import MetricTile from '@/components/ui/MetricTile.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import SimpleLineChart from '@/components/charts/SimpleLineChart.vue'
import SimpleVerticalBarChart from '@/components/charts/SimpleVerticalBarChart.vue'
import SimpleDonutChart from '@/components/charts/SimpleDonutChart.vue'
import { getStoredUser } from '@/utils/authStorage'

const { t, locale } = useI18n()
const router = useRouter()

const loading = ref(true)
const lastUpdated = ref<Date | null>(null)
const isDarkMode = ref(false)
const overview = ref<StatsOverview>({
  totalUsers: 0,
  totalCompetitions: 0,
  totalTeams: 0,
  totalWorks: 0
})
const chartsData = ref<StatsCharts>({
  competitionTrend: {},
  collegeDistribution: {},
  awardDistribution: {},
  crossMajorAnalysis: {}
})
const winningInsights = ref<PredictionData | null>(null)

const localeCode = computed(() => (locale.value === 'zh' ? 'zh-CN' : 'en-US'))
const numberFormatter = computed(() => new Intl.NumberFormat(localeCode.value))
const formatCount = (value: number) => numberFormatter.value.format(value || 0)

const formatDateTime = (value: Date | null) => {
  if (!value) return t('common.noData')
  return new Intl.DateTimeFormat(localeCode.value, {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit'
  }).format(value)
}

const getTopEntry = (record: Record<string, number>) => {
  const entries = Object.entries(record)
  if (!entries.length) return null
  return entries.sort((a, b) => b[1] - a[1])[0]
}

const getLastEntry = (record: Record<string, number>) => {
  const entries = Object.entries(record)
  if (!entries.length) return null
  return entries[entries.length - 1]
}

const latestTrend = computed(() => getLastEntry(chartsData.value.competitionTrend))
const topCollege = computed(() => getTopEntry(chartsData.value.collegeDistribution))
const topAward = computed(() => getTopEntry(chartsData.value.awardDistribution))
const topCrossMajor = computed(() => getTopEntry(chartsData.value.crossMajorAnalysis))
const lastUpdatedLabel = computed(() => formatDateTime(lastUpdated.value))
const currentRoles = computed(() => {
  try {
    const user = getStoredUser()
    if (Array.isArray(user?.roles)) return user.roles.filter(Boolean)
    if (typeof user?.role === 'string' && user.role) return [user.role]
  } catch (error) {
    console.error('Failed to resolve current roles:', error)
  }
  return []
})
const canManageExpertTags = computed(() => currentRoles.value.includes('ROLE_ADMIN'))
let themeObserver: MutationObserver | null = null

const syncTheme = () => {
  if (typeof document === 'undefined') return
  isDarkMode.value = document.documentElement.classList.contains('dark')
}

const chartPalette = computed(() => ({
  grid: isDarkMode.value ? 'rgba(148, 163, 184, 0.12)' : 'rgba(148, 163, 184, 0.16)',
  text: isDarkMode.value ? '#cbd5e1' : '#475569',
  textStrong: isDarkMode.value ? '#e2e8f0' : '#0f172a',
  primary: '#5856e9',
  primarySoft: isDarkMode.value ? 'rgba(129, 140, 248, 0.18)' : 'rgba(88, 86, 233, 0.14)',
  success: '#10b981',
  successSoft: isDarkMode.value ? 'rgba(16, 185, 129, 0.18)' : 'rgba(16, 185, 129, 0.12)',
  warning: '#f59e0b'
}))

const heroInsights = computed(() => [
  {
    key: 'trend',
    label: t('dashboard.latestTrend'),
    value: latestTrend.value ? formatCount(latestTrend.value[1]) : '--',
    helper: latestTrend.value?.[0] || t('common.noData'),
    icon: TrendCharts,
    tone: 'primary' as const
  },
  {
    key: 'college',
    label: t('dashboard.topCollege'),
    value: topCollege.value ? formatCount(topCollege.value[1]) : '--',
    helper: topCollege.value?.[0] || t('common.noData'),
    icon: User,
    tone: 'success' as const
  },
  {
    key: 'award',
    label: t('dashboard.leadingAward'),
    value: topAward.value ? formatCount(topAward.value[1]) : '--',
    helper: topAward.value?.[0] || t('common.noData'),
    icon: Trophy,
    tone: 'warning' as const
  }
])

const overviewCards = computed(() => [
  {
    key: 'users',
    title: t('dashboard.totalUsers'),
    value: overview.value.totalUsers,
    helper: topCollege.value ? `${t('dashboard.topCollege')}: ${topCollege.value[0]}` : t('common.updateRecently'),
    icon: User,
    tone: 'primary' as const
  },
  {
    key: 'competitions',
    title: t('dashboard.totalCompetitions'),
    value: overview.value.totalCompetitions,
    helper: latestTrend.value ? `${latestTrend.value[0]} · ${formatCount(latestTrend.value[1])}` : t('common.updateRecently'),
    icon: TrendCharts,
    tone: 'primary' as const
  },
  {
    key: 'teams',
    title: t('dashboard.totalTeams'),
    value: overview.value.totalTeams,
    helper: topCrossMajor.value ? `${t('dashboard.collaborationFocus')}: ${topCrossMajor.value[0]}` : t('common.updateRecently'),
    icon: Connection,
    tone: 'success' as const
  },
  {
    key: 'works',
    title: t('dashboard.worksSubmitted'),
    value: overview.value.totalWorks,
    helper: topAward.value ? `${t('dashboard.leadingAward')}: ${topAward.value[0]}` : t('common.updateRecently'),
    icon: Files,
    tone: 'warning' as const
  }
])

const predictionCards = computed(() => {
  if (!winningInsights.value || winningInsights.value.winningTeamSampleSize === 0) return []

  return [
    {
      key: 'senior',
      label: t('stats.seniorPresenceRate'),
      value: `${Math.round(winningInsights.value.seniorPresenceRate * 100)}%`,
      icon: TrendCharts,
      tone: 'primary' as const
    },
    {
      key: 'skills',
      label: t('stats.avgSkillCount'),
      value: winningInsights.value.avgSkillCount.toFixed(1),
      icon: MagicStick,
      tone: 'primary' as const
    },
    {
      key: 'team-size',
      label: t('stats.avgTeamSize'),
      value: winningInsights.value.avgTeamSize.toFixed(1),
      icon: User,
      tone: 'success' as const
    },
    {
      key: 'cross-major',
      label: t('stats.crossMajorRate'),
      value: `${Math.round(winningInsights.value.crossMajorRate * 100)}%`,
      icon: Connection,
      tone: 'warning' as const
    }
  ]
})

const quickActions = computed(() => {
  const items = [
    {
      key: 'users',
      title: t('dashboard.quickUserManagement'),
      description: t('dashboard.quickUserManagementDesc'),
      route: '/admin/users',
      icon: User,
      tone: 'primary' as const
    },
    {
      key: 'appeals',
      title: t('dashboard.quickAppealManagement'),
      description: t('dashboard.quickAppealManagementDesc'),
      route: '/admin/appeals',
      icon: Service,
      tone: 'warning' as const
    },
    {
      key: 'competition',
      title: t('dashboard.quickCompetitionCreate'),
      description: t('dashboard.quickCompetitionCreateDesc'),
      route: '/competition/create',
      icon: TrendCharts,
      tone: 'success' as const
    }
  ]

  if (canManageExpertTags.value) {
    items.push({
      key: 'tags',
      title: t('dashboard.quickTagGovernance'),
      description: t('dashboard.quickTagGovernanceDesc'),
      route: '/admin/expert-tags',
      icon: SetUp,
      tone: 'primary' as const
    })
  }

  return items
})

const operationsDigest = computed(() => [
  {
    key: 'college',
    label: t('dashboard.digestMostActiveCollege'),
    value: topCollege.value?.[0] || t('common.noData'),
    helper: topCollege.value ? formatCount(topCollege.value[1]) : '--'
  },
  {
    key: 'award',
    label: t('dashboard.digestAwardFocus'),
    value: topAward.value?.[0] || t('common.noData'),
    helper: topAward.value ? formatCount(topAward.value[1]) : '--'
  },
  {
    key: 'collab',
    label: t('dashboard.digestCollaborationFocus'),
    value: topCrossMajor.value?.[0] || t('common.noData'),
    helper: topCrossMajor.value ? formatCount(topCrossMajor.value[1]) : '--'
  }
])

const readinessItems = computed(() => [
  {
    key: 'trend',
    label: t('dashboard.readinessTrend'),
    ready: trendChartData.value.length > 0,
    detail: trendChartData.value.length > 0
      ? t('dashboard.readinessTrendReady', { count: trendChartData.value.length })
      : t('dashboard.readinessTrendEmpty')
  },
  {
    key: 'awards',
    label: t('dashboard.readinessAwards'),
    ready: awardChartData.value.length > 0,
    detail: awardChartData.value.length > 0
      ? t('dashboard.readinessAwardsReady', { count: awardChartData.value.length })
      : t('dashboard.readinessAwardsEmpty')
  },
  {
    key: 'insights',
    label: t('dashboard.readinessInsights'),
    ready: (winningInsights.value?.winningTeamSampleSize ?? 0) > 0,
    detail: (winningInsights.value?.winningTeamSampleSize ?? 0) > 0
      ? t('dashboard.winningSampleSize', { count: winningInsights.value?.winningTeamSampleSize ?? 0 })
      : t('dashboard.predictionEmptyHint')
  }
])

const fetchData = async () => {
  loading.value = true
  try {
    const [overviewRes, chartsRes, insightsRes] = await Promise.allSettled([
      getStatsOverview(),
      getStatsCharts(),
      getWinningInsightsData()
    ])

    if (overviewRes.status === 'fulfilled') {
      overview.value = overviewRes.value
    } else {
      console.error('Failed to fetch overview data:', overviewRes.reason)
    }

    if (chartsRes.status === 'fulfilled') {
      chartsData.value = chartsRes.value
    } else {
      console.error('Failed to fetch chart data:', chartsRes.reason)
    }

    if (insightsRes.status === 'fulfilled') {
      winningInsights.value = insightsRes.value
    } else {
      winningInsights.value = null
      console.error('Failed to fetch winning insights data:', insightsRes.reason)
    }

    if (overviewRes.status === 'fulfilled' || chartsRes.status === 'fulfilled' || insightsRes.status === 'fulfilled') {
      lastUpdated.value = new Date()
    }
  } catch (error) {
    console.error('Failed to fetch dashboard data:', error)
  } finally {
    loading.value = false
  }
}

const trendChartData = computed(() =>
  Object.entries(chartsData.value.competitionTrend).map(([label, value]) => ({ label, value }))
)

const collegeChartData = computed(() =>
  Object.entries(chartsData.value.collegeDistribution)
    .sort((a, b) => b[1] - a[1])
    .map(([label, value]) => ({ label, value }))
)

const awardChartData = computed(() =>
  Object.entries(chartsData.value.awardDistribution).map(([label, value]) => ({ label, value }))
)

const crossMajorChartData = computed(() =>
  Object.entries(chartsData.value.crossMajorAnalysis)
    .sort((a, b) => b[1] - a[1])
    .map(([label, value]) => ({ label, value }))
)

const successFactorChartData = computed(() =>
  Object.entries(winningInsights.value?.successFactors || {}).map(([label, value]) => ({ label, value }))
)

const navigateTo = (route: string) => {
  router.push(route)
}

onMounted(() => {
  syncTheme()
  if (typeof document !== 'undefined') {
    themeObserver = new MutationObserver(syncTheme)
    themeObserver.observe(document.documentElement, {
      attributes: true,
      attributeFilter: ['class']
    })
  }
  fetchData()
})

onBeforeUnmount(() => {
  themeObserver?.disconnect()
})
</script>

<template>
  <PageShell
    :title="t('dashboard.title')"
    max-width="1320px"
    data-testid="dashboard-page"
  >
    <template #eyebrow>{{ t('nav.dashboard') }}</template>
    <template #actions>
      <button
        type="button"
        :aria-label="t('common.refresh')"
        :title="t('common.refresh')"
        class="flex h-10 w-10 items-center justify-center rounded-full bg-white text-neutral-600 shadow-subtle transition-all duration-300 hover:scale-110 hover:text-primary-600 hover:shadow-md dark:bg-neutral-800 dark:text-neutral-300 dark:hover:text-primary-400"
        @click="fetchData"
      >
        <el-icon :size="18"><Refresh /></el-icon>
      </button>
    </template>

    <section class="dashboard-hero">
      <div class="dashboard-hero__bar"></div>

      <div class="dashboard-hero__head">
        <div class="dashboard-hero__meta">
          <StatusBadge :label="t('nav.statistics')" tone="primary" :dot="false" variant="outline" />
          <StatusBadge :label="t('dashboard.lastUpdated', { time: lastUpdatedLabel })" tone="neutral" :dot="false" variant="outline" />
          <StatusBadge :label="t('common.updateRecently')" tone="success" :dot="false" variant="soft" />
        </div>
      </div>

      <div class="dashboard-insights">
        <article v-for="item in heroInsights" :key="item.key" class="dashboard-insight">
          <div class="dashboard-insight__icon" :class="`dashboard-insight__icon--${item.tone}`">
            <el-icon :size="18">
              <component :is="item.icon" />
            </el-icon>
          </div>
          <div class="dashboard-insight__content">
            <div class="dashboard-insight__label">{{ item.label }}</div>
            <div class="dashboard-insight__value">{{ item.value }}</div>
            <div class="dashboard-insight__helper">{{ item.helper }}</div>
          </div>
        </article>
      </div>
    </section>

    <section class="dashboard-metrics">
      <MetricTile
        v-for="card in overviewCards"
        :key="card.key"
        :data-testid="`dashboard-total-${card.key}-card`"
        :label="card.title"
        :value="formatCount(card.value)"
        :helper="card.helper"
        :icon="card.icon"
        :tone="card.tone"
      />
    </section>

    <section v-loading="loading" class="dashboard-panels">
      <div class="dashboard-panel-grid">
        <article class="dashboard-panel">
          <header class="dashboard-panel__header">
            <div>
              <h2 class="dashboard-panel__title">{{ t('dashboard.trendTitle') }}</h2>
              <p class="dashboard-panel__description">{{ t('dashboard.trendDescription') }}</p>
            </div>
            <div class="dashboard-panel__meta">
              <span class="dashboard-panel__meta-label">{{ latestTrend?.[0] || t('common.noData') }}</span>
              <span class="dashboard-panel__meta-value">{{ latestTrend ? formatCount(latestTrend[1]) : '--' }}</span>
            </div>
          </header>
          <SimpleLineChart
            class="dashboard-chart"
            :items="trendChartData"
            :line-color="chartPalette.primary"
            :fill-color="chartPalette.primarySoft"
            :grid-color="chartPalette.grid"
            :text-color="chartPalette.text"
          />
        </article>

        <article class="dashboard-panel">
          <header class="dashboard-panel__header">
            <div>
              <h2 class="dashboard-panel__title">{{ t('dashboard.quickActionsTitle') }}</h2>
              <p class="dashboard-panel__description">{{ t('dashboard.quickActionsDescription') }}</p>
            </div>
            <div class="dashboard-panel__meta">
              <span class="dashboard-panel__meta-label">{{ t('dashboard.quickActionsCount') }}</span>
              <span class="dashboard-panel__meta-value">{{ quickActions.length }}</span>
            </div>
          </header>
          <div class="dashboard-actions-grid">
            <button
              v-for="item in quickActions"
              :key="item.key"
              type="button"
              class="dashboard-action-card"
              @click="navigateTo(item.route)"
            >
              <div class="dashboard-action-card__top">
                <div class="dashboard-insight__icon" :class="`dashboard-insight__icon--${item.tone}`">
                  <el-icon :size="18">
                    <component :is="item.icon" />
                  </el-icon>
                </div>
                <el-icon class="dashboard-action-card__arrow" :size="16"><ArrowRight /></el-icon>
              </div>
              <div class="dashboard-action-card__title">{{ item.title }}</div>
              <div class="dashboard-action-card__description">{{ item.description }}</div>
            </button>
          </div>
        </article>
      </div>

      <div class="dashboard-panel-grid">
        <article class="dashboard-panel">
          <header class="dashboard-panel__header">
            <div>
              <h2 class="dashboard-panel__title">{{ t('stats.awardDistribution') }}</h2>
              <p class="dashboard-panel__description">{{ t('dashboard.awardDescription') }}</p>
            </div>
            <div class="dashboard-panel__meta">
              <span class="dashboard-panel__meta-label">{{ topAward?.[0] || t('common.noData') }}</span>
              <span class="dashboard-panel__meta-value">{{ topAward ? formatCount(topAward[1]) : '--' }}</span>
            </div>
          </header>
          <SimpleDonutChart
            class="dashboard-chart"
            :items="awardChartData"
            :colors="[chartPalette.primary, chartPalette.success, chartPalette.warning, '#38bdf8', '#a78bfa', '#f97316']"
          />
        </article>

        <article class="dashboard-panel">
          <header class="dashboard-panel__header">
            <div>
              <h2 class="dashboard-panel__title">{{ t('dashboard.operationsDigestTitle') }}</h2>
              <p class="dashboard-panel__description">{{ t('dashboard.operationsDigestDescription') }}</p>
            </div>
            <div class="dashboard-panel__meta">
              <span class="dashboard-panel__meta-label">{{ t('dashboard.lastUpdatedShort') }}</span>
              <span class="dashboard-panel__meta-value">{{ lastUpdatedLabel }}</span>
            </div>
          </header>
          <div class="dashboard-digest-list">
            <article v-for="item in operationsDigest" :key="item.key" class="dashboard-digest-item">
              <div class="dashboard-digest-item__label">{{ item.label }}</div>
              <div class="dashboard-digest-item__value">{{ item.value }}</div>
              <div class="dashboard-digest-item__helper">{{ item.helper }}</div>
            </article>
          </div>
        </article>
      </div>

      <div class="dashboard-panel-grid">
        <article class="dashboard-panel">
          <header class="dashboard-panel__header">
            <div>
              <h2 class="dashboard-panel__title">{{ t('stats.winningCharacteristics') }}</h2>
              <p class="dashboard-panel__description">{{ t('dashboard.characteristicsDescription') }}</p>
            </div>
            <StatusBadge
              :label="(winningInsights?.winningTeamSampleSize ?? 0) > 0 ? t('dashboard.winningSampleSize', { count: winningInsights?.winningTeamSampleSize ?? 0 }) : t('stats.dataDriven')"
              tone="success"
              :dot="false"
              variant="soft"
            />
          </header>

          <div v-if="predictionCards.length" class="dashboard-analysis-grid">
            <MetricTile
              v-for="item in predictionCards"
              :key="item.key"
              :label="item.label"
              :value="item.value"
              :icon="item.icon"
              :tone="item.tone"
            />
          </div>
          <div v-else class="dashboard-empty">
            <EmptyState :title="t('common.noData')" :description="t('dashboard.predictionEmptyHint')" :icon="MagicStick" />
          </div>
        </article>

        <article class="dashboard-panel">
          <header class="dashboard-panel__header">
            <div>
              <h2 class="dashboard-panel__title">{{ t('dashboard.readinessTitle') }}</h2>
              <p class="dashboard-panel__description">{{ t('dashboard.readinessDescription') }}</p>
            </div>
            <div class="dashboard-panel__meta">
              <span class="dashboard-panel__meta-label">{{ t('dashboard.readinessSummary') }}</span>
              <span class="dashboard-panel__meta-value">{{ readinessItems.filter(item => item.ready).length }}/{{ readinessItems.length }}</span>
            </div>
          </header>
          <div class="dashboard-readiness-list">
            <article v-for="item in readinessItems" :key="item.key" class="dashboard-readiness-item">
              <div class="dashboard-readiness-item__top">
                <div class="dashboard-readiness-item__label">{{ item.label }}</div>
                <StatusBadge :label="item.ready ? t('dashboard.ready') : t('dashboard.pending')" :tone="item.ready ? 'success' : 'warning'" :dot="false" variant="soft" />
              </div>
              <div class="dashboard-readiness-item__detail">{{ item.detail }}</div>
            </article>
          </div>
        </article>
      </div>
    </section>
  </PageShell>
</template>

<style scoped>
.dashboard-hero,
.dashboard-panel {
  background: var(--ui-surface);
  border: 1px solid var(--ui-border);
  border-radius: 20px;
  box-shadow: var(--ui-shadow-sm);
}

.dashboard-hero {
  overflow: hidden;
  background:
    radial-gradient(circle at top right, rgba(88, 86, 233, 0.14), transparent 30%),
    var(--ui-surface);
}

.dashboard-hero__bar {
  height: 3px;
  background: linear-gradient(90deg, var(--ui-primary) 0%, #7c9cff 58%, #10b981 100%);
}

.dashboard-hero__head {
  display: flex;
  justify-content: flex-start;
  align-items: center;
  gap: 20px;
  padding: 20px 24px 12px;
}

.dashboard-hero__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.dashboard-insights {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
  padding: 0 24px 24px;
}

.dashboard-insight {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 16px;
  background: var(--ui-surface-soft);
  border: 1px solid var(--ui-border);
  border-radius: 16px;
}

.dashboard-insight__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 999px;
  flex-shrink: 0;
}

.dashboard-insight__icon--primary {
  color: #4f46e5;
  background: rgba(88, 86, 233, 0.12);
}

.dashboard-insight__icon--success {
  color: #047857;
  background: rgba(16, 185, 129, 0.12);
}

.dashboard-insight__icon--warning {
  color: #c2410c;
  background: rgba(249, 115, 22, 0.12);
}

.dashboard-insight__content {
  min-width: 0;
}

.dashboard-insight__label {
  font-size: 13px;
  color: var(--ui-text-muted);
}

.dashboard-insight__value {
  margin-top: 6px;
  font-size: 24px;
  line-height: 1.1;
  font-weight: 700;
  color: var(--ui-text);
}

.dashboard-insight__helper {
  margin-top: 6px;
  font-size: 12px;
  color: var(--ui-text-soft);
  line-height: 1.5;
}

.dashboard-metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.metric-tile:hover,
.dashboard-panel:hover {
  transform: translateY(-2px);
  border-color: var(--ui-border-strong);
  box-shadow: var(--ui-shadow-md);
}

.dashboard-panels {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.dashboard-panel-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.dashboard-panel {
  padding: 18px;
  transition: transform 180ms ease, box-shadow 180ms ease, border-color 180ms ease;
}

.dashboard-panel__header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 14px;
  margin-bottom: 14px;
}

.dashboard-panel__title {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  color: var(--ui-text);
}

.dashboard-panel__description {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--ui-text-muted);
}

.dashboard-panel__meta {
  min-width: 110px;
  padding: 10px 12px;
  border-radius: 16px;
  border: 1px solid var(--ui-border);
  background: var(--ui-surface-soft);
  text-align: right;
}

.dashboard-panel__meta-label {
  display: block;
  color: var(--ui-text-soft);
  font-size: 12px;
}

.dashboard-panel__meta-value {
  display: block;
  margin-top: 4px;
  color: var(--ui-text);
  font-size: 18px;
  line-height: 1.1;
  font-weight: 700;
}

.dashboard-chart {
  height: 320px;
}

.dashboard-chart--radar {
  height: 300px;
}

.dashboard-actions-grid,
.dashboard-digest-list,
.dashboard-readiness-list {
  display: grid;
  gap: 12px;
}

.dashboard-actions-grid {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.dashboard-action-card {
  display: flex;
  min-height: 148px;
  flex-direction: column;
  justify-content: space-between;
  padding: 16px;
  border: 1px solid var(--ui-border);
  border-radius: 18px;
  background: linear-gradient(180deg, var(--ui-surface-strong) 0%, var(--ui-surface-soft) 100%);
  text-align: left;
  transition: transform 180ms ease, box-shadow 180ms ease, border-color 180ms ease;
}

.dashboard-action-card:hover {
  transform: translateY(-2px);
  border-color: var(--ui-border-strong);
  box-shadow: var(--ui-shadow-sm);
}

.dashboard-action-card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.dashboard-action-card__arrow {
  color: var(--ui-text-soft);
}

.dashboard-action-card__title {
  margin-top: 18px;
  font-size: 16px;
  font-weight: 700;
  color: var(--ui-text);
}

.dashboard-action-card__description {
  margin-top: 8px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--ui-text-muted);
}

.dashboard-digest-item,
.dashboard-readiness-item {
  padding: 16px;
  border: 1px solid var(--ui-border);
  border-radius: 18px;
  background: var(--ui-surface-soft);
}

.dashboard-digest-item__label,
.dashboard-readiness-item__label {
  font-size: 13px;
  color: var(--ui-text-soft);
}

.dashboard-digest-item__value {
  margin-top: 8px;
  font-size: 20px;
  line-height: 1.3;
  font-weight: 700;
  color: var(--ui-text);
}

.dashboard-digest-item__helper,
.dashboard-readiness-item__detail {
  margin-top: 6px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--ui-text-muted);
}

.dashboard-readiness-item__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.dashboard-analysis-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.dashboard-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 240px;
  border: 1px dashed var(--ui-border-strong);
  border-radius: 16px;
  background: var(--ui-surface-soft);
}

@media (max-width: 1200px) {
  .dashboard-metrics {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 960px) {
  .dashboard-page {
    padding: 16px;
  }

  .dashboard-hero__head {
    flex-direction: column;
    align-items: stretch;
  }

  .dashboard-insights,
  .dashboard-panel-grid,
  .dashboard-actions-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .dashboard-metrics,
  .dashboard-analysis-grid {
    grid-template-columns: 1fr;
  }

  .dashboard-hero__head,
  .dashboard-insights {
    padding-left: 16px;
    padding-right: 16px;
  }

  .dashboard-hero__title {
    font-size: 24px;
  }

  .dashboard-panel__header {
    flex-direction: column;
  }

  .dashboard-panel__meta {
    width: 100%;
    text-align: left;
  }
}
</style>

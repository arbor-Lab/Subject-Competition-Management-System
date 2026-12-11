<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { getCompetitions } from '@/api/competition'
import { getMyTeams } from '@/api/team'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { getStatusConfig } from '@/utils/competitionUtils'
import { ArrowLeft, ArrowRight, Timer } from '@element-plus/icons-vue'
import PageShell from '@/components/ui/PageShell.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'

// Import Element Plus Locales
import zhCn from 'element-plus/dist/locale/zh-cn.mjs'
import en from 'element-plus/dist/locale/en.mjs'

interface Competition {
  id: number
  title: string
  status: string
  regStartTime: string
  regEndTime: string
  compStartTime: string
  compEndTime: string
}

const router = useRouter()
const { t, locale } = useI18n()

// Compute the locale for Element Plus Calendar
const calendarLocale = computed(() => {
  return locale.value === 'zh' ? zhCn : en
})

const competitions = ref<Competition[]>([])
const myCompetitionIds = ref<Set<number>>(new Set())
const onlyShowMyCompetitions = ref(false)
const loading = ref(false)
const currentDate = ref(new Date())

const handleMonthChange = (type: 'prev-month' | 'next-month') => {
  const date = new Date(currentDate.value)
  if (type === 'prev-month') {
    date.setMonth(date.getMonth() - 1)
  } else {
    date.setMonth(date.getMonth() + 1)
  }
  currentDate.value = date
}

const fetchAllCompetitions = async () => {
  loading.value = true
  try {
    // Get all competitions
    const response: any = await getCompetitions({ page: 0, size: 100 })
    competitions.value = response.content

    // Get user's competitions
    const myTeams = await getMyTeams()
    myCompetitionIds.value = new Set(myTeams.map((team: any) => team.competitionId))
  } catch (error) {
    console.error('Failed to fetch competitions for calendar:', error)
  } finally {
    loading.value = false
  }
}

const filteredCompetitions = computed(() => {
  if (!onlyShowMyCompetitions.value) return competitions.value
  return competitions.value.filter(comp => myCompetitionIds.value.has(comp.id))
})

const getEventsForDate = (date: Date) => {
  const dateStr = date.toLocaleDateString('sv-SE')
  const events: any[] = []

  filteredCompetitions.value.forEach(comp => {
    if (comp.regStartTime && comp.regStartTime.startsWith(dateStr)) {
      events.push({ type: 'regStart', title: comp.title, id: comp.id, label: t('competition.milestones.registrationStart') })
    }
    if (comp.regEndTime && comp.regEndTime.startsWith(dateStr)) {
      events.push({ type: 'regEnd', title: comp.title, id: comp.id, label: t('competition.milestones.registrationEnd') })
    }
    if (comp.compStartTime && comp.compStartTime.startsWith(dateStr)) {
      events.push({ type: 'compStart', title: comp.title, id: comp.id, label: t('competition.milestones.competitionStart') })
    }
    if (comp.compEndTime && comp.compEndTime.startsWith(dateStr)) {
      events.push({ type: 'compEnd', title: comp.title, id: comp.id, label: t('competition.milestones.competitionEnd') })
    }
  })

  return events
}

const goToDetail = (id: number) => {
  router.push(`/competition/${id}`)
}

const upcomingCompetitions = computed(() => {
  const now = new Date()
  return filteredCompetitions.value
    .filter(comp => {
      const compStart = new Date(comp.compStartTime)
      return compStart > now
    })
    .sort((a, b) => new Date(a.compStartTime).getTime() - new Date(b.compStartTime).getTime())
    .slice(0, 5)
})

onMounted(() => {
  fetchAllCompetitions()
})
</script>

<template>
  <PageShell
    :title="t('competition.calendarView')"
    :subtitle="t('competition.calendarSubtitle')"
    max-width="1320px"
  >
    <template #eyebrow>{{ t('nav.competitions') }}</template>
    <template #actions>
      <div class="flex items-center gap-4">
        <el-switch
          v-model="onlyShowMyCompetitions"
          :active-text="t('competition.onlyMy')"
          class="my-competitions-switch"
        />
        <el-button @click="router.push('/')" :icon="ArrowLeft">{{ t('common.back') }}</el-button>
      </div>
    </template>

    <!-- Legend (Moved to top) -->
    <div class="mb-6 flex flex-wrap gap-x-6 gap-y-2 px-4 py-2.5 bg-[color:var(--ui-surface)] backdrop-blur-sm rounded-xl border border-[var(--ui-border)] text-xs font-medium text-[var(--ui-text-soft)]">
      <div class="flex items-center gap-2">
        <span class="w-2.5 h-2.5 rounded-full bg-blue-500 ring-4 ring-blue-500/10"></span>
        {{ t('competition.milestones.registrationStart') }}
      </div>
      <div class="flex items-center gap-2">
        <span class="w-2.5 h-2.5 rounded-full bg-orange-500 ring-4 ring-orange-500/10"></span>
        {{ t('competition.milestones.registrationEnd') }}
      </div>
      <div class="flex items-center gap-2">
        <span class="w-2.5 h-2.5 rounded-full bg-green-500 ring-4 ring-green-500/10"></span>
        {{ t('competition.milestones.competitionStart') }}
      </div>
      <div class="flex items-center gap-2">
        <span class="w-2.5 h-2.5 rounded-full bg-red-500 ring-4 ring-red-500/10"></span>
        {{ t('competition.milestones.competitionEnd') }}
      </div>
    </div>

    <div class="flex flex-col lg:flex-row gap-6">
      <!-- Left: Calendar -->
      <div class="flex-1">
        <el-card shadow="never" class="!border-none !bg-transparent" v-loading="loading">
          <el-config-provider :locale="calendarLocale">
            <el-calendar v-model="currentDate">
              <template #header="{ date, selectDate }">
                <div class="flex items-center gap-4">
                  <span class="text-lg font-bold text-primary-700">{{ date }}</span>
                  <el-button-group>
                    <el-button size="small" @click="handleMonthChange('prev-month')">
                      <el-icon><ArrowLeft /></el-icon>
                    </el-button>
                    <el-button size="small" @click="currentDate = new Date()">{{ t('common.today') }}</el-button>
                    <el-button size="small" @click="handleMonthChange('next-month')">
                      <el-icon><ArrowRight /></el-icon>
                    </el-button>
                  </el-button-group>
                </div>
              </template>
              <template #date-cell="{ data }">
                <div class="calendar-cell h-full p-1 overflow-hidden">
                  <div class="text-right text-xs text-[var(--ui-text-soft)] mb-1">
                    {{ data.day.split('-').slice(-1)[0] }}
                  </div>
                  <div class="events-list space-y-1 overflow-y-auto max-h-[85px] scrollbar-hide">
                    <div
                      v-for="(event, index) in getEventsForDate(new Date(data.day))"
                      :key="index"
                      class="event-item px-1 py-0.5 rounded cursor-pointer transition-all hover:scale-[1.02] flex items-start gap-1 group/event"
                      :class="{
                        'bg-blue-500/10 text-blue-700 border-l-2 border-blue-500': event.type === 'regStart',
                        'bg-orange-500/10 text-orange-700 border-l-2 border-orange-500': event.type === 'regEnd',
                        'bg-green-500/10 text-green-700 border-l-2 border-green-500': event.type === 'compStart',
                        'bg-red-500/10 text-red-700 border-l-2 border-red-500': event.type === 'compEnd'
                      }"
                      @click.stop="goToDetail(event.id)"
                      :title="`${event.label}: ${event.title}`"
                    >
                      <div class="mt-1 w-1 h-1 rounded-full shrink-0" :class="{
                        'bg-blue-500': event.type === 'regStart',
                        'bg-orange-500': event.type === 'regEnd',
                        'bg-green-500': event.type === 'compStart',
                        'bg-red-500': event.type === 'compEnd'
                      }"></div>
                      <span class="text-[9px] font-bold leading-[1.1] flex-1 break-all line-clamp-2">{{ event.title }}</span>
                    </div>
                  </div>
                </div>
              </template>
            </el-calendar>
          </el-config-provider>
        </el-card>
      </div>

      <!-- Right: Daily Details Sidebar -->
      <div class="lg:sticky lg:top-4 w-full lg:w-80 space-y-4">
        <el-card shadow="never" class="!border-[var(--ui-border)] info-card">
          <template #header>
            <div class="flex items-center justify-between">
              <span class="font-bold text-[var(--ui-text-muted)]">{{ t('competition.dailySchedule') }}</span>
              <span class="text-xs font-medium text-primary-600 bg-primary-50 px-2 py-0.5 rounded-full">
                {{ currentDate.toLocaleDateString(locale === 'zh' ? 'zh-CN' : 'en-US', { month: 'short', day: 'numeric', weekday: 'short' }) }}
              </span>
            </div>
          </template>
          
          <div v-if="getEventsForDate(currentDate).length > 0" class="space-y-3">
            <div 
              v-for="(event, index) in getEventsForDate(currentDate)" 
              :key="index"
              class="group cursor-pointer p-3 rounded-lg border border-transparent hover:border-primary-100 hover:bg-primary-50/30 transition-all"
              @click="goToDetail(event.id)"
            >
              <div class="flex items-start gap-3">
                <div class="mt-1 w-2 h-2 rounded-full shrink-0" :class="{
                  'bg-blue-500': event.type === 'regStart',
                  'bg-orange-500': event.type === 'regEnd',
                  'bg-green-500': event.type === 'compStart',
                  'bg-red-500': event.type === 'compEnd'
                }"></div>
                <div class="min-w-0 flex-1">
                  <div class="text-xs font-bold text-primary-600 mb-1 flex items-center justify-between">
                    {{ event.label }}
                    <el-icon class="opacity-0 group-hover:opacity-100 transition-opacity"><ArrowRight /></el-icon>
                  </div>
                  <div class="text-sm font-medium text-[var(--ui-text)] line-clamp-2 leading-snug">
                    {{ event.title }}
                  </div>
                </div>
              </div>
            </div>
          </div>
          <div v-else class="py-8 text-center">
            <el-empty :description="t('competition.noEvents')" :image-size="60" />
          </div>
        </el-card>

        <el-card shadow="never" class="!border-[var(--ui-border)] info-card">
          <template #header>
            <div class="flex items-center gap-2">
              <el-icon class="text-orange-500"><Timer /></el-icon>
              <span class="font-bold text-[var(--ui-text-muted)]">{{ t('competition.upcomingMilestones') }}</span>
            </div>
          </template>
          
          <div v-if="upcomingCompetitions.length > 0" class="space-y-4">
            <div 
              v-for="comp in upcomingCompetitions.slice(0, 5)" 
              :key="comp.id"
              class="relative pl-4 border-l-2 border-[var(--ui-border)] hover:border-orange-200 transition-colors cursor-pointer"
              @click="goToDetail(comp.id)"
            >
              <div class="text-[11px] text-[var(--ui-text-soft)] mb-1">
                {{ new Date(comp.compStartTime).toLocaleDateString(locale === 'zh' ? 'zh-CN' : 'en-US', { month: 'short', day: 'numeric' }) }}
              </div>
              <div class="text-sm font-semibold text-[var(--ui-text-muted)] truncate mb-1">
                {{ comp.title }}
              </div>
              <div class="flex items-center gap-1.5">
                <StatusBadge :status="comp.status" :label="t(`competition.status.${comp.status}`)" />
              </div>
            </div>
          </div>
          <div v-else class="text-center py-4 text-xs text-[var(--ui-text-soft)]">
            {{ t('common.noData') }}
          </div>
        </el-card>
      </div>
    </div>
  </PageShell>
</template>

<style scoped>
.calendar-container :deep(.el-calendar) {
  --el-calendar-border: 1px solid var(--ui-border);
  --el-calendar-header-border-bottom: 1px solid var(--ui-border);
  --el-calendar-selected-bg-color: #f0f9ff;
  border-radius: 12px;
  overflow: hidden;
  border: 1px solid var(--ui-border);
}

.calendar-container :deep(.el-calendar-table .el-calendar-day) {
  height: 120px;
  padding: 0;
  transition: background-color 0.2s;
}

.calendar-container :deep(.el-calendar-table .el-calendar-day:hover) {
  background-color: var(--ui-surface-soft);
}

.calendar-container :deep(.el-calendar-table td.is-selected .el-calendar-day) {
  background-color: #f0f9ff;
}

.event-item:hover {
  filter: brightness(0.95);
  transform: translateY(-1px);
}

.events-list::-webkit-scrollbar {
  width: 2px;
}

.events-list::-webkit-scrollbar-thumb {
  background: rgba(148, 163, 184, 0.38);
  border-radius: 2px;
}
/* Custom Scrollbar for events */
.scrollbar-hide::-webkit-scrollbar {
  display: none;
}
.scrollbar-hide {
  -ms-overflow-style: none;
  scrollbar-width: none;
}

.el-calendar :deep(.el-calendar-table .el-calendar-day) {
  padding: 4px;
  height: 120px;
  transition: background-color 0.2s;
}

.el-calendar :deep(.el-calendar-table .el-calendar-day:hover) {
  background-color: #f8fafc;
}

.event-item {
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.05);
}

.info-card {
  border-radius: 12px;
  overflow: hidden;
}

.info-card :deep(.el-card__header) {
  background-color: #fafafa;
  padding: 12px 16px;
  border-bottom: 1px solid #f0f0f0;
}

.my-competitions-switch :deep(.el-switch__label) {
  font-size: 13px;
  color: #64748b;
}

.my-competitions-switch :deep(.el-switch__label.is-active) {
  color: #0ea5e9;
  font-weight: 500;
}
</style>

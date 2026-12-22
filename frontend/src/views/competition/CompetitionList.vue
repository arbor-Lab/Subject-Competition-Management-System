<script setup lang="ts">
import { ref, onMounted, computed, watch } from 'vue'
import { getCompetitions, reserveCompetition, cancelReservation, getMyReservations } from '@/api/competition'
import { getRecommendedCompetitions } from '@/api/recommendation'
import { useRouter, useRoute } from 'vue-router'
import { Search, Bell, Calendar, BellFilled, Star } from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { formatTag } from '@/utils/tagUtils'
import { getStatusConfig } from '@/utils/competitionUtils'
import PageShell from '@/components/ui/PageShell.vue'
import PageSection from '@/components/ui/PageSection.vue'
import FilterToolbar from '@/components/ui/FilterToolbar.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LoadingSkeleton from '@/components/ui/LoadingSkeleton.vue'
import ListCard from '@/components/ui/ListCard.vue'

interface Competition {
  id: number
  title: string
  description: string
  hostUnit: string
  level: string
  type: string
  status: string
  regStartTime: string
  regEndTime: string
  compStartTime: string
  compEndTime: string
  reviewStartTime: string
  reviewEndTime: string
  conclusionTime: string
  tags: string[]
  coverImage: string
  matchScore?: number
  matchReason?: string
}

const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()
const competitions = ref<Competition[]>([])
const recommendedCompetitions = ref<Competition[]>([])
const loading = ref(false)
const recommendedLoading = ref(false)
const reservedCompetitionIds = ref<Set<number>>(new Set())
const { t, locale } = useI18n()
const activeTab = ref('ALL') // ALL, REGISTERING, SOON, COMPETING, ENDED
const readRouteKeyword = () => {
  const raw = route.query.q ?? route.query.keyword
  return typeof raw === 'string' ? raw.trim() : ''
}
const keyword = ref(readRouteKeyword())
const statusTabs = ['ALL', 'PUBLISHED', 'REGISTRATION', 'PREPARING', 'ONGOING', 'REVIEWING', 'RESULT_ANNOUNCED', 'ENDED', 'CANCELLED']

const fetchCompetitions = async () => {
  loading.value = true
  try {
    const params: any = { page: 0, size: 20 }
    if (activeTab.value !== 'ALL') {
            params.status = activeTab.value
        }
    if (keyword.value) params.keyword = keyword.value

    const response: any = await getCompetitions(params)
    competitions.value = response.content
  } catch (error) {
    console.error(error)
  } finally {
    loading.value = false
  }
}

const fetchReservations = async () => {
    if (!authStore.user) return
    try {
        const ids: any = await getMyReservations()
        reservedCompetitionIds.value = new Set(ids)
    } catch (e) {
        console.error('Failed to fetch reservations', e)
    }
}

const fetchRecommended = async () => {
    // Only students get recommendations
    if (!authStore.user?.roles?.includes('ROLE_STUDENT')) return
    
    recommendedLoading.value = true
    try {
        const response: any = await getRecommendedCompetitions()
        recommendedCompetitions.value = response
    } catch (error) {
        console.error('Failed to fetch recommendations:', error)
    } finally {
        recommendedLoading.value = false
    }
}

const handleTabChange = () => {
    fetchCompetitions()
}

const handleClearKeyword = () => {
    keyword.value = ''
    if (route.query.q || route.query.keyword) {
        router.replace({ path: '/', query: {} })
    }
    fetchCompetitions()
}

watch(
    () => [route.query.q, route.query.keyword],
    () => {
        const nextKeyword = readRouteKeyword()
        if (nextKeyword !== keyword.value) {
            keyword.value = nextKeyword
            fetchCompetitions()
        }
    }
)

const isReserved = (compId: number) => {
    return reservedCompetitionIds.value.has(compId)
}

const handleReserve = async (comp: any, event: Event) => {
    event.stopPropagation()
    const reserved = isReserved(comp.id)
    try {
        if (!reserved) {
            await ElMessageBox.confirm(
                t('competition.reserveConfirm'),
                t('common.confirm'),
                { confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel') }
            )
        }
        if (reserved) {
            await cancelReservation(comp.id)
            reservedCompetitionIds.value.delete(comp.id)
            ElMessage.success(t('competition.reserveCancel'))
        } else {
            await reserveCompetition(comp.id)
            reservedCompetitionIds.value.add(comp.id)
            ElMessage.success(t('competition.reserveSuccess'))
        }
    } catch (e) {
        // cancelled
    }
}

onMounted(() => {
  fetchCompetitions()
  fetchRecommended()
  fetchReservations()
})

const goToDetail = (id: number) => {
    router.push(`/competition/${id}`)
}

const getLevelLabel = (level: string) => {
    return t(`competition.levels.${level}`) || level
}

const getTypeLabel = (type: string) => {
    return t(`competition.types.${type}`) || type
}

// Visual Helpers for Option 4
const getCountdownText = (comp: Competition) => {
    const now = new Date()
    if (comp.status === 'REGISTRATION') {
        const end = new Date(comp.regEndTime)
        const diff = Math.ceil((end.getTime() - now.getTime()) / (1000 * 60 * 60 * 24))
        if (diff <= 0) return t('competition.endsToday')
        return t('competition.deadline', { days: diff })
    } else if (comp.status === 'PUBLISHED') {
        const start = new Date(comp.regStartTime)
        const diff = Math.ceil((start.getTime() - now.getTime()) / (1000 * 60 * 60 * 24))
        if (diff <= 0) return t('competition.startsToday')
        return t('competition.startsIn', { days: diff })
    }
    return null
}

const getProgressPercentage = (comp: Competition) => {
    const statuses = ['REGISTRATION', 'PREPARING', 'ONGOING', 'REVIEWING', 'RESULT_ANNOUNCED', 'ENDED']
    const currentIndex = statuses.indexOf(comp.status)
    if (currentIndex === -1) return 0
    return Math.round(((currentIndex + 1) / statuses.length) * 100)
}

const getCurrentPhase = (comp: Competition) => {
    if (['REGISTRATION'].includes(comp.status)) return 'registration'
    if (['PREPARING', 'ONGOING'].includes(comp.status)) return 'competition'
    if (['REVIEWING'].includes(comp.status)) return 'review'
    if (['RESULT_ANNOUNCED', 'ENDED'].includes(comp.status)) return 'result'
    return null
}

const getCompetitionTimeInfo = (comp: Competition) => {
    const { status, regStartTime, regEndTime, compEndTime, reviewEndTime, conclusionTime } = comp
    
    switch (status) {
        case 'PUBLISHED':
            return {
                label: t('competition.regStartTime'),
                value: regStartTime
            }
        case 'REGISTRATION':
            return {
                label: t('competition.regDeadline'),
                value: regEndTime
            }
        case 'PREPARING':
        case 'ONGOING':
            return {
                label: t('competition.compDeadline'),
                value: compEndTime
            }
        case 'REVIEWING':
            return {
                label: t('competition.reviewDeadline'),
                value: reviewEndTime
            }
        case 'RESULT_ANNOUNCED':
        case 'ENDED':
            return {
                label: t('competition.endedTime'),
                value: conclusionTime || reviewEndTime
            }
        default:
            return {
                label: t('competition.regDeadline'),
                value: regEndTime
            }
    }
}

</script>

<template>
  <PageShell
    :title="t('nav.competitions')"
    max-width="1320px"
    data-testid="competition-list-page"
  >
    <template #eyebrow>{{ t('common.scms') }}</template>
    <template #actions>
      <el-button :icon="Star" @click="router.push('/competition/reservations')">
        {{ t('competition.myReservations') }}
      </el-button>
      <el-button :icon="Calendar" @click="router.push('/competition/calendar')">
        {{ t('competition.calendarView') }}
      </el-button>
    </template>
    <PageSection>
      <div class="competition-list-filters">
        <FilterToolbar class="competition-list-toolbar">
          <div class="competition-list-search-group">
            <el-input
              v-model="keyword"
              data-testid="competition-search-input"
              clearable
              size="large"
              :placeholder="t('competition.filterPlaceholder')"
              class="competition-list-search__input"
              @clear="handleClearKeyword"
              @keyup.enter="fetchCompetitions"
            >
              <template #prefix>
                <el-icon><Search /></el-icon>
              </template>
              <template #append>
                <el-button
                  type="primary"
                  :icon="Search"
                  class="competition-list-search__append"
                  :aria-label="t('common.search')"
                  @click="fetchCompetitions"
                />
              </template>
            </el-input>
          </div>

          <template #actions>
            <div class="competition-list-tabs" role="tablist" :aria-label="t('competition.list.title')">
              <button
                v-for="tab in statusTabs"
                :key="tab"
                type="button"
                class="competition-list-tab"
                :class="{ 'competition-list-tab--active': activeTab === tab }"
                @click="activeTab = tab; handleTabChange()"
              >
                {{ t(`competition.status.${tab}`) }}
              </button>
            </div>
          </template>
        </FilterToolbar>
      </div>

      <template v-if="loading">
        <LoadingSkeleton :rows="2" :columns="4" card-height="260px" />
      </template>

      <template v-else-if="competitions.length === 0 && recommendedCompetitions.length === 0">
        <EmptyState
          :title="t('common.noData')"
          :description="t('competition.filterPlaceholder')"
          :icon="Search"
        />
      </template>

      <template v-else>
        <div class="space-y-6">
          <div class="competition-list-recommended">
          <PageSection
            v-if="recommendedCompetitions.length > 0 && activeTab === 'ALL' && !keyword"
            :title="t('competition.recommendedForYou')"
            :description="t('home.matchScoreDesc')"
            :surface="false"
          >
            <div class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-4">
              <ListCard
                v-for="comp in recommendedCompetitions.slice(0, 4)"
                :key="'rec-' + comp.id"
              >
                <div class="group flex h-full flex-col cursor-pointer p-5" @click="goToDetail(comp.id)">
                <div class="mb-3 flex items-start justify-between gap-3">
                  <StatusBadge
                    :status="comp.status"
                    :label="t(`competition.status.${comp.status}`)"
                  />
                  <span
                    v-if="isReserved(comp.id)"
                    class="rounded-full bg-emerald-50 px-2.5 py-0.5 text-[11px] font-semibold text-emerald-700 dark:bg-emerald-900/30 dark:text-emerald-300 flex items-center gap-1"
                  >
                    <el-icon :size="12"><BellFilled /></el-icon>
                    {{ t('competition.reserved') }}
                  </span>
                  <div
                    v-if="getCountdownText(comp)"
                    class="rounded-full bg-orange-50 px-3 py-1 text-[11px] font-semibold text-orange-700 dark:bg-orange-950/20 dark:text-orange-300"
                  >
                    {{ getCountdownText(comp) }}
                  </div>
                </div>
                <div v-if="(comp.matchScore ?? 0) > 0" class="mb-3">
                  <span class="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-bold bg-gradient-to-r from-primary-500 to-purple-500 text-white shadow-sm">
                    {{ Math.round(comp.matchScore ?? 0) }}% ✦ {{ t('home.smartRecommend') }}
                  </span>
                </div>
                  <h3 class="text-base font-bold text-neutral-800 dark:text-neutral-100 leading-snug line-clamp-2 mb-2 group-hover:text-primary-600 dark:group-hover:text-primary-300 transition-colors">
                    {{ comp.title }}
                  </h3>
                  <p class="text-xs text-neutral-500 dark:text-neutral-400 mb-3 truncate">{{ comp.hostUnit }}</p>
                  <div class="flex flex-wrap gap-2 mb-3">
                    <span v-if="comp.level" class="px-2 py-1 rounded-full text-[11px] font-semibold bg-primary-50 text-primary-700 dark:bg-primary-900/40 dark:text-primary-300">
                      {{ getLevelLabel(comp.level) }}
                    </span>
                    <span v-if="comp.type" class="px-2 py-1 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 dark:bg-emerald-900/40 dark:text-emerald-300">
                      {{ getTypeLabel(comp.type) }}
                    </span>
                  </div>
                  <p class="text-sm text-neutral-600 dark:text-neutral-300 line-clamp-3 leading-relaxed mb-4 flex-1">
                    {{ comp.description }}
                  </p>

                  <div class="pt-4 border-t border-neutral-100 dark:border-neutral-700 flex items-center justify-between text-xs text-neutral-500 dark:text-neutral-400">
                    <span>{{ getCompetitionTimeInfo(comp).label }}</span>
                    <span>{{ new Date(getCompetitionTimeInfo(comp).value).toLocaleDateString() }}</span>
                  </div>
                </div>
              </ListCard>
            </div>
          </PageSection>
          </div>

          <div class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-4">
            <ListCard v-for="comp in competitions" :key="comp.id">
              <div class="group flex h-full flex-col cursor-pointer p-5" @click="goToDetail(comp.id)">
                <div class="mb-3 flex items-start justify-between gap-3">
                  <StatusBadge
                    :status="comp.status"
                    :label="t(`competition.status.${comp.status}`)"
                  />
                  <span
                    v-if="isReserved(comp.id)"
                    class="rounded-full bg-emerald-50 px-2.5 py-0.5 text-[11px] font-semibold text-emerald-700 dark:bg-emerald-900/30 dark:text-emerald-300 flex items-center gap-1"
                  >
                    <el-icon :size="12"><BellFilled /></el-icon>
                    {{ t('competition.reserved') }}
                  </span>
                  <div
                    v-if="getCountdownText(comp)"
                    class="rounded-full bg-orange-50 px-3 py-1 text-[11px] font-semibold text-orange-700 dark:bg-orange-950/20 dark:text-orange-300"
                  >
                    {{ getCountdownText(comp) }}
                  </div>
                </div>
                <h3 class="text-base font-bold text-neutral-800 dark:text-neutral-100 leading-snug line-clamp-2 mb-2 group-hover:text-primary-600 dark:group-hover:text-primary-300 transition-colors">
                  {{ comp.title }}
                </h3>
                <div class="flex items-center gap-2 text-xs text-neutral-500 dark:text-neutral-400 mb-3">
                  <el-icon><Trophy /></el-icon>
                  <span class="truncate">{{ comp.hostUnit }}</span>
                </div>
                <div class="flex flex-wrap gap-2 mb-3">
                  <span v-if="comp.level" class="px-2 py-1 rounded-full text-[11px] font-semibold bg-primary-50 text-primary-700 dark:bg-primary-900/40 dark:text-primary-300">
                    {{ getLevelLabel(comp.level) }}
                  </span>
                  <span v-if="comp.type" class="px-2 py-1 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 dark:bg-emerald-900/40 dark:text-emerald-300">
                    {{ getTypeLabel(comp.type) }}
                  </span>
                  <template v-if="comp.tags && comp.tags.length > 0">
                    <span
                      v-for="tag in comp.tags.slice(0, 2)"
                      :key="tag"
                      class="px-2 py-1 rounded-full text-[11px] font-medium bg-neutral-100 text-neutral-500 dark:bg-neutral-800 dark:text-neutral-300"
                    >
                      #{{ formatTag(tag, locale) }}
                    </span>
                  </template>
                </div>
                <p class="text-sm text-neutral-600 dark:text-neutral-300 line-clamp-3 leading-relaxed mb-4 flex-1">
                  {{ comp.description }}
                </p>
                <div v-if="comp.status !== 'CANCELLED' && comp.status !== 'PUBLISHED'" class="mb-4">
                  <div class="flex justify-between text-[10px] text-neutral-400 dark:text-neutral-500 mb-2">
                    <span :class="{ 'text-primary-600 dark:text-primary-300 font-bold': getCurrentPhase(comp) === 'registration' }">{{ t('competition.phases.registration') }}</span>
                    <span :class="{ 'text-primary-600 dark:text-primary-300 font-bold': getCurrentPhase(comp) === 'competition' }">{{ t('competition.phases.competition') }}</span>
                    <span :class="{ 'text-primary-600 dark:text-primary-300 font-bold': getCurrentPhase(comp) === 'review' }">{{ t('competition.phases.review') }}</span>
                    <span :class="{ 'text-primary-600 dark:text-primary-300 font-bold': getCurrentPhase(comp) === 'result' }">{{ t('competition.phases.result') }}</span>
                  </div>
                  <div class="h-1.5 rounded-full bg-neutral-100 dark:bg-neutral-800 overflow-hidden">
                    <div class="h-full bg-primary-500 dark:bg-primary-400 transition-all duration-1000" :style="{ width: getProgressPercentage(comp) + '%' }" />
                  </div>
                </div>
                <div class="pt-4 border-t border-neutral-100 dark:border-neutral-700 flex items-center justify-between gap-3 text-xs text-neutral-500 dark:text-neutral-400">
                  <div class="min-w-0">
                    <div class="font-medium text-neutral-700 dark:text-neutral-200">{{ getCompetitionTimeInfo(comp).label }}</div>
                    <div>{{ new Date(getCompetitionTimeInfo(comp).value).toLocaleDateString() }}</div>
                  </div>
                  <el-button
                    v-if="comp.status === 'PUBLISHED'"
                    :type="isReserved(comp.id) ? 'success' : 'warning'"
                    size="small"
                    :plain="!isReserved(comp.id)"
                    :icon="isReserved(comp.id) ? BellFilled : Bell"
                    @click="handleReserve(comp, $event)"
                    class="!h-9"
                  >
                    {{ isReserved(comp.id) ? t('competition.reserved') : t('competition.reserve') }}
                  </el-button>
                  <div v-else class="text-primary-600 dark:text-primary-300 font-semibold">
                    {{ t('common.details') }} →
                  </div>
                </div>
              </div>
            </ListCard>
          </div>
        </div>
      </template>
    </PageSection>
  </PageShell>
</template>

<style scoped>
.competition-list-filters {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 20px;
  margin-bottom: 24px;
  border: 1px solid var(--ui-border);
  border-radius: calc(var(--ui-radius-lg) - 4px);
  background:
    linear-gradient(180deg, var(--ui-surface-strong) 0%, var(--ui-surface-soft) 100%);
  box-shadow: var(--ui-shadow-sm);
}

.competition-list-toolbar {
  display: grid;
  grid-template-columns: clamp(200px, 22vw, 280px) minmax(0, 1fr);
  align-items: center;
  gap: 18px;
}

.competition-list-toolbar :deep(.filter-toolbar__main) {
  min-width: 0;
}

.competition-list-toolbar :deep(.filter-toolbar__actions) {
  min-width: 0;
  overflow: hidden;
  padding-left: 18px;
  border-left: 1px solid color-mix(in srgb, var(--ui-border) 86%, transparent);
}

.competition-list-search-group {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  align-items: center;
  gap: 12px;
  width: 100%;
}

.competition-list-search__input {
  min-width: 0;
}

.competition-list-search__input :deep(.el-input__wrapper) {
  min-height: 46px;
  border-radius: 16px 0 0 16px;
  background: var(--ui-surface-strong);
  box-shadow: 0 0 0 1px var(--ui-border) inset;
}

.competition-list-search__input :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px var(--ui-primary) inset, 0 0 0 4px color-mix(in srgb, var(--ui-primary) 12%, transparent);
}

.competition-list-search__input :deep(.el-input-group__append) {
  padding: 0;
  border: none;
  background: transparent;
  box-shadow: none;
}

.competition-list-search__input :deep(.el-input__inner) {
  color: var(--ui-text);
}

.competition-list-search__append {
  min-height: 46px;
  min-width: 52px;
  padding-inline: 0;
  border-radius: 0 16px 16px 0;
  border: 0;
}

.competition-list-tabs {
  display: flex;
  gap: 10px;
  width: 100%;
  min-width: 0;
  overflow-x: auto;
  padding-bottom: 4px;
  justify-content: flex-start;
  scrollbar-width: none;
}

.competition-list-tabs::-webkit-scrollbar {
  display: none;
}

.competition-list-tab {
  flex-shrink: 0;
  padding: 10px 14px;
  border-radius: 999px;
  border: 1px solid var(--ui-border);
  background: var(--ui-surface-strong);
  color: var(--ui-text-soft);
  font-size: 0.78rem;
  font-weight: 700;
  line-height: 1;
  white-space: nowrap;
  transition: all 0.2s ease;
}

.competition-list-tab:hover {
  color: var(--ui-primary);
  border-color: color-mix(in srgb, var(--ui-primary) 28%, var(--ui-border));
  background: color-mix(in srgb, var(--ui-primary) 8%, var(--ui-surface));
}

.competition-list-tab--active {
  border-color: transparent;
  background: var(--ui-primary);
  color: white;
  box-shadow: var(--ui-shadow-sm);
}

@media (max-width: 1080px) {
  .competition-list-toolbar {
    grid-template-columns: 1fr;
    align-items: stretch;
  }

  .competition-list-toolbar :deep(.filter-toolbar__actions) {
    padding-left: 0;
    border-left: 0;
  }
}

@media (max-width: 900px) {
  .competition-list-search-group {
    grid-template-columns: minmax(0, 1fr) auto;
  }
}

@media (max-width: 640px) {
  .competition-list-filters {
    padding: 16px;
  }

  .competition-list-search-group {
    grid-template-columns: 1fr;
  }

  .competition-list-search__submit,
  .competition-list-search__reset {
    width: 100%;
  }
}

/* 防止外层 PageSection 的 overflow:hidden + border-radius 裁剪内容 */
.competition-list-recommended :deep(.page-section__header) {
  padding-left: 2px;
  padding-top: 2px;
}
</style>

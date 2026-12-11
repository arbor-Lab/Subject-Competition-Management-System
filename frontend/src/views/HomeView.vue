<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { getCompetitions, getMatchingCompetitionsForMe } from '@/api/competition'
import { useAuthStore } from '@/stores/auth'
import { Plus, Trophy, DataLine, Clock } from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'
import { formatTag } from '@/utils/tagUtils'
import { getLevelLabel, getTypeLabel } from '@/utils/competitionUtils'
import { getMatchPercent } from '@/utils/match'
import { getCompetitionTagLabels } from '@/utils/tagProfile'

import HeroBanner from '@/components/dashboard/HeroBanner.vue'
import ProfileCard from '@/components/dashboard/ProfileCard.vue'
import KanbanBoard from '@/components/dashboard/KanbanBoard.vue'
import FolderManagement from '@/components/dashboard/FolderManagement.vue'
import PageShell from '@/components/ui/PageShell.vue'
import MetricTile from '@/components/ui/MetricTile.vue'
import PageSection from '@/components/ui/PageSection.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import LoadingSkeleton from '@/components/ui/LoadingSkeleton.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import ListCard from '@/components/ui/ListCard.vue'
import TagList from '@/components/ui/TagList.vue'

const router = useRouter()
const authStore = useAuthStore()
const { t, locale } = useI18n()
const recentCompetitions = ref<any[]>([])
const recommendedCompetitions = ref<any[]>([])
const loading = ref(false)
const recommendedLoading = ref(false)

const calendarValue = ref(new Date())

const isTeacher = computed(() => authStore.user?.roles?.includes('ROLE_TEACHER'))
const canCreateCompetition = computed(() => {
    const roles = authStore.user?.roles || []
    return roles.includes('ROLE_ADMIN') || roles.includes('ROLE_DEPT_ADMIN')
})

const fetchRecent = async () => {
    loading.value = true
    try {
        const res: any = await getCompetitions({ page: 0, size: 4 }) // Fetch top 4
        recentCompetitions.value = res.content
    } catch (e) {
        console.error(e)
    } finally {
        loading.value = false
    }
}

const fetchRecommended = async () => {
    if (!isTeacher.value) return
    recommendedLoading.value = true
    try {
        const res: any = await getMatchingCompetitionsForMe()
        recommendedCompetitions.value = res.slice(0, 4) // Show top 4 recommended
    } catch (e) {
        console.error(e)
    } finally {
        recommendedLoading.value = false
    }
}

onMounted(() => {
    fetchRecent()
    fetchRecommended()
})

const navigateTo = (path: string) => router.push(path)
</script>

<template>
  <PageShell
    :title="t('nav.home')"
    :subtitle="t('home.welcomeMessage')"
    max-width="1320px"
  >
  <template #eyebrow>{{ t('nav.dashboard') }}</template>
  <div class="grid grid-cols-1 xl:grid-cols-3 gap-6">
    <!-- Main Content Area -->
    <div class="xl:col-span-2 space-y-6">
        <!-- Hero Banner -->
        <HeroBanner>
            <template v-if="canCreateCompetition" #actions>
                <el-button type="primary" size="large" :icon="Plus" class="!bg-white !text-primary-600 !border-white hover:!bg-primary-50 !rounded-full !px-6 !font-bold shadow-lg" @click="navigateTo('/competition/create')">
                    {{ t('home.newCompetition') }}
                </el-button>
            </template>
        </HeroBanner>

        <div class="grid grid-cols-1 md:grid-cols-3 gap-6">
            <MetricTile :label="t('home.activeCompetitions')" :value="recentCompetitions.length" :helper="t('common.updateRecently')" :icon="Trophy" tone="primary" />
            <MetricTile :label="t('home.pendingReviews')" :value="isTeacher ? recommendedCompetitions.length : 0" :helper="t('expert.stats.pendingReview')" :icon="Clock" tone="warning" />
            <MetricTile :label="t('home.totalParticipants')" :value="recentCompetitions.length + recommendedCompetitions.length" :helper="t('common.viewAll')" :icon="DataLine" tone="success" />
        </div>

        <!-- Kanban Board -->
        <div class="ui-panel">
          <div class="ui-panel__body">
            <KanbanBoard />
          </div>
        </div>

        <!-- Recommended Competitions (for Teachers) -->
        <PageSection v-if="isTeacher && recommendedCompetitions.length > 0" :title="t('home.recommendedForYou')" :description="t('home.matchScoreDesc')" :surface="false">
            <div v-if="recommendedLoading">
              <LoadingSkeleton :rows="1" :columns="2" card-height="240px" />
            </div>
            <div v-else class="grid grid-cols-1 md:grid-cols-2 gap-4">
                <ListCard
                    v-for="comp in recommendedCompetitions" 
                    :key="comp.id"
                >
                <div 
                    class="transition-all duration-300 cursor-pointer group flex flex-col h-full relative"
                    @click="router.push(`/competition/${comp.id}`)"
                >
                    <!-- Match Score Badge -->
                    <div v-if="comp.matchScore > 0" class="absolute top-3 left-3 z-10">
                        <el-tooltip :content="t('home.matchScoreDesc')" placement="top">
                            <span class="inline-flex items-center gap-1 px-2.5 py-1 bg-gradient-to-r from-primary-500 to-purple-500 text-white text-[10px] font-bold rounded-full shadow-sm">
                                {{ getMatchPercent(comp.matchScore) }}% ✦ {{ t('home.smartRecommend') }}
                            </span>
                        </el-tooltip>
                    </div>

                    <!-- Cover Image Placeholder -->
                    <div class="h-32 bg-neutral-50 dark:bg-neutral-700/50 rounded-t-2xl relative overflow-hidden group-hover:bg-primary-50 dark:group-hover:bg-primary-900/30 transition-colors">
                        <div class="absolute inset-0 flex items-center justify-center text-neutral-300 dark:text-neutral-600 group-hover:text-primary-300 dark:group-hover:text-primary-500 transition-colors">
                             <el-icon :size="48"><Trophy /></el-icon>
                        </div>
                        <!-- Status Badge -->
                        <StatusBadge class="absolute top-3 right-3" :label="t(`competition.status.${comp.status}`)" :status="comp.status" />
                    </div>

                    <div class="p-5 flex-1 flex flex-col">
                        <h3 class="font-bold text-neutral-800 dark:text-neutral-100 mb-1.5 truncate group-hover:text-primary-600 dark:group-hover:text-primary-400 transition-colors text-base">{{ comp.title }}</h3>
                        <p class="text-xs text-neutral-500 dark:text-neutral-400 mb-3">{{ comp.hostUnit }}</p>
                        
                        <TagList class="mb-3" :items="getCompetitionTagLabels(comp)" :limit="2" tone="primary" />

                        <p class="text-xs text-neutral-500 dark:text-neutral-400 line-clamp-2 mb-4 flex-1 leading-relaxed">
                            {{ comp.description }}
                        </p>

                        <div class="pt-3 border-t border-neutral-100 dark:border-neutral-700 flex justify-between items-center text-[10px] font-semibold text-neutral-400 dark:text-neutral-500 uppercase tracking-wider">
                            <span>{{ t('common.updateRecently') }}</span>
                        </div>
                    </div>
                </div></ListCard>
            </div>
        </PageSection>

        <!-- Recent Competitions -->
        <PageSection :title="t('home.recentCompetitions')" :surface="false">
            <template #toolbar>
              <el-button link class="text-primary-600 dark:text-primary-400 font-semibold" @click="navigateTo('/')">{{ t('common.viewAll') }}</el-button>
            </template>
            <div v-if="loading">
              <LoadingSkeleton :rows="1" :columns="2" card-height="240px" />
            </div>
            <div v-else-if="!recentCompetitions.length">
              <EmptyState :title="t('common.noData')" :description="t('home.recentCompetitions')" :icon="Trophy" />
            </div>
            <div v-else class="grid grid-cols-1 md:grid-cols-2 gap-4">
                <ListCard 
                    v-for="comp in recentCompetitions" 
                    :key="comp.id"
                >
                <div 
                    class="transition-all duration-300 cursor-pointer group flex flex-col h-full"
                    @click="router.push(`/competition/${comp.id}`)"
                >
                    <!-- Cover Image Placeholder -->
                    <div class="h-32 bg-neutral-50 dark:bg-neutral-700/50 rounded-t-2xl relative overflow-hidden group-hover:bg-primary-50 dark:group-hover:bg-primary-900/30 transition-colors">
                        <div class="absolute inset-0 flex items-center justify-center text-neutral-300 dark:text-neutral-600 group-hover:text-primary-300 dark:group-hover:text-primary-500 transition-colors">
                             <el-icon :size="48"><Trophy /></el-icon>
                        </div>
                        <StatusBadge class="absolute top-3 right-3" :label="t(`competition.status.${comp.status}`)" :status="comp.status" />
                    </div>

                    <div class="p-5 flex-1 flex flex-col">
                        <h3 class="font-bold text-neutral-800 dark:text-neutral-100 mb-1.5 truncate group-hover:text-primary-600 dark:group-hover:text-primary-400 transition-colors text-base">{{ comp.title }}</h3>
                        <p class="text-xs text-neutral-500 dark:text-neutral-400 mb-3">{{ comp.hostUnit }}</p>
                        
                        <div class="flex flex-wrap gap-2 mb-3">
                            <span class="px-2 py-0.5 bg-primary-50 dark:bg-primary-900/30 text-primary-700 dark:text-primary-400 text-[10px] font-bold rounded border border-primary-100 dark:border-primary-800">{{ getLevelLabel(comp.level, t) }}</span>
                            <span class="px-2 py-0.5 bg-neutral-100 dark:bg-neutral-700 text-neutral-600 dark:text-neutral-300 text-[10px] font-bold rounded border border-neutral-200 dark:border-neutral-600">{{ getTypeLabel(comp.type, t) }}</span>
                            <template v-if="comp.tags && comp.tags.length > 0">
                                <span v-for="tag in comp.tags.slice(0, 2)" :key="tag" class="px-2 py-0.5 bg-gray-50 dark:bg-neutral-700 text-gray-500 dark:text-neutral-400 text-[10px] font-bold rounded border border-gray-100 dark:border-neutral-600">
                                    #{{ formatTag(tag, locale) }}
                                </span>
                            </template>
                        </div>

                        <p class="text-xs text-neutral-500 dark:text-neutral-400 line-clamp-2 mb-4 flex-1 leading-relaxed">
                            {{ comp.description }}
                        </p>

                        <div class="pt-3 border-t border-neutral-100 dark:border-neutral-700 flex justify-between items-center text-[10px] font-semibold text-neutral-400 dark:text-neutral-500 uppercase tracking-wider">
                            <span>{{ t('common.updateRecently') }}</span>
                        </div>
                    </div>
                </div></ListCard>
            </div>
        </PageSection>
    </div>

    <!-- Right Side Panel -->
    <div class="space-y-6">
        <ProfileCard />

        <!-- Calendar Component -->
        <div class="ui-panel">
          <div class="ui-panel__body">
            <h3 class="text-base font-bold text-[var(--ui-text)] mb-4 flex items-center gap-2">
                <el-icon class="text-primary-500" :size="18"><Clock /></el-icon>
                {{ t('dashboard.projectCalendar', '项目时间日历') }}
            </h3>
            <div class="dashboard-calendar-wrapper">
                <el-calendar v-model="calendarValue" />
            </div>
          </div>
        </div>

        <FolderManagement />
    </div>
  </div>
  </PageShell>
</template>

<style scoped>
/* Compact Calendar Styling for Dashboard */
.dashboard-calendar-wrapper :deep(.el-calendar) {
    --el-calendar-cell-width: 32px;
    background-color: transparent;
}
.dashboard-calendar-wrapper :deep(.el-calendar__header) {
    padding: 0 0 12px 0;
    border-bottom: none;
}
.dashboard-calendar-wrapper :deep(.el-calendar__title) {
    font-size: 14px;
    font-weight: 700;
    color: var(--ui-text);
}
.dashboard-calendar-wrapper :deep(.el-button-group > .el-button) {
    padding: 4px 8px;
    height: 24px;
    font-size: 12px;
}
.dashboard-calendar-wrapper :deep(.el-calendar__body) {
    padding: 0;
}
.dashboard-calendar-wrapper :deep(.el-calendar-table th) {
    padding: 4px 0;
    font-size: 10px;
    color: var(--ui-text-soft);
    font-weight: 600;
    text-transform: uppercase;
}
.dashboard-calendar-wrapper :deep(.el-calendar-table td) {
    border: none;
}
.dashboard-calendar-wrapper :deep(.el-calendar-table .el-calendar-day) {
    height: 36px;
    padding: 0;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 12px;
    border-radius: 8px;
    margin: 2px;
    transition: all 0.2s;
}
.dashboard-calendar-wrapper :deep(.el-calendar-table .el-calendar-day:hover) {
    background-color: rgba(99, 102, 241, 0.1);
}
.dashboard-calendar-wrapper :deep(.el-calendar-table td.is-selected .el-calendar-day) {
    background-color: var(--ui-primary);
    color: white;
    font-weight: bold;
    box-shadow: 0 10px 24px rgba(99, 102, 241, 0.24);
}
.dashboard-calendar-wrapper :deep(.el-calendar-table td.is-today .el-calendar-day) {
    color: var(--ui-primary);
    font-weight: bold;
}
.dashboard-calendar-wrapper :deep(.el-calendar-table td.is-selected.is-today .el-calendar-day) {
    color: white;
}
</style>

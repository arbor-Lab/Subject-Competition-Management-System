<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { getMatchingCompetitions } from '@/api/expert'
import { robotOneClickReview } from '@/api/review'
import { useAuthStore } from '@/stores/auth'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Calendar, Check, Clock, Star, Cpu, Refresh } from '@element-plus/icons-vue'
import { getMatchPercent, normalizeMatchScore } from '@/utils/match'
import { getCompetitionTagLabels } from '@/utils/tagProfile'
import PageShell from '@/components/ui/PageShell.vue'
import MetricTile from '@/components/ui/MetricTile.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import TagList from '@/components/ui/TagList.vue'

const { t } = useI18n()
const router = useRouter()
const authStore = useAuthStore()
const loading = ref(false)
const competitions = ref<any[]>([])

const isRobot = authStore.user?.uid === '9999999999'

const handleRobotAutoScore = async (id: number) => {
  try {
    await ElMessageBox.confirm(
      t('expert.autoScoreConfirm'),
      t('common.confirm'),
      {
        confirmButtonText: t('common.confirm'),
        cancelButtonText: t('common.cancel'),
        type: 'warning',
        icon: Cpu
      }
    )
    loading.value = true
    await robotOneClickReview(id)
    ElMessage.success(t('expert.autoScoreSuccess'))
    fetchCompetitions()
  } catch (e) {
    // cancelled
  } finally {
    loading.value = false
  }
}

const stats = ref({
  totalReviewed: 0,
  pendingReview: 0,
  avgScore: 0
})

const fetchCompetitions = async () => {
  loading.value = true
  try {
    const res = await getMatchingCompetitions()
    competitions.value = res as unknown as any[]
    
    // Filter competitions that are in REVIEWING status for the "My Tasks" section
    // For now, we show all matching competitions but highlight the ones in REVIEWING status
  } catch (error: any) {
    ElMessage.error(error.message || t('common.failed'))
  } finally {
    loading.value = false
  }
}

const goToReview = (id: number) => {
  router.push(`/competition/${id}/review`)
}

const getStatusType = (status: string) => {
  const map: Record<string, string> = {
    'REVIEWING': 'warning',
    'ONGOING': 'primary',
    'RESULT_ANNOUNCED': 'success',
    'ENDED': 'info'
  }
  return map[status] || 'info'
}

onMounted(() => {
  fetchCompetitions()
})
</script>

<template>
  <PageShell
    :title="t('expert.reviewCenter')"
    :subtitle="t('expert.reviewSubtitle')"
    max-width="1320px"
    data-testid="expert-review-page"
  >
    <template #eyebrow>{{ t('nav.expertReviewCenter') }}</template>
    <template #actions>
      <el-button type="primary" data-testid="expert-refresh-button" :icon="Refresh" @click="fetchCompetitions">
        {{ t('common.refresh') }}
      </el-button>
    </template>

    <!-- Stats Cards -->
    <div class="grid grid-cols-1 md:grid-cols-3 gap-4 mb-8">
      <MetricTile :label="t('expert.stats.totalReviewed')" :value="stats.totalReviewed" :icon="Check" tone="success" />
      <MetricTile :label="t('expert.stats.pendingReview')" :value="stats.pendingReview" :icon="Clock" tone="warning" />
      <MetricTile :label="t('expert.stats.avgScore')" :value="stats.avgScore.toFixed(1)" :icon="Star" tone="primary" />
    </div>

    <!-- My Tasks Section -->
    <el-card class="mb-8">
      <template #header>
        <div class="flex items-center">
          <el-icon class="mr-2"><Calendar /></el-icon>
          <span>{{ t('expert.myCompetitions') }}</span>
        </div>
      </template>

      <div class="ui-table-scroll">
      <el-table v-loading="loading" data-testid="expert-review-table" :data="competitions.filter(c => c.status === 'REVIEWING')" style="width: 100%">
        <el-table-column :label="t('competition.title')" prop="title" min-width="200" show-overflow-tooltip />
        <el-table-column :label="t('competition.statusLabel')" width="120">
          <template #default="{ row }">
            <StatusBadge :label="t('competition.status.' + row.status)" :tone="row.status === 'REVIEWING' ? 'warning' : (row.status === 'RESULT_ANNOUNCED' ? 'success' : 'primary')" />
          </template>
        </el-table-column>
        <el-table-column :label="t('competition.type')" width="120">
          <template #default="{ row }">
            <el-tag size="small">{{ t('competition.types.' + row.type) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="!isRobot" :label="t('expert.matchScore')" width="120">
          <template #default="{ row }">
            <el-rate :model-value="normalizeMatchScore(row.matchScore)" disabled :max="1" />
            <span class="text-xs text-[var(--ui-text-soft)]">{{ getMatchPercent(row.matchScore) }}%</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('competition.reviewTime')" width="320">
          <template #default="{ row }">
            <div class="text-xs">
              {{ new Date(row.reviewStartTime).toLocaleString() }} - 
              {{ new Date(row.reviewEndTime).toLocaleString() }}
            </div>
          </template>
        </el-table-column>
        <el-table-column fixed="right" :label="t('common.actions')" width="210">
          <template #default="{ row }">
            <div class="flex items-center gap-2 whitespace-nowrap">
              <el-button type="primary" size="small" @click="goToReview(row.id)">
                {{ t('expert.goToReview') }}
              </el-button>
              <el-button 
                v-if="isRobot && row.status === 'REVIEWING'" 
                type="danger" 
                size="small" 
                :icon="Cpu"
                @click="handleRobotAutoScore(row.id)"
              >
                {{ t('expert.autoScore') }}
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
      </div>

      <EmptyState
        v-if="!loading && competitions.filter(c => c.status === 'REVIEWING').length === 0"
        data-testid="expert-review-empty"
        :title="t('expert.noCompetitions')"
        :description="t('expert.myCompetitions')"
        :icon="Calendar"
        class="m-6"
      />
    </el-card>

    <!-- Recommended Competitions Section -->
    <el-card v-if="!isRobot">
      <template #header>
        <div class="flex items-center">
          <el-icon class="mr-2"><Star /></el-icon>
          <span>{{ t('expert.matchingCompetitions') }}</span>
        </div>
      </template>

      <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
        <el-card v-for="comp in (isRobot ? [] : competitions.filter(c => c.status !== 'REVIEWING'))" :key="comp.id" shadow="hover" class="comp-card">
          <div class="relative mb-4">
            <el-image :src="comp.coverUrl" class="w-full h-40 object-cover rounded" />
            <el-tag :type="getStatusType(comp.status)" class="absolute top-2 right-2">
              {{ t(`competition.status.${comp.status}`) }}
            </el-tag>
          </div>
          <h3 class="font-bold mb-2 truncate">{{ comp.title }}</h3>
          <TagList v-if="getCompetitionTagLabels(comp).length" class="mb-3" :items="getCompetitionTagLabels(comp)" :limit="3" />
          <p class="text-sm text-[var(--ui-text-soft)] mb-4 line-clamp-2">{{ comp.description }}</p>
          
          <div class="flex justify-between items-center mt-auto">
            <div class="text-xs text-primary-600 dark:text-primary-400">
              <el-tooltip :content="comp.matchReason">
                <span>{{ t('expert.matchScore') }}: {{ getMatchPercent(comp.matchScore) }}%</span>
              </el-tooltip>
            </div>
            <el-button type="text" @click="router.push(`/competition/${comp.id}`)">
              {{ t('common.details') }}
            </el-button>
          </div>
        </el-card>
      </div>
    </el-card>
  </PageShell>
</template>

<style scoped>
.comp-card {
  display: flex;
  flex-direction: column;
}
.line-clamp-2 {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
</style>

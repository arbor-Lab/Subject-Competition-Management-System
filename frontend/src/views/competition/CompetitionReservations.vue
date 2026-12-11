<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { BellFilled, Calendar, Trophy, ArrowLeft } from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'
import { cancelReservation, getMyReservedCompetitions } from '@/api/competition'
import { formatTag } from '@/utils/tagUtils'
import PageShell from '@/components/ui/PageShell.vue'
import PageSection from '@/components/ui/PageSection.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LoadingSkeleton from '@/components/ui/LoadingSkeleton.vue'
import ListCard from '@/components/ui/ListCard.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'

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
}

const router = useRouter()
const { t, locale } = useI18n()

const loading = ref(false)
const reservations = ref<Competition[]>([])

const fetchReservations = async () => {
  loading.value = true
  try {
    const response: any = await getMyReservedCompetitions()
    reservations.value = response || []
  } catch (error) {
    console.error('Failed to fetch reserved competitions', error)
  } finally {
    loading.value = false
  }
}

const handleCancelReservation = async (competition: Competition, event: Event) => {
  event.stopPropagation()
  try {
    await ElMessageBox.confirm(
      t('competition.reserveCancelConfirm'),
      t('common.confirm'),
      { confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel'), type: 'warning' }
    )
    await cancelReservation(competition.id)
    reservations.value = reservations.value.filter((item) => item.id !== competition.id)
    ElMessage.success(t('competition.reserveCancel'))
  } catch (error) {
    if (error !== 'cancel') {
      console.error('Failed to cancel reservation', error)
    }
  }
}

const goToDetail = (id: number) => {
  router.push(`/competition/${id}`)
}

const goBack = () => {
  if (window.history.length > 1) {
    router.back()
    return
  }
  router.push('/')
}

const getCompetitionTimeInfo = (comp: Competition) => {
  switch (comp.status) {
    case 'PUBLISHED':
      return { label: t('competition.regStartTime'), value: comp.regStartTime }
    case 'REGISTRATION':
      return { label: t('competition.regEndTime'), value: comp.regEndTime }
    case 'PREPARING':
    case 'ONGOING':
      return { label: t('competition.compEndTime'), value: comp.compEndTime }
    case 'REVIEWING':
      return { label: t('competition.reviewEndTime'), value: comp.reviewEndTime }
    default:
      return { label: t('competition.conclusionTime'), value: comp.conclusionTime || comp.reviewEndTime }
  }
}

onMounted(fetchReservations)
</script>

<template>
  <PageShell
    :title="t('competition.myReservations')"
    :subtitle="t('competition.myReservationsSubtitle')"
    max-width="1320px"
  >
    <template #actions>
      <el-button :icon="ArrowLeft" @click="goBack">
        {{ t('common.back') }}
      </el-button>
      <el-button :icon="Calendar" @click="router.push('/competition/calendar')">
        {{ t('competition.calendarView') }}
      </el-button>
    </template>

    <PageSection>
      <template v-if="loading">
        <LoadingSkeleton :rows="2" :columns="4" card-height="260px" />
      </template>

      <EmptyState
        v-else-if="reservations.length === 0"
        :title="t('competition.noReservations')"
        :description="t('competition.noReservationsDesc')"
        :icon="BellFilled"
      />

      <div v-else class="reservation-grid grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-4">
        <ListCard v-for="comp in reservations" :key="comp.id">
          <div class="group flex h-full flex-col cursor-pointer p-5" @click="goToDetail(comp.id)">
            <div class="mb-3 flex items-start justify-between gap-3">
              <StatusBadge
                :status="comp.status"
                :label="t(`competition.status.${comp.status}`)"
              />
              <StatusBadge :label="t('competition.reserved')" tone="warning" variant="solid" :dot="false" />
            </div>
            <h3 class="text-base font-bold text-neutral-800 dark:text-neutral-100 leading-snug line-clamp-2 mb-2 group-hover:text-primary-600 dark:group-hover:text-primary-300 transition-colors">
              {{ comp.title }}
            </h3>
            <div class="flex items-center gap-2 text-xs text-neutral-500 dark:text-neutral-400 mb-3">
              <el-icon><Trophy /></el-icon>
              <span class="truncate">{{ comp.hostUnit }}</span>
            </div>
            <div class="flex flex-wrap gap-2 mb-3">
              <template v-if="comp.tags && comp.tags.length > 0">
                <span
                  v-for="tag in comp.tags.slice(0, 3)"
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
            <div class="pt-4 border-t border-neutral-100 dark:border-neutral-700 flex items-center justify-between gap-3 text-xs text-neutral-500 dark:text-neutral-400">
              <div class="min-w-0">
                <div class="font-medium text-neutral-700 dark:text-neutral-200">{{ getCompetitionTimeInfo(comp).label }}</div>
                <div>{{ new Date(getCompetitionTimeInfo(comp).value).toLocaleDateString() }}</div>
              </div>
              <el-button
                type="warning"
                plain
                size="small"
                :icon="BellFilled"
                class="!h-9"
                @click="handleCancelReservation(comp, $event)"
              >
                {{ t('competition.reserveCancelAction') }}
              </el-button>
            </div>
          </div>
        </ListCard>
      </div>
    </PageSection>
  </PageShell>
</template>

<style scoped>
.reservation-grid {
  padding: 6px 4px 2px;
}
</style>

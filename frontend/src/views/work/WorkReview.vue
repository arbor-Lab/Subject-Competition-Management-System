<script setup lang="ts">
import { ref, onMounted, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getWorksByCompetition } from '@/api/work'
import { getCompetitionById } from '@/api/competition'
import { getTemplate, submitReview, type ReviewTemplate } from '@/api/review'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { 
  Download, 
  Document, 
  Warning, 
  ArrowLeft, 
  Search, 
  Refresh, 
  Clock, 
  Check,
  User,
  ChatLineRound
} from '@element-plus/icons-vue'
import { getCompetitionTagLabels, getSuggestedCapabilityLabels } from '@/utils/tagProfile'
import PageShell from '@/components/ui/PageShell.vue'
import MetricTile from '@/components/ui/MetricTile.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import TagList from '@/components/ui/TagList.vue'

const route = useRoute()
const router = useRouter()
const { t } = useI18n()
const competitionId = computed(() => Number(route.params.id))

const competition = ref<any>(null)
const works = ref<any[]>([])
const loading = ref(false)
const gradeDialogVisible = ref(false)
const currentWork = ref<any>(null)
const reviewTemplate = ref<ReviewTemplate | null>(null)

// File preview
const isImage = (url: string) => {
    if (!url) return false
    const ext = url.split('.').pop()?.toLowerCase()
    return ['jpg', 'jpeg', 'png', 'gif', 'webp'].includes(ext || '')
}

const isPdf = (url: string) => {
    if (!url) return false
    return url.toLowerCase().endsWith('.pdf')
}

// Search and Filter
const searchKeyword = ref('')
const filteredWorks = computed(() => {
    if (!searchKeyword.value) return works.value
    const kw = searchKeyword.value.toLowerCase()
    return works.value.filter(w => 
        w.title.toLowerCase().includes(kw) || 
        w.teamName.toLowerCase().includes(kw)
    )
})

// Dynamic form for scores and values
const scores = ref<Record<string, number>>({})
const values = ref<Record<string, string>>({})
const comment = ref('')
const gradeLoading = ref(false)

const totalScore = computed(() => {
    let result = 0
    if (reviewTemplate.value && reviewTemplate.value.criteria) {
        let weightedSum = 0
        let simpleSum = 0
        let hasWeights = false

        reviewTemplate.value.criteria.forEach(c => {
            if (!c.type || c.type === 'SCORE') {
                const score = Number(scores.value[c.key]) || 0
                if (c.weight !== undefined && c.weight !== null && c.weight > 0) {
                    hasWeights = true
                    let weight = c.weight
                    if (weight > 1.0) weight = weight / 100.0
                    weightedSum += score * weight
                }
                simpleSum += score
            }
        })

        result = hasWeights ? weightedSum : simpleSum
    } else if (competition.value?.scoringParams && competition.value.scoringParams.length > 0) {
        let weightedSum = 0
        competition.value.scoringParams.forEach((p: any) => {
            const score = Number(scores.value[p.name]) || 0
            let weight = p.weight || 0
            if (weight > 1.0) weight = weight / 100.0
            weightedSum += score * weight
        })
        result = weightedSum
    } else {
        // Default fallback: sum of all numerical values in scores
        result = Object.values(scores.value).reduce((acc, s) => acc + (typeof s === 'number' ? s : 0), 0)
    }
    
    return Math.min(Number(result.toFixed(1)), 100)
})

const fetchData = async () => {
  if (!competitionId.value || competitionId.value <= 0) return
  loading.value = true
  try {
    const [compRes, worksRes, tplRes] = await Promise.all([
      getCompetitionById(competitionId.value),
      getWorksByCompetition(competitionId.value),
      getTemplate(competitionId.value).catch(() => null)
    ])
    competition.value = compRes
    works.value = worksRes as any
    reviewTemplate.value = tplRes
  } catch (error: any) {
    console.error('Failed to fetch work review data:', error)
    ElMessage.error(error.message || t('review.loadFailed'))
  } finally {
    loading.value = false
  }
}

watch(() => competitionId.value, (newId) => {
    if (newId > 0) {
        fetchData()
    }
})

const openGradeDialog = (work: any) => {
  currentWork.value = work
  comment.value = work.feedback || ''
  
  // Reset scores and values
  scores.value = {}
  values.value = {}
  if (reviewTemplate.value && reviewTemplate.value.criteria) {
      reviewTemplate.value.criteria.forEach(c => {
          if (!c.type || c.type === 'SCORE') {
              scores.value[c.key] = 0
          } else {
              values.value[c.key] = ''
          }
      })
  } else if (competition.value?.scoringParams) {
      competition.value.scoringParams.forEach((p: any) => {
          scores.value[p.name] = 0
      })
  } else {
      // Default fallback if no template or params
      scores.value['default'] = work.score || 0
  }
  
  gradeDialogVisible.value = true
}

const handleGrade = async () => {
  if (!currentWork.value) return

  try {
    await ElMessageBox.confirm(
      t('review.submitConfirmDesc') || '提交后将无法修改评分，且该分数将与其他专家的评分取平均值作为最终得分。确定要提交吗？',
      t('review.submitConfirmTitle') || '提交评审确认',
      {
        confirmButtonText: t('common.confirm'),
        cancelButtonText: t('common.cancel'),
        type: 'warning',
        icon: Warning
      }
    )
    
    gradeLoading.value = true
    await submitReview({
        workId: currentWork.value.id,
        comment: comment.value,
        scores: scores.value,
        values: values.value
    })
    ElMessage.success(t('review.gradedSuccess'))
    gradeDialogVisible.value = false
    await fetchData() // Reload data to sync average scores
  } catch (error: any) {
    if (error !== 'cancel') {
        console.error('Submission failed:', error)
        const msg = error.response?.data?.message || error.message || t('common.status.failed')
        ElMessage({
            message: msg,
            type: 'error',
            duration: 5000,
            showClose: true
        })
    }
  } finally {
    gradeLoading.value = false
  }
}

onMounted(() => {
  fetchData()
})
</script>

<template>
  <PageShell
    v-if="competition"
    :title="t('review.title', { title: competition.title })"
    :subtitle="t('review.pageSubtitle')"
    max-width="1320px"
    v-loading="loading"
  >
      <template #eyebrow>{{ t('nav.expertReviewCenter') }}</template>
      <template #actions>
        <div class="flex items-center gap-3 w-full md:w-auto">
          <el-input
            v-model="searchKeyword"
            :placeholder="t('common.search')"
            class="!w-full md:!w-64"
            clearable
          >
            <template #prefix>
              <el-icon><Search /></el-icon>
            </template>
          </el-input>
          <el-button @click="fetchData" :icon="Refresh">{{ t('common.refresh') }}</el-button>
        </div>
      </template>
      <!-- Header -->
      <div class="flex flex-col md:flex-row justify-between items-start md:items-center mb-2 gap-4">
        <div>
          <div class="flex items-center gap-2 text-primary-600 mb-1 cursor-pointer hover:opacity-80 transition-opacity" @click="router.back()">
            <el-icon><ArrowLeft /></el-icon>
            <span class="text-sm font-medium">{{ t('common.back') }}</span>
          </div>
          <p class="text-sm text-[var(--ui-text-soft)]">{{ t('review.gradeWork') }}</p>
        </div>
      </div>

      <div v-if="getCompetitionTagLabels(competition).length || getSuggestedCapabilityLabels(competition).length" class="mb-6 rounded-2xl border border-[var(--ui-border)] bg-[var(--ui-surface-soft)] p-4">
        <div class="flex flex-col gap-3 lg:flex-row lg:items-start lg:justify-between">
          <div class="space-y-2">
            <div v-if="getCompetitionTagLabels(competition).length" class="flex flex-wrap items-center gap-2">
              <span class="text-xs font-bold uppercase tracking-[0.18em] text-[var(--ui-text-soft)]">{{ t('competition.expertTags') }}</span>
              <TagList :items="getCompetitionTagLabels(competition)" />
            </div>
            <div v-if="getSuggestedCapabilityLabels(competition).length" class="flex flex-wrap items-center gap-2">
              <span class="text-xs font-bold uppercase tracking-[0.18em] text-[var(--ui-text-soft)]">{{ t('profile.skillTags') }}</span>
              <TagList :items="getSuggestedCapabilityLabels(competition)" :limit="6" tone="primary" />
            </div>
          </div>
          <p class="max-w-xl text-sm leading-6 text-[var(--ui-text-soft)]">
            {{ competition.description }}
          </p>
        </div>
      </div>

      <!-- Stats Summary -->
      <div class="grid grid-cols-1 sm:grid-cols-3 gap-6 mb-8">
        <MetricTile :label="t('stats.totalWorks')" :value="works.length" :icon="Document" tone="primary" />
        <MetricTile :label="t('expert.stats.pendingReview')" :value="works.filter(w => !w.isReviewedByMe).length" :icon="Clock" tone="warning" />
        <MetricTile :label="t('expert.stats.totalReviewed')" :value="works.filter(w => w.isReviewedByMe).length" :icon="Check" tone="success" />
      </div>

      <!-- Main Table -->
      <el-card shadow="never" class="!border-none !rounded-xl overflow-hidden">
        <div class="ui-table-scroll">
        <el-table 
          :data="filteredWorks" 
          stripe 
          style="width: 100%"
          :header-cell-style="{ background: 'var(--el-table-header-bg-color)', color: 'var(--el-table-header-text-color)', fontWeight: '600' }"
        >
          <el-table-column prop="title" :label="t('review.workTitle')" min-width="250">
            <template #default="{ row }">
              <div class="font-medium text-[var(--ui-text)]">{{ row.title }}</div>
              <div class="text-xs text-[var(--ui-text-soft)] mt-0.5 line-clamp-1">{{ row.description }}</div>
            </template>
          </el-table-column>
          
          <el-table-column :label="t('review.team')" min-width="180">
              <template #default="{ row }">
                  <div class="flex items-center gap-2">
                    <div class="w-8 h-8 rounded-lg bg-[var(--ui-surface-soft)] border border-[var(--ui-border)] flex items-center justify-center text-[var(--ui-text-soft)] font-bold text-xs">
                      {{ row.teamName.charAt(0) }}
                    </div>
                    <span>{{ row.teamName }}</span>
                  </div>
              </template>
          </el-table-column>

          <el-table-column prop="status" :label="t('common.statusLabel')" width="120" align="center">
              <template #default="{ row }">
                  <StatusBadge
                    :label="row.isReviewedByMe ? t('review.status.REVIEWED') : t('review.status.PENDING')"
                    :tone="row.isReviewedByMe ? 'success' : 'warning'"
                  />
              </template>
          </el-table-column>

          <el-table-column prop="score" :label="t('review.score')" width="120" align="center">
              <template #default="{ row }">
                  <div class="flex flex-col items-center">
                    <span v-if="row.score !== null" class="font-bold text-lg text-blue-600 dark:text-blue-400 tabular-nums">{{ row.score }}</span>
                    <span v-else class="text-[var(--ui-text-soft)]/60">-</span>
                  </div>
              </template>
          </el-table-column>

          <el-table-column :label="t('review.file')" width="120" align="center">
               <template #default="{ row }">
                  <el-link 
                    :href="row.fileUrl" 
                    target="_blank" 
                    type="primary"
                    :underline="false"
                    class="!text-xs font-medium"
                  >
                    {{ t('review.viewFile') }}
                  </el-link>
              </template>
          </el-table-column>

          <el-table-column :label="t('common.actions')" width="150" align="center" fixed="right">
            <template #default="{ row }">
              <el-button 
                  :type="row.isReviewedByMe ? 'info' : 'primary'" 
                  size="small" 
                  @click="openGradeDialog(row)"
                  :disabled="row.isReviewedByMe"
                  round
                  class="!px-4"
              >
                  {{ row.isReviewedByMe ? t('review.status.REVIEWED') : t('review.grade') }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
        </div>
        <EmptyState
          v-if="!filteredWorks.length && !loading"
          :title="t('common.noData')"
          :description="t('common.search')"
          :icon="Search"
          class="m-6"
        />
      </el-card>
  </PageShell>

    <!-- Grade Dialog -->
    <el-dialog 
      v-model="gradeDialogVisible" 
      :title="t('review.gradeWork')" 
      width="1000px"
      class="!rounded-2xl overflow-hidden"
      destroy-on-close
    >
      <div class="grid grid-cols-1 lg:grid-cols-12 gap-8 -mt-4">
        <!-- Left: Work Content (7 columns) -->
        <div class="lg:col-span-7 space-y-6 max-h-[70vh] overflow-y-auto pr-2 custom-scrollbar">
            <div v-if="currentWork" class="space-y-6">
                <!-- Title & Desc -->
                <div class="p-6 rounded-2xl border border-[var(--ui-border)] bg-[var(--ui-surface-soft)]">
                    <h4 class="text-xs font-bold text-[var(--ui-text-soft)] uppercase tracking-wider mb-3">{{ t('work.title') }}</h4>
                    <div class="text-xl font-bold text-[var(--ui-text)] mb-4">{{ currentWork.title }}</div>
                    
                    <h4 class="text-xs font-bold text-[var(--ui-text-soft)] uppercase tracking-wider mb-2">{{ t('work.description') }}</h4>
                    <div class="text-sm text-[var(--ui-text-muted)] leading-relaxed whitespace-pre-wrap">{{ currentWork.description }}</div>
                </div>

                <!-- File Preview Section -->
                <div class="space-y-4">
                    <div class="flex items-center justify-between">
                      <h4 class="text-sm font-bold text-[var(--ui-text)] flex items-center gap-2">
                        <el-icon class="text-blue-500"><Document /></el-icon>
                        {{ t('review.file') }}
                      </h4>
                      <el-link type="primary" :href="currentWork.fileUrl" target="_blank" icon="Download" class="!text-xs">
                          {{ t('common.download') }}
                      </el-link>
                    </div>
                    
                    <div class="preview-container border border-[var(--ui-border)] rounded-2xl overflow-hidden bg-[var(--ui-surface-strong)] min-h-[300px] flex items-center justify-center shadow-sm">
                        <el-image 
                            v-if="isImage(currentWork.fileUrl)" 
                            :src="currentWork.fileUrl" 
                            fit="contain"
                            class="w-full h-full"
                            :preview-src-list="[currentWork.fileUrl]"
                        />
                        <iframe 
                            v-else-if="isPdf(currentWork.fileUrl)" 
                            :src="currentWork.fileUrl" 
                            class="w-full h-[500px]"
                            frameborder="0"
                        ></iframe>
                        <div v-else class="text-[var(--ui-text-soft)] flex flex-col items-center p-12 text-center">
                            <div class="p-4 bg-[var(--ui-surface-soft)] rounded-full mb-4 text-[var(--ui-text-soft)]/70">
                              <el-icon size="48"><Document /></el-icon>
                            </div>
                            <span class="text-sm font-medium">{{ t('review.previewNotSupported') }}</span>
                        </div>
                    </div>
                </div>
            </div>
        </div>

        <!-- Right: Scoring Form (5 columns) -->
        <div class="lg:col-span-5 border-t lg:border-t-0 lg:border-l border-[var(--ui-border)] pt-6 lg:pt-0 lg:pl-8">
          <el-form label-position="top" class="h-full flex flex-col">
              <div class="flex-1 overflow-y-auto pr-2 custom-scrollbar max-h-[60vh]">
                <!-- Scoring Criteria -->
                <div v-if="reviewTemplate">
                    <h4 class="mb-6 font-bold text-[var(--ui-text)] flex items-center gap-2">
                      <div class="w-1.5 h-4 bg-primary-500 rounded-full"></div>
                      {{ t('review.scoringCriteria') }}
                    </h4>
                    <el-form-item 
                        v-for="criterion in reviewTemplate.criteria" 
                        :key="criterion.key" 
                        class="!mb-6"
                    >
                        <template #label>
                            <div class="flex flex-col">
                                <div class="flex justify-between items-center w-full">
                                  <span class="font-bold text-[var(--ui-text-muted)]">{{ criterion.label }}</span>
                                  <span v-if="criterion.weight" class="text-xs font-black text-primary-600 dark:text-primary-300 bg-primary-50 dark:bg-primary-900/40 px-2 py-0.5 rounded-md tabular-nums">
                                      {{ criterion.weight > 1 ? criterion.weight : (criterion.weight * 100) }}%
                                  </span>
                                </div>
                                <span v-if="!criterion.type || criterion.type === 'SCORE'" class="text-[10px] text-[var(--ui-text-soft)] uppercase tracking-widest mt-1">
                                    {{ t('review.maxScore', { n: criterion.maxScore }) }}
                                </span>
                            </div>
                        </template>
                        <!-- Score Type -->
                        <el-input-number 
                            v-if="!criterion.type || criterion.type === 'SCORE'" 
                            v-model="scores[criterion.key]" 
                            :min="0" 
                            :max="criterion.maxScore" 
                            :precision="1"
                            class="!w-full"
                        />

                        <!-- Grade Type -->
                        <el-radio-group 
                            v-else-if="criterion.type === 'GRADE'" 
                            v-model="values[criterion.key]"
                            class="!flex flex-wrap gap-2"
                        >
                            <el-radio-button 
                                v-for="opt in criterion.options" 
                                :key="opt" 
                                :label="opt"
                            >
                                {{ opt }}
                            </el-radio-button>
                        </el-radio-group>

                        <!-- Vote Type -->
                        <el-select 
                            v-else-if="criterion.type === 'VOTE'" 
                            v-model="values[criterion.key]"
                            :placeholder="t('review.selectVote')"
                            class="w-full"
                        >
                            <el-option 
                                v-for="opt in criterion.options" 
                                :key="opt" 
                                :label="opt" 
                                :value="opt" 
                            />
                        </el-select>
                    </el-form-item>
                </div>

                <!-- Fallback Scoring (No Template) -->
                <div v-else-if="competition?.scoringParams">
                    <h4 class="mb-6 font-bold text-[var(--ui-text)] flex items-center gap-2">
                      <div class="w-1.5 h-4 bg-primary-500 rounded-full"></div>
                      {{ t('review.scoringCriteria') }}
                    </h4>
                    <el-form-item 
                        v-for="param in competition.scoringParams" 
                        :key="param.name"
                        class="!mb-6"
                    >
                        <template #label>
                            <div class="flex justify-between items-center w-full">
                                <span class="font-bold text-[var(--ui-text-muted)]">{{ param.name }}</span>
                                <span class="text-xs font-black text-primary-600 dark:text-primary-300 bg-primary-50 dark:bg-primary-900/40 px-2 py-0.5 rounded-md tabular-nums">
                                  {{ param.weight > 1 ? param.weight : (param.weight * 100).toFixed(0) }}%
                                </span>
                            </div>
                        </template>
                        <el-input-number 
                            v-model="scores[param.name]" 
                            :min="0" 
                            :max="100" 
                            :precision="1"
                            class="!w-full"
                        />
                    </el-form-item>
                </div>

                <div v-else>
                    <el-alert :title="t('review.noTemplate')" type="info" :closable="false" class="mb-6 !rounded-xl" />
                    <el-form-item :label="t('review.score')" class="!mb-6">
                        <el-input-number v-model="scores['default']" :min="0" :max="100" :precision="1" class="!w-full" />
                    </el-form-item>
                </div>

                <!-- Comment Section -->
                <el-form-item :label="t('review.feedback')" class="!mt-8">
                  <el-input 
                    v-model="comment" 
                    type="textarea" 
                    :rows="5" 
                    :placeholder="t('review.feedbackPlaceholder')" 
                    class="!rounded-xl"
                  />
                </el-form-item>
              </div>

              <!-- Result Footer (Inside Right Column) -->
              <div class="border-t border-[var(--ui-border)] pt-6 mt-6">
                  <div class="flex justify-between items-end mb-6">
                      <div>
                        <div class="text-xs font-bold text-[var(--ui-text-soft)] uppercase tracking-widest mb-1">{{ t('review.totalScore') }}</div>
                        <div class="text-sm text-[var(--ui-text-muted)]">{{ t('review.submitConfirmTitle') }}</div>
                      </div>
                      <div class="text-right">
                        <span class="text-4xl font-black text-blue-600 dark:text-blue-400 tracking-tighter tabular-nums">{{ totalScore }}</span>
                        <span class="text-sm text-[var(--ui-text-soft)] ml-1">/ 100</span>
                      </div>
                  </div>
                  
                  <div class="flex gap-3">
                    <el-button @click="gradeDialogVisible = false" class="flex-1 !h-12 !rounded-xl">{{ t('common.cancel') }}</el-button>
                    <el-button 
                      type="primary" 
                      :loading="gradeLoading" 
                      @click="handleGrade"
                      class="flex-[2] !h-12 !rounded-xl !text-base font-bold shadow-lg shadow-primary-100 dark:shadow-none"
                    >
                      {{ t('common.submit') }}
                    </el-button>
                  </div>
              </div>
          </el-form>
        </div>
      </div>
    </el-dialog>
</template>

<style scoped>
.custom-scrollbar::-webkit-scrollbar {
  width: 4px;
}
.custom-scrollbar::-webkit-scrollbar-track {
  background: transparent;
}
.custom-scrollbar::-webkit-scrollbar-thumb {
  background: rgba(148, 163, 184, 0.38);
  border-radius: 10px;
}
.custom-scrollbar::-webkit-scrollbar-thumb:hover {
  background: rgba(148, 163, 184, 0.52);
}

:deep(.el-table__header) {
  border-radius: 12px 12px 0 0;
}

:deep(.el-input-number .el-input__inner) {
  text-align: left;
}

.line-clamp-1 {
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
</style>

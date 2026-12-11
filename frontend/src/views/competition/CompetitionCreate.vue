<script setup lang="ts">
import { reactive, ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { createCompetition } from '@/api/competition'
import { getTagBootstrap, type DomainWithCapabilities, type TagLite } from '@/api/tags'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { Delete, Plus, QuestionFilled, MagicStick } from '@element-plus/icons-vue'
import PageShell from '@/components/ui/PageShell.vue'
import TagList from '@/components/ui/TagList.vue'

const router = useRouter()
const { t } = useI18n()
const loading = ref(false)

const form = reactive({
  title: '',
  type: '',
  level: '',
  hostUnit: '',
  description: '',
  rules: '',
  coverUrl: '',
  regStartTime: '',
  regEndTime: '',
  compStartTime: '',
  compEndTime: '',
  reviewStartTime: '',
  reviewEndTime: '',
  conclusionTime: '',
  minTeamMembers: 1,
  maxParticipants: 5,
  scoringParams: [] as any[],
  awardParams: [] as any[],
  domainIds: [] as number[]
})

const domains = ref<TagLite[]>([])
const domainMappings = ref<DomainWithCapabilities[]>([])

const suggestedTags = computed(() => {
  if (!form.domainIds.length || !domainMappings.value.length) return []

  const related = new Map<number, TagLite>()
  form.domainIds.forEach(id => {
    const mapping = domainMappings.value.find(item => item.domain.id === id)
    mapping?.capabilities?.forEach(capability => {
      related.set(capability.id, capability)
    })
  })
  return Array.from(related.values())
})

onMounted(() => {
  getTagBootstrap().then(response => {
    domains.value = response.domains || []
    domainMappings.value = response.domainMappings || []
  }).catch(error => {
    console.error('Failed to fetch tag bootstrap', error)
  })
})

const addScoringParam = () => {
  form.scoringParams.push({ name: '', weight: 0 })
}

const removeScoringParam = (index: number) => {
  form.scoringParams.splice(index, 1)
}

const addAwardParam = () => {
  form.awardParams.push({ name: '', count: 1, priority: 1 })
}

const removeAwardParam = (index: number) => {
  form.awardParams.splice(index, 1)
}

const onCompEndTimeChange = (val: string) => {
  if (val && !form.reviewStartTime) {
    form.reviewStartTime = val
  }
}

const rules = {
  title: [{ required: true, message: t('recruitment.fillRequired'), trigger: 'blur' }],
  type: [{ required: true, message: t('recruitment.fillRequired'), trigger: 'change' }],
  level: [{ required: true, message: t('recruitment.fillRequired'), trigger: 'change' }],
  hostUnit: [{ required: true, message: t('recruitment.fillRequired'), trigger: 'blur' }],
  regStartTime: [{ required: true, message: t('recruitment.fillRequired'), trigger: 'change' }],
  regEndTime: [{ required: true, message: t('recruitment.fillRequired'), trigger: 'change' }],
  compStartTime: [{ required: true, message: t('recruitment.fillRequired'), trigger: 'change' }],
  compEndTime: [{ required: true, message: t('recruitment.fillRequired'), trigger: 'change' }],
  reviewStartTime: [{ required: true, message: t('recruitment.fillRequired'), trigger: 'change' }],
  reviewEndTime: [{ required: true, message: t('recruitment.fillRequired'), trigger: 'change' }],
  conclusionTime: [{ required: true, message: t('recruitment.fillRequired'), trigger: 'change' }],
  rules: [{ required: true, message: t('recruitment.fillRequired'), trigger: 'blur' }],
  description: [{ required: true, message: t('recruitment.fillRequired'), trigger: 'blur' }],
  scoringParams: [
    { type: 'array', required: true, message: t('recruitment.fillRequired'), trigger: 'change' },
    {
      validator: (rule: any, value: any, callback: any) => {
        if (value.length === 0) {
          callback(new Error(t('recruitment.fillRequired')))
        } else {
          const invalid = value.some((item: any) => !item.name || item.weight <= 0)
          if (invalid) {
            callback(new Error(t('competition.fillScoringParams')))
          } else {
            const totalWeight = value.reduce((sum: number, item: any) => sum + (item.weight || 0), 0)
            if (Math.abs(totalWeight - 100) > 0.0001) {
              callback(new Error(t('competition.totalWeightError')))
            } else {
              callback()
            }
          }
        }
      },
      trigger: 'change'
    }
  ],
  awardParams: [
    { type: 'array', required: true, message: t('recruitment.fillRequired'), trigger: 'change' },
    {
      validator: (rule: any, value: any, callback: any) => {
        if (value.length === 0) {
          callback(new Error(t('recruitment.fillRequired')))
        } else {
          const invalid = value.some((item: any) => !item.name || item.count <= 0 || item.priority <= 0)
          if (invalid) {
            callback(new Error(t('competition.fillAwardParams')))
          } else {
            callback()
          }
        }
      },
      trigger: 'change'
    }
  ]
}

const formRef = ref()

const handleSubmit = async () => {
  if (!formRef.value) return
  await formRef.value.validate(async (valid: boolean) => {
    if (valid) {
      // Time validation
      const regStart = new Date(form.regStartTime)
      const regEnd = new Date(form.regEndTime)
      const compStart = new Date(form.compStartTime)
      const compEnd = new Date(form.compEndTime)
      const reviewStart = new Date(form.reviewStartTime)
      const reviewEnd = new Date(form.reviewEndTime)
      const conclusion = new Date(form.conclusionTime)

      if (regStart >= regEnd) {
          ElMessage.warning(t('competition.regTimeError'))
          return
      }
      if (compStart >= compEnd) {
          ElMessage.warning(t('competition.compTimeError'))
          return
      }
      if (reviewStart >= reviewEnd) {
          ElMessage.warning(t('competition.reviewTimeError'))
          return
      }
      if (reviewEnd >= conclusion) {
          ElMessage.warning(t('competition.timeSequenceError'))
          return
      }
      if (compEnd > reviewStart) {
          ElMessage.warning(t('competition.reviewAfterCompError'))
          return
      }
      if (regStart >= compEnd) {
          ElMessage.warning(t('competition.timeSequenceError'))
          return
      }

      loading.value = true
      try {
        // Create a copy to avoid modifying UI state
        const submitData = JSON.parse(JSON.stringify(form))
        // Convert weights to decimals
        submitData.scoringParams = submitData.scoringParams.map((p: any) => ({
          ...p,
          weight: p.weight / 100
        }))
        
        await createCompetition(submitData)
        ElMessage.success(t('common.success'))
        router.push('/')
      } catch (error: any) {
        console.error(error)
        ElMessage.error(error.message || t('common.status.failed'))
      } finally {
        loading.value = false
      }
    }
  })
}
</script>

<template>
  <PageShell
    :title="t('competition.createTitle')"
    :subtitle="t('competition.createSubtitle')"
    max-width="1100px"
  >
    <template #eyebrow>{{ t('nav.competitions') }}</template>
    <el-card class="max-w-4xl mx-auto !rounded-[20px] !border-neutral-200/70 dark:!border-neutral-700 !shadow-card">
      <template #header>
        <div class="font-bold">{{ t('competition.createTitle') }}</div>
      </template>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px" label-position="top">
        <el-form-item :label="t('competition.compTitle')" prop="title">
          <el-input v-model="form.title" :placeholder="t('competition.compTitlePlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('competition.type')" prop="type">
          <el-select v-model="form.type" :placeholder="t('competition.typePlaceholder')" class="w-full">
            <el-option :label="t('competition.types.subject')" value="subject" />
            <el-option :label="t('competition.types.innovation')" value="innovation" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('competition.level')" prop="level">
          <el-select v-model="form.level" :placeholder="t('competition.levelPlaceholder')" class="w-full">
            <el-option :label="t('competition.levels.school')" value="school" />
            <el-option :label="t('competition.levels.provincial')" value="provincial" />
            <el-option :label="t('competition.levels.national')" value="national" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('competition.hostUnit')" prop="hostUnit">
          <el-input v-model="form.hostUnit" :placeholder="t('competition.hostUnitPlaceholder')" />
        </el-form-item>

        <el-form-item :label="t('competition.expertTags')" prop="domainIds">
            <el-select
                v-model="form.domainIds"
                multiple
                filterable
                collapse-tags
                collapse-tags-tooltip
                :placeholder="t('competition.selectExpertTags')"
                class="w-full"
            >
                <el-option
                    v-for="tag in domains"
                    :key="tag.id"
                    :label="tag.name"
                    :value="tag.id"
                />
            </el-select>
            <div v-if="suggestedTags.length > 0" class="mt-2 p-3 bg-primary-50/30 border border-primary-100 rounded-lg">
                <div class="flex items-center gap-2 mb-2 text-xs text-primary-600 font-medium">
                    <el-icon><MagicStick /></el-icon>
                    <span>{{ t('competition.recommendedSkills') }}</span>
                    <el-tooltip :content="t('competition.recommendedBasedOnExperts')" placement="top">
                        <el-icon class="cursor-help"><QuestionFilled /></el-icon>
                    </el-tooltip>
                </div>
                <TagList :items="suggestedTags.map(tag => tag.name)" tone="primary" />
            </div>
        </el-form-item>

        <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
            <el-form-item :label="t('competition.regStartTime')" prop="regStartTime">
                <el-date-picker 
                    v-model="form.regStartTime" 
                    type="datetime" 
                    :placeholder="t('competition.datePlaceholder')" 
                    class="w-full"
                    value-format="YYYY-MM-DD[T]HH:mm:ss"
                />
            </el-form-item>
            <el-form-item :label="t('competition.regEndTime')" prop="regEndTime">
                <el-date-picker 
                    v-model="form.regEndTime" 
                    type="datetime" 
                    :placeholder="t('competition.datePlaceholder')" 
                    class="w-full"
                    value-format="YYYY-MM-DD[T]HH:mm:ss"
                />
            </el-form-item>
            <el-form-item :label="t('competition.compStartTime')" prop="compStartTime">
                <el-date-picker 
                    v-model="form.compStartTime" 
                    type="datetime" 
                    :placeholder="t('competition.datePlaceholder')" 
                    class="w-full"
                    value-format="YYYY-MM-DD[T]HH:mm:ss"
                />
            </el-form-item>
            <el-form-item :label="t('competition.compEndTime')" prop="compEndTime">
                <el-date-picker 
                    v-model="form.compEndTime" 
                    type="datetime" 
                    :placeholder="t('competition.datePlaceholder')" 
                    class="w-full"
                    value-format="YYYY-MM-DD[T]HH:mm:ss"
                    @change="onCompEndTimeChange"
                />
            </el-form-item>
            <el-form-item :label="t('competition.reviewTime')" prop="reviewStartTime">
                <el-date-picker 
                    v-model="form.reviewStartTime" 
                    type="datetime" 
                    :placeholder="t('competition.datePlaceholder')" 
                    class="w-full"
                    value-format="YYYY-MM-DD[T]HH:mm:ss"
                />
            </el-form-item>
            <el-form-item :label="t('competition.reviewEndTime')" prop="reviewEndTime">
                <el-date-picker 
                    v-model="form.reviewEndTime" 
                    type="datetime" 
                    :placeholder="t('competition.datePlaceholder')" 
                    class="w-full"
                    value-format="YYYY-MM-DD[T]HH:mm:ss"
                />
            </el-form-item>
            <el-form-item :label="t('competition.conclusionTime')" prop="conclusionTime">
                <el-date-picker 
                    v-model="form.conclusionTime" 
                    type="datetime" 
                    :placeholder="t('competition.datePlaceholder')" 
                    class="w-full"
                    value-format="YYYY-MM-DD[T]HH:mm:ss"
                />
            </el-form-item>
        </div>

        <el-form-item :label="t('competition.description')" prop="description">
          <div class="w-full space-y-3">
            <el-input
              v-model="form.description"
              type="textarea"
              :rows="8"
              resize="vertical"
              :placeholder="t('competition.descriptionPlaceholder')"
            />
            <div class="rounded-2xl border border-[var(--ui-border)] bg-[var(--ui-surface-soft)] px-4 py-3">
              <p class="text-sm text-[var(--ui-text-soft)]">
                {{ t('competition.richEditorHint') }}
              </p>
            </div>
          </div>
        </el-form-item>
        <el-form-item :label="t('competition.rules')" prop="rules">
          <div class="w-full space-y-3">
            <el-input
              v-model="form.rules"
              type="textarea"
              :rows="10"
              resize="vertical"
              :placeholder="t('competition.rulesPlaceholder')"
            />
            <div class="rounded-2xl border border-[var(--ui-border)] bg-[var(--ui-surface-soft)] px-4 py-3">
              <p class="text-sm text-[var(--ui-text-soft)]">
                {{ t('competition.richEditorHint') }}
              </p>
            </div>
          </div>
        </el-form-item>

        <div class="grid grid-cols-2 gap-4">
             <el-form-item :label="t('competition.minMembers')">
                 <el-input-number v-model="form.minTeamMembers" :min="1" />
             </el-form-item>
             <el-form-item :label="t('competition.maxMembers')">
                 <el-input-number v-model="form.maxParticipants" :min="1" />
             </el-form-item>
        </div>

        <el-form-item :label="t('competition.scoringCriteria')" prop="scoringParams">
            <div class="w-full space-y-2">
                <div v-for="(item, index) in form.scoringParams" :key="index" class="flex gap-2">
                    <el-input v-model="item.name" :placeholder="t('competition.scoringName')" />
                    <el-input-number v-model="item.weight" :min="0" :max="100" :placeholder="t('competition.scoringWeight')" />
                    <el-button type="danger" circle :icon="Delete" @click="removeScoringParam(index)" />
                </div>
                <el-button type="primary" plain size="small" :icon="Plus" @click="addScoringParam">{{ t('competition.addCriteria') }}</el-button>
            </div>
        </el-form-item>

         <el-form-item :label="t('competition.awardSettings')" prop="awardParams">
            <div class="w-full space-y-2">
                <div v-for="(item, index) in form.awardParams" :key="index" class="flex gap-2 items-center">
                    <el-input v-model="item.name" :placeholder="t('competition.awardName')" class="flex-1" />
                    <div class="flex items-center gap-1">
                        <el-input-number v-model="item.count" :min="1" :placeholder="t('competition.awardCount')" class="w-28" />
                        <el-tooltip :content="t('competition.awardCountHint')" placement="top">
                            <el-icon class="text-neutral-400 cursor-help"><QuestionFilled /></el-icon>
                        </el-tooltip>
                    </div>
                    <div class="flex items-center gap-1">
                        <el-input-number v-model="item.priority" :min="1" :placeholder="t('competition.awardPriority')" class="w-28" />
                        <el-tooltip :content="t('competition.awardPriorityHint')" placement="top">
                            <el-icon class="text-neutral-400 cursor-help"><QuestionFilled /></el-icon>
                        </el-tooltip>
                    </div>
                    <el-button type="danger" circle :icon="Delete" @click="removeAwardParam(index)" />
                </div>
                <el-button type="primary" plain size="small" :icon="Plus" @click="addAwardParam">{{ t('competition.addAward') }}</el-button>
            </div>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" @click="handleSubmit" :loading="loading">{{ t('common.create') }}</el-button>
          <el-button @click="router.back()">{{ t('common.cancel') }}</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </PageShell>
</template>

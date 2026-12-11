<script setup lang="ts">
import { ref, reactive, onMounted, computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { Star, InfoFilled, QuestionFilled, Promotion, Timer, MagicStick, TrendCharts, Lock, Check, Setting } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { ElMessage } from 'element-plus'
import PageShell from '@/components/ui/PageShell.vue'
import { THEME_PRESETS, applyThemeColor, getStoredThemeColor, persistThemeColor } from '@/utils/theme'
import { useAiAssistantFloating } from '@/composables/useAiAssistantFloating'

const { t, locale } = useI18n()
const authStore = useAuthStore()
const { aiAssistantFloatingEnabled, setAiAssistantFloatingEnabled } = useAiAssistantFloating()
const loading = ref(false)
const pwdFormRef = ref()
const activeTab = ref('preferences')

const prefForm = reactive({
  language: localStorage.getItem('locale') || 'zh',
  themeColor: getStoredThemeColor(),
  enableRecommendation: true,
  enableNotification: true,
  publicProfile: true,
  showAiAssistantFloating: aiAssistantFloatingEnabled.value
})

const themeOptions = computed(() =>
  THEME_PRESETS.map(item => ({
    ...item,
    displayName: locale.value === 'zh' ? item.label : item.labelEn
  }))
)

onMounted(() => {
  // Try to load user specific preferences from authStore if available
  if (authStore.user?.preferences) {
    Object.assign(prefForm, authStore.user.preferences)
  }
  if (typeof prefForm.showAiAssistantFloating !== 'boolean') {
    prefForm.showAiAssistantFloating = aiAssistantFloatingEnabled.value
  }
  applyThemeColor(prefForm.themeColor)
})

const handleLanguageChange = (val: string) => {
  locale.value = val
  localStorage.setItem('locale', val)
}

const handleThemeColorChange = (value: string) => {
  prefForm.themeColor = value
  applyThemeColor(value)
  persistThemeColor(value)
  ElMessage.success(t('settings.themeColorApplied'))
}

const handleAiAssistantFloatingChange = (value: boolean) => {
  prefForm.showAiAssistantFloating = value
  setAiAssistantFloatingEnabled(value)
}

const savePreferences = async () => {
  loading.value = true
  try {
    await authStore.updateProfile({
      preferences: { ...prefForm }
    })
    ElMessage.success(t('common.save') + ' ' + t('common.success'))
  } catch (error: any) {
    ElMessage.error(error.message || t('common.status.failed'))
  } finally {
    loading.value = false
  }
}

const pwdForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

const validatePasswordComplexity = (_rule: any, value: string, callback: Function) => {
  if (!value) {
    callback()
    return
  }

  const patterns = [/[a-z]/, /[A-Z]/, /\d/, /[^A-Za-z0-9]/]
  const matchedTypes = patterns.filter((pattern) => pattern.test(value)).length

  if (matchedTypes < 3) {
    callback(new Error(t('settings.passwordComplexity')))
    return
  }

  callback()
}

const pwdRules = {
  oldPassword: [
    { required: true, message: t('settings.passwordPlaceholder'), trigger: 'blur' }
  ],
  newPassword: [
    { required: true, message: t('settings.passwordPlaceholder'), trigger: 'blur' },
    { min: 6, message: t('settings.passwordLength'), trigger: 'blur' },
    { validator: validatePasswordComplexity, trigger: ['blur', 'change'] }
  ],
  confirmPassword: [
    { required: true, message: t('settings.passwordPlaceholder'), trigger: 'blur' },
    {
      validator: (rule: any, value: string, callback: Function) => {
        if (value !== pwdForm.newPassword) {
          callback(new Error(t('settings.passwordMismatch')))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
}

const handleChangePassword = async () => {
  if (!pwdFormRef.value) return
  await pwdFormRef.value.validate(async (valid: boolean) => {
    if (valid) {
      loading.value = true
      try {
        await authStore.changePassword({
          oldPassword: pwdForm.oldPassword,
          newPassword: pwdForm.newPassword
        })
        ElMessage.success(t('settings.passwordSuccess'))
        pwdForm.oldPassword = ''
        pwdForm.newPassword = ''
        pwdForm.confirmPassword = ''
        pwdFormRef.value.resetFields()
      } catch (error: any) {
        ElMessage.error(error.response?.data?.message || error.message || t('common.status.failed'))
      } finally {
        loading.value = false
      }
    }
  })
}
</script>

<template>
  <PageShell
    :title="t('settings.title')"
    :subtitle="t('settings.subtitle')"
    max-width="1040px"
  >
    <template #eyebrow>{{ t('common.scms') }}</template>
    <el-tabs v-model="activeTab" class="settings-tabs ui-tabs">
      <el-tab-pane :label="t('settings.preferencesTab')" name="preferences">
        <div class="py-4 space-y-6">
          <!-- User Preferences -->
          <section class="ui-panel">
            <div class="ui-panel__header flex items-center gap-2">
              <el-icon class="text-primary-600"><Setting /></el-icon>
              <h2 class="font-bold text-neutral-800">{{ t('settings.prefTitle') }}</h2>
            </div>
            <div class="ui-panel__body space-y-6">
              <!-- Language -->
              <div class="flex items-center justify-between">
                <div>
                  <h3 class="text-sm font-bold text-neutral-700">{{ t('settings.language') }}</h3>
                  <p class="text-xs text-neutral-500 mt-1">{{ t('settings.languageDesc') }}</p>
                </div>
                <el-radio-group v-model="prefForm.language" @change="handleLanguageChange" size="small">
                  <el-radio-button label="zh">{{ t('common.zh') }}</el-radio-button>
                  <el-radio-button label="en">{{ t('common.en') }}</el-radio-button>
                </el-radio-group>
              </div>

              <el-divider class="!my-0" />

              <div class="space-y-4">
                <div>
                  <h3 class="text-sm font-bold text-neutral-700">{{ t('settings.themeColor') }}</h3>
                  <p class="mt-1 text-xs text-neutral-500">{{ t('settings.themeColorDesc') }}</p>
                </div>
                <div class="grid grid-cols-1 gap-3 md:grid-cols-2 xl:grid-cols-3">
                  <button
                    v-for="option in themeOptions"
                    :key="option.id"
                    type="button"
                    class="theme-option"
                    :class="{ 'theme-option--active': prefForm.themeColor === option.id }"
                    @click="handleThemeColorChange(option.id)"
                  >
                    <span class="theme-option__swatch" :style="{ '--theme-primary': option.primary, '--theme-strong': option.strong, '--theme-soft': option.soft }"></span>
                    <span class="theme-option__content">
                      <span class="theme-option__label">{{ option.displayName }}</span>
                      <span class="theme-option__meta">{{ option.primary.toUpperCase() }}</span>
                    </span>
                    <el-icon v-if="prefForm.themeColor === option.id" class="theme-option__check"><Check /></el-icon>
                  </button>
                </div>
              </div>

              <el-divider class="!my-0" />

              <!-- Recommendation Switch -->
              <div class="flex items-center justify-between">
                <div>
                  <h3 class="text-sm font-bold text-neutral-700">{{ t('settings.enableRecommendation') }}</h3>
                  <p class="text-xs text-neutral-500 mt-1">{{ t('settings.recommendationDescShort') }}</p>
                </div>
                <el-switch v-model="prefForm.enableRecommendation" />
              </div>

              <el-divider class="!my-0" />

              <!-- Notification Switch -->
              <div class="flex items-center justify-between">
                <div>
                  <h3 class="text-sm font-bold text-neutral-700">{{ t('settings.enableNotification') }}</h3>
                  <p class="text-xs text-neutral-500 mt-1">{{ t('settings.notificationDescShort') }}</p>
                </div>
                <el-switch v-model="prefForm.enableNotification" />
              </div>

              <el-divider class="!my-0" />

              <div class="flex items-center justify-between">
                <div>
                  <h3 class="text-sm font-bold text-neutral-700">{{ t('settings.aiAssistantFloating') }}</h3>
                  <p class="text-xs text-neutral-500 mt-1">{{ t('settings.aiAssistantFloatingDesc') }}</p>
                </div>
                <el-switch
                  v-model="prefForm.showAiAssistantFloating"
                  @change="handleAiAssistantFloatingChange"
                />
              </div>

              <el-divider class="!my-0" />

              <!-- Public Profile Switch -->
              <div class="flex items-center justify-between">
                <div>
                  <h3 class="text-sm font-bold text-neutral-700">{{ t('settings.publicProfile') }}</h3>
                  <p class="text-xs text-neutral-500 mt-1">{{ t('settings.publicProfileDesc') }}</p>
                </div>
                <el-switch v-model="prefForm.publicProfile" />
              </div>

            </div>
          </section>
        </div>
      </el-tab-pane>

      <el-tab-pane :label="t('settings.securityTab')" name="security">
        <div class="py-4 space-y-6">
          <!-- Account Security -->
          <section class="ui-panel">
            <div class="ui-panel__header flex items-center gap-2">
              <el-icon class="text-primary-600"><Lock /></el-icon>
              <h2 class="font-bold text-neutral-800">{{ t('settings.securityTitle') }}</h2>
            </div>
            <div class="ui-panel__body">
              <div class="max-w-md">
                <h3 class="text-sm font-bold text-neutral-700 mb-4">{{ t('settings.changePassword') }}</h3>
                <el-form :model="pwdForm" :rules="pwdRules" ref="pwdFormRef" label-position="top">
                  <el-form-item :label="t('settings.oldPassword')" prop="oldPassword">
                    <el-input v-model="pwdForm.oldPassword" type="password" show-password :placeholder="t('settings.passwordPlaceholder')" />
                  </el-form-item>
                  <el-form-item :label="t('settings.newPassword')" prop="newPassword">
                    <el-input v-model="pwdForm.newPassword" type="password" show-password :placeholder="t('settings.passwordPlaceholder')" />
                    <p class="mt-2 text-xs text-[var(--ui-text-soft)]">{{ t('settings.passwordComplexityHint') }}</p>
                  </el-form-item>
                  <el-form-item :label="t('settings.confirmPassword')" prop="confirmPassword">
                    <el-input v-model="pwdForm.confirmPassword" type="password" show-password :placeholder="t('settings.passwordPlaceholder')" />
                  </el-form-item>
                  <div class="mt-6">
                    <el-button type="primary" :loading="loading" :icon="Check" @click="handleChangePassword" class="!bg-primary-600 !border-primary-600">
                      {{ t('settings.changePassword') }}
                    </el-button>
                  </div>
                </el-form>
              </div>
            </div>
          </section>
        </div>
      </el-tab-pane>

      <el-tab-pane :label="t('settings.guideTab')" name="guide">
        <div class="py-4 space-y-6">
          <!-- Star System Documentation -->
          <section class="ui-panel">
            <div class="ui-panel__header flex items-center gap-2">
              <el-icon class="text-primary-600"><InfoFilled /></el-icon>
              <h2 class="font-bold text-neutral-800">{{ t('settings.docTitle') }}</h2>
            </div>
            
            <div class="ui-panel__body space-y-8">
              <div>
                <h3 class="text-sm font-bold text-neutral-700 mb-4 flex items-center gap-2">
                  <el-icon class="text-emerald-500"><TrendCharts /></el-icon>
                  {{ t('settings.domainTagSystem') }}
                </h3>
                <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
                  <div class="p-4 rounded-lg bg-emerald-50/40 border border-emerald-100">
                    <h4 class="text-sm font-bold text-neutral-800 mb-2">{{ t('settings.domainTagTitle') }}</h4>
                    <p class="text-xs text-neutral-600 leading-relaxed mb-3">{{ t('settings.domainTagDesc') }}</p>
                    <div class="pt-3 border-t border-emerald-100 space-y-1">
                      <p class="text-[10px] font-bold text-emerald-700 uppercase tracking-wider">{{ t('settings.domainTagRules') }}</p>
                      <p class="text-[10px] text-emerald-700">{{ t('settings.domainTagRule1') }}</p>
                      <p class="text-[10px] text-emerald-700">{{ t('settings.domainTagRule2') }}</p>
                      <p class="text-[10px] text-emerald-700">{{ t('settings.domainTagRule3') }}</p>
                    </div>
                  </div>
                  <div class="p-4 rounded-lg bg-cyan-50/40 border border-cyan-100">
                    <h4 class="text-sm font-bold text-neutral-800 mb-2">{{ t('settings.skillTagTitle') }}</h4>
                    <p class="text-xs text-neutral-600 leading-relaxed mb-3">{{ t('settings.skillTagDesc') }}</p>
                    <div class="pt-3 border-t border-cyan-100 space-y-1">
                      <p class="text-[10px] font-bold text-cyan-700 uppercase tracking-wider">{{ t('settings.skillTagSignals') }}</p>
                      <p class="text-[10px] text-cyan-700">{{ t('settings.skillTagSignal1') }}</p>
                      <p class="text-[10px] text-cyan-700">{{ t('settings.skillTagSignal2') }}</p>
                      <p class="text-[10px] text-cyan-700">{{ t('settings.skillTagSignal3') }}</p>
                    </div>
                  </div>
                </div>
              </div>

              <!-- Proficiency Levels -->
              <div class="pt-6 border-t border-[var(--ui-border)]">
                <h3 class="text-sm font-bold text-neutral-700 mb-4 flex items-center gap-2">
                  <el-icon class="text-yellow-500"><Star /></el-icon>
                  {{ t('settings.proficiencyLevels') }}
                </h3>
                <p class="text-xs text-neutral-500 leading-relaxed mb-4">{{ t('settings.proficiencyIntro') }}</p>
                <div class="grid grid-cols-1 md:grid-cols-3 gap-4">
                  <div class="p-4 rounded-lg bg-[var(--ui-surface-soft)] border border-[var(--ui-border)]">
                    <div class="flex items-center gap-1 mb-2">
                      <el-rate :model-value="1" :max="3" disabled />
                    </div>
                    <h4 class="text-sm font-bold text-[var(--ui-text)] mb-1">{{ t('profile.beginner') }}</h4>
                    <p class="text-xs text-[var(--ui-text-muted)] mb-3">{{ t('settings.beginnerDesc') }}</p>
                    <div class="mt-3 pt-2 border-t border-[var(--ui-border)] text-[10px] text-[var(--ui-text-soft)]">{{ t('settings.weightBoost', { value: '1.0x' }) }}</div>
                  </div>
                  <div class="p-4 rounded-lg bg-[var(--ui-surface-soft)] border border-[var(--ui-border)]">
                    <div class="flex items-center gap-1 mb-2">
                      <el-rate :model-value="2" :max="3" disabled />
                    </div>
                    <h4 class="text-sm font-bold text-[var(--ui-text)] mb-1">{{ t('profile.intermediate') }}</h4>
                    <p class="text-xs text-[var(--ui-text-muted)] mb-3">{{ t('settings.intermediateDesc') }}</p>
                    <div class="mt-3 pt-2 border-t border-[var(--ui-border)] text-[10px] text-[var(--ui-text-soft)]">{{ t('settings.weightBoost', { value: '1.5x' }) }}</div>
                  </div>
                  <div class="p-4 rounded-lg bg-[var(--ui-surface-soft)] border border-[var(--ui-border)]">
                    <div class="flex items-center gap-1 mb-2">
                      <el-rate :model-value="3" :max="3" disabled />
                    </div>
                    <h4 class="text-sm font-bold text-[var(--ui-text)] mb-1">{{ t('profile.expert') }}</h4>
                    <p class="text-xs text-[var(--ui-text-muted)] mb-3">{{ t('settings.expertDesc') }}</p>
                    <div class="mt-3 pt-2 border-t border-[var(--ui-border)] text-[10px] text-[var(--ui-text-soft)]">{{ t('settings.weightBoost', { value: '2.0x' }) }}</div>
                  </div>
                </div>
              </div>

              <!-- Practical Growth System -->
              <div class="pt-6 border-t border-[var(--ui-border)]">
                <h3 class="text-sm font-bold text-neutral-700 mb-4 flex items-center gap-2">
                  <el-icon class="text-blue-500"><TrendCharts /></el-icon>
                  {{ t('settings.growthSystem') }}
                </h3>
                <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
                  <div class="p-4 rounded-lg bg-blue-50/30 border border-blue-100">
                    <div class="flex items-center gap-2 mb-2">
                      <el-icon class="text-blue-600"><Promotion /></el-icon>
                      <h4 class="text-sm font-bold text-neutral-800">{{ t('settings.xpTitle') }}</h4>
                    </div>
                    <p class="text-xs text-neutral-600 leading-relaxed">{{ t('settings.xpDesc') }}</p>
                    <p class="text-[10px] text-blue-700 font-bold mb-2 uppercase">{{ t('settings.xpAwardRules') }}</p>
                    <p class="text-xs text-neutral-600 leading-relaxed mb-3">{{ t('settings.xpAwardDesc') }}</p>
                    <div class="pt-3 border-t border-blue-100 grid grid-cols-2 gap-2">
                      <div class="space-y-1">
                        <p class="text-[10px] font-bold text-blue-700 uppercase tracking-wider">{{ t('settings.xpBaseAwards') }}</p>
                        <p class="text-[10px] text-blue-600">{{ t('settings.xpAward1') }}</p>
                        <p class="text-[10px] text-blue-600">{{ t('settings.xpAward2') }}</p>
                        <p class="text-[10px] text-blue-600">{{ t('settings.xpAward3') }}</p>
                        <p class="text-[10px] text-blue-600">{{ t('settings.xpAwardOther') }}</p>
                      </div>
                      <div class="space-y-1">
                        <p class="text-[10px] font-bold text-blue-700 uppercase tracking-wider">{{ t('settings.xpLevelWeights') }}</p>
                        <p class="text-[10px] text-blue-600">{{ t('settings.xpLevelSchool') }}</p>
                        <p class="text-[10px] text-blue-600">{{ t('settings.xpLevelProvincial') }}</p>
                        <p class="text-[10px] text-blue-600">{{ t('settings.xpLevelNational') }}</p>
                        <p class="text-[10px] text-blue-600">{{ t('settings.xpLevelInternational') }}</p>
                      </div>
                    </div>
                  </div>
                  <div class="p-4 rounded-lg bg-pink-50/30 border border-pink-100">
                    <div class="flex items-center gap-2 mb-2">
                      <el-icon class="text-pink-600"><Promotion /></el-icon>
                      <h4 class="text-sm font-bold text-neutral-800">{{ t('settings.endorsementTitle') }}</h4>
                    </div>
                    <p class="text-xs text-neutral-600 leading-relaxed">{{ t('settings.endorsementDesc') }}</p>
                  </div>
                </div>
              </div>

              <!-- Dynamic Features -->
              <div class="pt-6 border-t border-[var(--ui-border)]">
                <h3 class="text-sm font-bold text-neutral-700 mb-4 flex items-center gap-2">
                  <el-icon class="text-purple-500"><MagicStick /></el-icon>
                  {{ t('settings.dynamicFeatures') }}
                </h3>
                <div class="space-y-4">
                  <div class="flex gap-4 items-start p-4 rounded-lg bg-[var(--ui-surface-soft)] border border-[var(--ui-border)]">
                    <div class="p-2 bg-white rounded shadow-sm">
                      <el-icon class="text-neutral-500"><Timer /></el-icon>
                    </div>
                    <div>
                      <h4 class="text-sm font-bold text-neutral-800 mb-1">{{ t('settings.timeDecayTitle') }}</h4>
                      <p class="text-xs text-neutral-500 leading-relaxed">{{ t('settings.timeDecayDesc') }}</p>
                    </div>
                  </div>
                  <div class="flex gap-4 items-start p-4 rounded-lg bg-orange-50/30 border border-orange-100">
                    <div class="p-2 bg-white rounded shadow-sm">
                      <el-icon class="text-orange-500"><MagicStick /></el-icon>
                    </div>
                    <div>
                      <h4 class="text-sm font-bold text-neutral-800 mb-1">{{ t('settings.gapFillingTitle') }}</h4>
                      <p class="text-xs text-neutral-500 leading-relaxed">{{ t('settings.gapFillingDesc') }}</p>
                    </div>
                  </div>
                </div>
                <div class="mt-4 p-4 rounded-lg bg-amber-50/40 border border-amber-100">
                  <h4 class="text-sm font-bold text-neutral-800 mb-2">{{ t('settings.certificationTitle') }}</h4>
                  <p class="text-xs text-neutral-600 leading-relaxed">{{ t('settings.certificationDesc') }}</p>
                </div>
              </div>

              <!-- Recommendation Logic -->
              <div class="pt-6 border-t border-[var(--ui-border)]">
                <h3 class="text-sm font-bold text-neutral-700 mb-4 flex items-center gap-2">
                  <el-icon class="text-primary-600"><QuestionFilled /></el-icon>
                  {{ t('settings.recommendationEngine') }}
                </h3>
                <div class="text-sm text-neutral-600 space-y-3 leading-relaxed">
                  <p>{{ t('settings.recommendationIntro') }}</p>
                  <ol class="list-decimal list-inside space-y-2 pl-2">
                    <li><span class="font-medium">{{ t('settings.recommendationPoint1Title') }}</span>：{{ t('settings.recommendationPoint1Desc') }}</li>
                    <li><span class="font-medium">{{ t('settings.recommendationPoint2Title') }}</span>：{{ t('settings.recommendationPoint2Desc') }}</li>
                    <li><span class="font-medium">{{ t('settings.recommendationPoint3Title') }}</span>：{{ t('settings.recommendationPoint3Desc') }}</li>
                  </ol>
                </div>
              </div>
            </div>
          </section>
        </div>
      </el-tab-pane>
    </el-tabs>
  </PageShell>
</template>

<style scoped>
.skill-rate :deep(.el-rate__icon) {
  margin-right: 2px;
}

.theme-option {
  display: flex;
  align-items: center;
  gap: 14px;
  width: 100%;
  min-height: 78px;
  padding: 14px 16px;
  border: 1px solid var(--ui-border);
  border-radius: 18px;
  background: linear-gradient(180deg, var(--ui-surface-strong) 0%, var(--ui-surface-soft) 100%);
  text-align: left;
  transition: transform 180ms ease, border-color 180ms ease, box-shadow 180ms ease;
}

.theme-option:hover {
  transform: translateY(-1px);
  border-color: var(--ui-border-strong);
  box-shadow: var(--ui-shadow-sm);
}

.theme-option--active {
  border-color: rgb(var(--ui-primary-rgb) / 0.34);
  box-shadow: 0 0 0 3px rgb(var(--ui-primary-rgb) / 0.08);
}

.theme-option__swatch {
  width: 48px;
  height: 48px;
  flex-shrink: 0;
  border-radius: 16px;
  border: 1px solid rgb(255 255 255 / 0.7);
  background:
    linear-gradient(135deg, var(--theme-primary) 0%, var(--theme-strong) 100%);
  box-shadow:
    inset 0 1px 0 rgb(255 255 255 / 0.3),
    0 10px 24px color-mix(in srgb, var(--theme-primary) 26%, transparent);
  position: relative;
  overflow: hidden;
}

.theme-option__swatch::after {
  content: '';
  position: absolute;
  inset: auto 7px 7px auto;
  width: 18px;
  height: 18px;
  border-radius: 999px;
  background: var(--theme-soft);
  border: 1px solid rgb(255 255 255 / 0.7);
}

.theme-option__content {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
}

.theme-option__label {
  color: var(--ui-text);
  font-size: 14px;
  font-weight: 700;
}

.theme-option__meta {
  margin-top: 4px;
  color: var(--ui-text-soft);
  font-size: 11px;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}

.theme-option__check {
  color: var(--ui-primary);
  font-size: 18px;
}
</style>

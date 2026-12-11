<script setup lang="ts">
import { reactive, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'
import { THEME_PRESETS, applyThemeColor, getStoredThemeColor, persistThemeColor } from '@/utils/theme'

const router = useRouter()
const authStore = useAuthStore()
const { t, locale } = useI18n()
const selectedTheme = ref(getStoredThemeColor())

const toggleLanguage = () => {
  locale.value = locale.value === 'zh' ? 'en' : 'zh'
  localStorage.setItem('locale', locale.value)
}

const handleThemeColorChange = (id: string) => {
  selectedTheme.value = id
  applyThemeColor(id)
  persistThemeColor(id)
}

const form = reactive({
  uid: '',
  password: ''
})

const loading = ref(false)
const rememberMe = ref(false)

onMounted(() => {
    selectedTheme.value = getStoredThemeColor()
    applyThemeColor(selectedTheme.value)
})

const handleForgotPassword = () => {
  ElMessage.info(t('login.forgotPasswordHint'))
}

const handleLogin = async () => {
  console.log('handleLogin called with:', form.uid, form.password)
  if (!form.uid || !form.password) {
      console.log('UID or password missing')
      ElMessage.warning(t('login.inputRequired'))
      return
  }
  loading.value = true
  try {
    console.log('Calling authStore.login...')
    await authStore.login(form, rememberMe.value)
    console.log('Login successful')
    ElMessage.success(t('login.welcomeBack'))
    router.push('/')
  } catch (error: any) {
    console.error('Login error:', error)
    const errorMsg = error.response?.data?.message || error.message || t('login.loginFailed')
    ElMessage.error(errorMsg)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-panel w-full max-w-[420px] min-h-[580px] bg-white/92 dark:bg-neutral-900/88 rounded-[28px] border border-white/70 dark:border-neutral-700 shadow-card p-8 flex flex-col box-border overflow-hidden backdrop-blur-xl" data-testid="login-page">
    <div class="login-appearance">
      <div class="login-theme-swatches" :aria-label="t('settings.themeColor')">
        <button
          v-for="theme in THEME_PRESETS"
          :key="theme.id"
          type="button"
          class="login-theme-swatch"
          :class="{ 'login-theme-swatch--active': selectedTheme === theme.id }"
          :style="{ '--login-theme-color': theme.primary }"
          :aria-label="locale === 'zh' ? theme.label : theme.labelEn"
          @click="handleThemeColorChange(theme.id)"
        />
      </div>
    </div>

    <!-- Logo / Header -->
    <div class="text-center mb-8 flex-shrink-0">
        <div class="text-[11px] font-bold uppercase tracking-[0.18em] text-primary-600 mb-3">SCMS</div>
        <img src="/scms-icon.svg" alt="SCMS" class="mx-auto mb-4 h-16 w-16 select-none rounded-[22px] shadow-[0_18px_36px_var(--ui-primary-shadow)]" />
        <h2 class="text-2xl font-semibold text-neutral-800 dark:text-neutral-100">{{ t('common.signIn') }}</h2>
        <p class="text-sm text-neutral-500 dark:text-neutral-400 mt-2">{{ t('common.signInDesc') }}</p>
    </div>

    <!-- Form -->
    <el-form :model="form" size="large" class="login-form flex-shrink-0">
      <el-form-item :show-message="false" class="!mb-4">
        <el-input 
          v-model="form.uid" 
          id="uid"
          data-testid="login-uid"
          name="uid"
          autocomplete="username"
          :placeholder="t('common.accountPlaceholder')" 
          :prefix-icon="User"
          class="!h-10"
          @keyup.enter="handleLogin"
        />
      </el-form-item>
      <el-form-item :show-message="false" class="!mb-4">
        <el-input 
          v-model="form.password" 
          id="password"
          data-testid="login-password"
          name="password"
          type="password" 
          autocomplete="current-password"
          :placeholder="t('common.password')" 
          show-password 
          :prefix-icon="Lock"
          class="!h-10"
          @keyup.enter="handleLogin"
        />
      </el-form-item>
      
      <div class="flex justify-between items-center mb-6 mt-2">
           <el-checkbox v-model="rememberMe">{{ t('common.keepSignedIn') }}</el-checkbox>
           <el-button link class="!p-0 text-xs" @click="handleForgotPassword">{{ t('common.forgotPassword') }}</el-button>
      </div>

      <el-form-item :show-message="false" class="!mb-0">
        <el-button type="primary" :loading="loading" data-testid="login-submit" class="w-full !bg-primary-600 !border-primary-600 !h-10 font-semibold" @click="handleLogin">
          {{ t('common.signIn') }}
        </el-button>
      </el-form-item>
    </el-form>

    <div class="mt-auto flex flex-col gap-4 pt-6">
        <div class="text-center">
            <el-button link @click="toggleLanguage" class="text-neutral-500 hover:text-primary-600 text-xs">
                {{ locale === 'zh' ? 'English' : '中文' }}
            </el-button>
        </div>
    </div>
  </div>
</template>

<style scoped>
.login-panel {
    animation: login-panel-enter 0.72s cubic-bezier(0.22, 1, 0.36, 1);
}

.login-appearance {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;
    margin-bottom: 22px;
}

.login-theme-swatches {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-wrap: wrap;
}

.login-theme-swatch {
    width: 18px;
    height: 18px;
    border-radius: 999px;
    border: 2px solid rgba(255, 255, 255, 0.92);
    background: var(--login-theme-color);
    box-shadow: 0 0 0 1px rgba(148, 163, 184, 0.3);
    transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.login-theme-swatch:hover {
    transform: translateY(-1px);
}

.login-theme-swatch--active {
    box-shadow: 0 0 0 2px color-mix(in srgb, var(--login-theme-color) 36%, rgba(15, 23, 42, 0.16));
}

@keyframes login-panel-enter {
    from {
        opacity: 0;
        transform: translate3d(0, 18px, 0) scale(0.985);
    }
    to {
        opacity: 1;
        transform: translate3d(0, 0, 0) scale(1);
    }
}

/* Override Element Plus Input Styles to match the new login shell */
:deep(.el-input__wrapper) {
    box-shadow: 0 0 0 1px rgba(148, 163, 184, 0.22) inset !important;
    border-radius: 14px !important;
    padding: 0 12px !important;
    height: 40px !important;
    box-sizing: border-box !important;
    background: rgba(255,255,255,0.86) !important;
}
:deep(.el-input__wrapper.is-focus) {
    box-shadow: 0 0 0 2px #5856e9 inset !important;
}
:deep(.el-input__inner) {
    height: 40px !important;
    line-height: 40px !important;
}
</style>

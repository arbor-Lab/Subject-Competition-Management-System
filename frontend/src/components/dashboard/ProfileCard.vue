<script setup lang="ts">
import { computed } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { getAvatarUrl, getUserDisplayName, getRoleColorClass } from '@/utils/user'
import { useI18n } from 'vue-i18n'

const { t } = useI18n()
const authStore = useAuthStore()

const user = computed(() => authStore.user)
const progress = computed(() => user.value?.progress || 67) // Default mock progress
</script>

<template>
  <div class="ui-panel relative overflow-hidden group">
    <div class="ui-panel__body">
    <div class="flex items-center gap-4 mb-5">
      <div class="relative">
        <div class="absolute inset-0 bg-primary-400 rounded-full blur-md opacity-30 group-hover:opacity-60 transition-opacity"></div>
        <el-avatar 
          :size="56" 
          :src="getAvatarUrl(user?.avatar)" 
          class="border-2 border-white dark:border-neutral-800 relative z-10 shadow-sm"
          :class="getRoleColorClass(user?.roles)"
        />
      </div>
      <div>
        <h3 class="text-lg font-bold text-[var(--ui-text)] tracking-tight">{{ getUserDisplayName(user) }}</h3>
        <p class="text-xs text-[var(--ui-text-soft)]">{{ user?.username || 'User' }}</p>
      </div>
    </div>
    
    <div>
      <div class="flex justify-between items-center mb-2">
        <span class="text-xs font-semibold text-[var(--ui-text-muted)]">{{ t('profile.completion', '资料完整度') }}</span>
        <span class="text-[10px] font-bold text-primary-600 dark:text-primary-400">{{ progress }}%</span>
      </div>
      <div class="w-full h-1.5 bg-neutral-100 dark:bg-neutral-700 rounded-full overflow-hidden">
        <div 
          class="h-full bg-gradient-to-r from-primary-400 to-primary-600 dark:from-primary-500 dark:to-primary-700 rounded-full transition-all duration-1000 shadow-[0_0_8px_rgba(88,86,233,0.4)]"
          :style="{ width: `${progress}%` }"
        ></div>
      </div>
    </div>
    </div>
  </div>
</template>

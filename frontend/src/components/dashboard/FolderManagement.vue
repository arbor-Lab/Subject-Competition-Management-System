<script setup lang="ts">
import { computed, ref } from 'vue'
import { Folder, ArrowRight, Document } from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'
import EmptyState from '@/components/ui/EmptyState.vue'

const { t } = useI18n()

const folders = ref([
  { id: 1, expanded: true, children: [{ id: 11 }, { id: 12 }] },
  { id: 2, expanded: false, children: [{ id: 21 }, { id: 22 }] },
  { id: 3, expanded: false, children: [] }
])

type FolderMeta = {
  name: string
  description: string
  children: Record<number, string>
}

const folderMeta = computed<Record<number, FolderMeta>>(() => ({
  1: {
    name: t('dashboard.folderPack2024'),
    description: t('dashboard.folderPack2024Desc'),
    children: {
      11: t('dashboard.folderPack2024File1'),
      12: t('dashboard.folderPack2024File2')
    }
  },
  2: {
    name: t('dashboard.folderRecruitment'),
    description: t('dashboard.folderRecruitmentDesc'),
    children: {
      21: t('dashboard.folderRecruitmentFile1'),
      22: t('dashboard.folderRecruitmentFile2')
    }
  },
  3: {
    name: t('dashboard.folderReview'),
    description: t('dashboard.folderReviewDesc'),
    children: {}
  }
}))

const toggleFolder = (folder: any) => {
  folder.expanded = !folder.expanded
}
</script>

<template>
  <div class="ui-panel">
    <div class="ui-panel__body">
    <div class="flex items-center justify-between mb-5">
      <h3 class="text-base font-bold text-[var(--ui-text)] flex items-center gap-2">
        <el-icon class="text-primary-500" :size="18"><Folder /></el-icon>
        {{ t('dashboard.folders') }}
      </h3>
      <button class="text-xs font-semibold text-primary-600 dark:text-primary-400 hover:text-primary-700 dark:hover:text-primary-300 bg-primary-50 dark:bg-primary-900/30 px-2.5 py-1 rounded-full transition-colors">
        {{ t('common.new') }}
      </button>
    </div>

    <div class="space-y-2 max-h-[300px] overflow-y-auto custom-scrollbar pr-1">
      <div v-for="folder in folders" :key="folder.id" class="border border-[var(--ui-border)] rounded-xl overflow-hidden transition-all hover:border-primary-200 dark:hover:border-primary-700">
        <div 
          class="flex items-center justify-between p-3 bg-[var(--ui-surface-soft)] cursor-pointer hover:bg-primary-50/40 dark:hover:bg-primary-900/20 transition-colors"
          @click="toggleFolder(folder)"
        >
          <div class="flex items-center gap-3">
            <div class="w-8 h-8 rounded-lg bg-[var(--ui-surface-strong)] shadow-sm flex items-center justify-center text-primary-500">
              <el-icon><Folder /></el-icon>
            </div>
            <div>
              <h4 class="text-sm font-bold text-[var(--ui-text)]">{{ folderMeta[folder.id].name }}</h4>
              <p class="text-[10px] text-[var(--ui-text-soft)]">{{ folderMeta[folder.id].description }}</p>
            </div>
          </div>
          <el-icon class="text-[var(--ui-text-soft)] transition-transform duration-200" :class="{'rotate-90': folder.expanded}">
            <ArrowRight />
          </el-icon>
        </div>
        
        <div v-show="folder.expanded" class="bg-[var(--ui-surface-strong)] border-t border-[var(--ui-border)] p-2 space-y-1">
          <div v-if="folder.children.length === 0" class="py-4">
            <EmptyState :title="t('common.noData')" :description="folderMeta[folder.id].description" :icon="Folder" />
          </div>
          <div 
            v-else 
            v-for="child in folder.children" 
            :key="child.id"
            class="flex items-center gap-2 px-3 py-2 rounded-lg hover:bg-[var(--ui-surface-soft)] cursor-pointer text-xs text-[var(--ui-text-muted)] transition-colors"
          >
            <el-icon class="text-[var(--ui-text-soft)]"><Document /></el-icon>
            <span class="truncate flex-1">{{ folderMeta[folder.id].children[child.id] }}</span>
          </div>
        </div>
      </div>
    </div>
    </div>
  </div>
</template>

<style scoped>
.custom-scrollbar::-webkit-scrollbar {
    width: 4px;
}
.custom-scrollbar::-webkit-scrollbar-track {
    background: transparent;
}
.custom-scrollbar::-webkit-scrollbar-thumb {
    background-color: rgba(148, 163, 184, 0.38);
    border-radius: 20px;
}
</style>

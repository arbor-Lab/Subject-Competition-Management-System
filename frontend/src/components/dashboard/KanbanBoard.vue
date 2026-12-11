<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { MoreFilled, Plus, Edit } from '@element-plus/icons-vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'

const { t } = useI18n()

interface Task {
  id: number
  title: string
  description: string
  status: 'in_progress' | 'review' | 'finished'
  tag: { name: string, tone: 'primary' | 'warning' | 'success' | 'neutral' }
  assignee: string
}

const taskBlueprints = computed(() => [
  {
    id: 1,
    title: t('dashboard.task1Title'),
    description: t('dashboard.task1Desc'),
    status: 'in_progress' as const,
    tag: { name: t('dashboard.taskTagDevelopment'), tone: 'primary' as const },
    assignee: 'Alice'
  },
  {
    id: 2,
    title: t('dashboard.task2Title'),
    description: t('dashboard.task2Desc'),
    status: 'in_progress' as const,
    tag: { name: t('dashboard.taskTagDocs'), tone: 'neutral' as const },
    assignee: 'Bob'
  },
  {
    id: 3,
    title: t('dashboard.task3Title'),
    description: t('dashboard.task3Desc'),
    status: 'review' as const,
    tag: { name: t('dashboard.taskTagDesign'), tone: 'warning' as const },
    assignee: 'Charlie'
  },
  {
    id: 4,
    title: t('dashboard.task4Title'),
    description: t('dashboard.task4Desc'),
    status: 'finished' as const,
    tag: { name: t('dashboard.taskTagDatabase'), tone: 'success' as const },
    assignee: 'David'
  }
])

const tasks = ref<Task[]>(taskBlueprints.value)

const syncTaskLocales = () => {
  tasks.value = tasks.value.map(task => {
    const next = taskBlueprints.value.find(item => item.id === task.id)
    return next ? { ...task, title: next.title, description: next.description, tag: next.tag } : task
  })
}

const columns = computed(() => [
  { id: 'in_progress', title: t('dashboard.inProgress'), tone: 'primary' as const },
  { id: 'review', title: t('dashboard.inReview'), tone: 'warning' as const },
  { id: 'finished', title: t('dashboard.finished'), tone: 'success' as const }
])

syncTaskLocales()
watch(taskBlueprints, syncTaskLocales, { deep: true })

const getTasksByStatus = (status: string) => {
  return tasks.value.filter(t => t.status === status)
}

const draggedTask = ref<Task | null>(null)

const onDragStart = (task: Task, event: DragEvent) => {
  draggedTask.value = task
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.dropEffect = 'move'
    // Optional: set custom drag image
  }
}

const onDrop = (status: 'in_progress' | 'review' | 'finished') => {
  if (draggedTask.value && draggedTask.value.status !== status) {
    draggedTask.value.status = status
  }
  draggedTask.value = null
}

const onDragOver = (event: DragEvent) => {
  event.preventDefault()
  if (event.dataTransfer) {
    event.dataTransfer.dropEffect = 'move'
  }
}

const handleAddTask = () => {
  // TODO: Open task creation dialog
}

const handleEditTask = (task: Task) => {
  // TODO: Open task edit dialog
}

const handleColumnMore = (columnId: string) => {
  // TODO: Open column menu
}
</script>

<template>
  <div class="h-full">
    <div class="flex items-center justify-between mb-6">
      <h2 class="text-xl font-bold text-[var(--ui-text)] tracking-tight">{{ t('dashboard.kanban') }}</h2>
      <button @click="handleAddTask" class="flex items-center gap-1 border border-[var(--ui-border)] bg-[var(--ui-surface-soft)] text-[var(--ui-text-muted)] px-3 py-1.5 rounded-full text-xs font-semibold hover:border-primary-300 hover:text-primary-600 transition-all">
        <el-icon><Plus /></el-icon>
        {{ t('dashboard.addTask') }}
      </button>
    </div>

    <div class="grid grid-cols-1 md:grid-cols-3 gap-6 h-full min-h-[400px]">
      <!-- Kanban Columns -->
      <div 
        v-for="col in columns" 
        :key="col.id" 
        class="flex flex-col rounded-2xl border border-[var(--ui-border)] bg-[var(--ui-surface-soft)] p-4 transition-colors duration-200"
        @drop="onDrop(col.id as any)"
        @dragover="onDragOver"
        @dragenter.prevent
      >
        <div class="flex items-center justify-between mb-4 px-2">
          <div class="flex items-center gap-2">
            <h3 class="font-bold text-sm text-[var(--ui-text)] uppercase tracking-wider">
              {{ col.title }}
            </h3>
            <StatusBadge :label="String(getTasksByStatus(col.id).length)" :tone="col.tone" :dot="false" variant="outline" />
          </div>
          <button @click="handleColumnMore(col.id)" class="text-[var(--ui-text-soft)] hover:text-primary-500 transition-colors p-1 rounded-md hover:bg-white/70 dark:hover:bg-neutral-700">
            <el-icon><MoreFilled /></el-icon>
          </button>
        </div>

        <div class="flex-1 space-y-3 overflow-y-auto custom-scrollbar p-1">
          <div 
            v-for="task in getTasksByStatus(col.id)" 
            :key="task.id"
            draggable="true"
            @dragstart="onDragStart(task, $event)"
            class="bg-[var(--ui-surface-strong)] rounded-[16px] p-4 shadow-[0_8px_24px_rgba(15,23,42,0.05)] border border-[var(--ui-border)] hover:shadow-md hover:border-primary-200 transition-all duration-200 cursor-grab active:cursor-grabbing group relative"
          >
            <div class="flex items-center justify-between mb-2">
              <StatusBadge :label="task.tag.name" :tone="task.tag.tone" :dot="false" variant="soft" />
              <button @click="handleEditTask(task)" class="opacity-0 group-hover:opacity-100 text-[var(--ui-text-soft)] hover:text-primary-500 transition-all">
                <el-icon><Edit /></el-icon>
              </button>
            </div>
            
            <h4 class="font-bold text-sm text-[var(--ui-text)] mb-1.5 leading-tight">{{ task.title }}</h4>
            <p class="text-xs text-[var(--ui-text-soft)] line-clamp-2 mb-4 leading-relaxed">{{ task.description }}</p>
            
            <div class="flex items-center justify-between pt-3 border-t border-[var(--ui-border)]">
              <div class="flex -space-x-2">
                <div class="w-6 h-6 rounded-full bg-primary-100 dark:bg-primary-900/50 border-2 border-white dark:border-neutral-800 flex items-center justify-center text-[10px] font-bold text-primary-700 dark:text-primary-400 shadow-sm z-10">
                  {{ task.assignee.charAt(0) }}
                </div>
              </div>
              <span class="text-[10px] text-[var(--ui-text-soft)] font-medium">{{ t('common.today') }}</span>
            </div>
          </div>

          <div v-if="getTasksByStatus(col.id).length === 0" class="min-h-28 rounded-xl border border-dashed border-[var(--ui-border-strong)] bg-[var(--ui-surface-strong)]/50 flex items-center justify-center">
            <EmptyState :title="t('common.noData')" :description="t('dashboard.dropTaskHere')" />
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

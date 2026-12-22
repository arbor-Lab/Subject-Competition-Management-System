<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getAllAppeals, handleAppeal, assignArbitrator, AppealResponse } from '@/api/appeal'
import { getUsers } from '@/api/user'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { Search, User, Timer, Document, Check, Close, MagicStick } from '@element-plus/icons-vue'
import { getUserDisplayName } from '@/utils/user'
import PageShell from '@/components/ui/PageShell.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import FormPanel from '@/components/ui/FormPanel.vue'

const { t } = useI18n()
const appeals = ref<AppealResponse[]>([])
const loading = ref(false)
const experts = ref<any[]>([])
const expertLoading = ref(false)

const handleDialogVisible = ref(false)
const currentAppeal = ref<AppealResponse | null>(null)
const handleForm = ref({
    status: 'RESOLVED',
    feedback: ''
})
const handleLoading = ref(false)

const assignDialogVisible = ref(false)
const assignForm = ref({
    arbitratorId: null as string | null
})
const assignLoading = ref(false)

const fetchAppeals = async () => {
    loading.value = true
    try {
        const data = await getAllAppeals()
        appeals.value = data
    } catch (e) {
        console.error(e)
    } finally {
        loading.value = false
    }
}

const fetchExperts = async () => {
    expertLoading.value = true
    try {
        const response: any = await getUsers({ size: 200 })
        experts.value = (response.content || []).filter((user: any) =>
          Array.isArray(user.roles) && user.roles.some((role: string) => role === 'ROLE_TEACHER' || role === 'ROLE_EXPERT')
        )
    } catch (e) {
        console.error(e)
    } finally {
        expertLoading.value = false
    }
}

const openHandleDialog = (appeal: AppealResponse) => {
    currentAppeal.value = appeal
    handleForm.value.status = 'RESOLVED'
    handleForm.value.feedback = appeal.adminFeedback || ''
    handleDialogVisible.value = true
}

const submitHandle = async () => {
    if (!currentAppeal.value) return
    handleLoading.value = true
    try {
        await handleAppeal(currentAppeal.value.id, handleForm.value.status, handleForm.value.feedback)
        ElMessage.success(t('common.success'))
        handleDialogVisible.value = false
        fetchAppeals()
    } catch (e) {
        console.error(e)
    } finally {
        handleLoading.value = false
    }
}

const openAssignDialog = (appeal: AppealResponse) => {
    currentAppeal.value = appeal
    assignForm.value.arbitratorId = appeal.arbitratorId || null
    assignDialogVisible.value = true
}

const submitAssign = async () => {
    if (!currentAppeal.value || !assignForm.value.arbitratorId) return
    assignLoading.value = true
    try {
        await assignArbitrator(currentAppeal.value.id, assignForm.value.arbitratorId)
        ElMessage.success(t('common.success'))
        assignDialogVisible.value = false
        fetchAppeals()
    } catch (e: any) {
        console.error(e)
        // If e is from request.ts, it might have a response with data.message
        const errorMsg = e.response?.data?.message || e.message || t('common.status.failed')
        ElMessage.error(errorMsg)
    } finally {
        assignLoading.value = false
    }
}

const getStatusType = (status: string) => {
    switch (status) {
        case 'PENDING': return 'warning'
        case 'PROCESSING': return 'primary'
        case 'RESOLVED': return 'success'
        case 'REJECTED': return 'danger'
        default: return 'info'
    }
}

const openFile = (url: string) => {
    window.open(url, '_blank')
}

onMounted(() => {
    fetchAppeals()
    fetchExperts()
})
</script>

<template>
  <PageShell
    :title="t('appeal.handleTitle')"
    :subtitle="t('appeal.manageSubtitle')"
    max-width="1320px"
  >
    <template #eyebrow>{{ t('nav.appealManagement') }}</template>
    <template #actions>
      <el-button @click="fetchAppeals" :icon="Timer">{{ t('common.refresh') }}</el-button>
    </template>

    <div class="ui-panel appeal-page__panel" v-loading="loading">
      <div class="ui-panel__body !p-0">
      <div class="ui-table-scroll">
      <el-table :data="appeals" stripe style="width: 100%">
        <template #empty>
          <div class="py-10">
            <EmptyState
              :title="t('common.noData')"
              :description="t('appeal.pending')"
              :icon="Document"
            />
          </div>
        </template>
        <el-table-column prop="workTitle" :label="t('work.title')" min-width="200" />
        <el-table-column prop="studentName" :label="t('team.member')" width="120" />
        <el-table-column prop="reason" :label="t('appeal.reason')" min-width="250" show-overflow-tooltip />
        <el-table-column prop="status" :label="t('common.statusLabel')" width="120">
          <template #default="{ row }">
            <StatusBadge :label="t(`appeal.status.${row.status}`)" :tone="row.status === 'RESOLVED' ? 'success' : (row.status === 'REJECTED' ? 'danger' : 'warning')" />
          </template>
        </el-table-column>
        <el-table-column prop="arbitratorName" :label="t('roles.expert')" width="120">
          <template #default="{ row }">
            <span v-if="row.arbitratorName" class="font-medium text-primary-600">{{ row.arbitratorName }}</span>
            <span v-else class="text-[var(--ui-text-soft)]">-</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('common.assign')" width="140" align="center">
          <template #default="{ row }">
            <div class="appeal-assign-cell">
              <el-button
                type="primary"
                size="small"
                class="appeal-action-button appeal-action-button--primary"
                :icon="MagicStick"
                @click="openAssignDialog(row)"
              >
                {{ t('common.assign') }}
              </el-button>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" :label="t('common.createTime')" width="180">
           <template #default="{ row }">
              <span class="text-sm text-[var(--ui-text-soft)]">{{ new Date(row.createTime).toLocaleString() }}</span>
           </template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" width="140" fixed="right" align="right">
          <template #default="{ row }">
            <div class="appeal-secondary-actions">
              <el-button 
                type="success" 
                size="small" 
                class="appeal-action-button appeal-action-button--success"
                :icon="Check"
                @click="openHandleDialog(row)"
              >
                {{ t('common.handle') }}
              </el-button>
              <el-button 
                v-if="row.fileUrl"
                type="info" 
                size="small" 
                class="appeal-action-button appeal-action-button--info"
                :icon="Document"
                @click="openFile(row.fileUrl)"
              >
                {{ t('common.view') }}
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
      </div>
      </div>
    </div>

    <!-- Handle Appeal Dialog -->
    <el-dialog v-model="handleDialogVisible" :title="t('appeal.handleTitle')" width="560px">
      <div class="ui-dialog-stack">
        <FormPanel v-if="currentAppeal">
          <template #header>
            <div class="ui-dialog-heading">
              <div>
                <h3 class="ui-dialog-title">{{ currentAppeal.workTitle }}</h3>
                <p class="ui-dialog-description">{{ currentAppeal.studentName }}</p>
              </div>
              <StatusBadge :label="t(`appeal.status.${currentAppeal.status}`)" :tone="currentAppeal.status === 'RESOLVED' ? 'success' : (currentAppeal.status === 'REJECTED' ? 'danger' : 'warning')" />
            </div>
          </template>
          <p class="ui-dialog-quote">"{{ currentAppeal.reason }}"</p>
        </FormPanel>

        <FormPanel>
          <template #header>
            <div>
              <h3 class="ui-dialog-title">{{ t('common.handle') }}</h3>
              <p class="ui-dialog-description">{{ t('appeal.feedback') }}</p>
            </div>
          </template>
          <el-form :model="handleForm" label-position="top">
            <el-form-item :label="t('common.statusLabel')">
              <el-radio-group v-model="handleForm.status">
                <el-radio label="RESOLVED">{{ t('appeal.status.RESOLVED') }}</el-radio>
                <el-radio label="REJECTED">{{ t('appeal.status.REJECTED') }}</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item :label="t('appeal.feedback')">
              <el-input 
                v-model="handleForm.feedback" 
                type="textarea" 
                :rows="4" 
                :placeholder="t('appeal.feedback')"
              />
            </el-form-item>
          </el-form>
        </FormPanel>
      </div>
      <template #footer>
        <span class="ui-dialog-actions ui-dialog-actions--end">
          <el-button @click="handleDialogVisible = false">{{ t('common.cancel') }}</el-button>
          <el-button type="primary" :loading="handleLoading" @click="submitHandle">
            {{ t('common.confirm') }}
          </el-button>
        </span>
      </template>
    </el-dialog>

    <!-- Assign Arbitrator Dialog -->
    <el-dialog v-model="assignDialogVisible" :title="t('common.assign')" width="440px">
      <FormPanel>
        <template #header>
          <div>
            <h3 class="ui-dialog-title">{{ t('common.assign') }}</h3>
            <p class="ui-dialog-description">{{ currentAppeal?.workTitle || t('work.title') }}</p>
          </div>
        </template>
        <el-form :model="assignForm" label-position="top">
          <el-form-item :label="t('roles.expert')">
            <el-select 
              v-model="assignForm.arbitratorId" 
              filterable 
              :placeholder="t('common.placeholder')"
              class="w-full"
            >
              <el-option 
                v-for="expert in experts" 
                :key="expert.uid" 
                :label="getUserDisplayName(expert)" 
                :value="expert.uid" 
              >
                <div class="flex justify-between items-center w-full">
                  <span>{{ getUserDisplayName(expert) }}</span>
                  <span class="text-xs text-[var(--ui-text-soft)] ml-4">{{ expert.college || expert.departmentName || '-' }}</span>
                </div>
              </el-option>
            </el-select>
          </el-form-item>
        </el-form>
      </FormPanel>
      <template #footer>
        <span class="ui-dialog-actions ui-dialog-actions--end">
          <el-button @click="assignDialogVisible = false">{{ t('common.cancel') }}</el-button>
          <el-button type="primary" :loading="assignLoading" @click="submitAssign">
            {{ t('common.confirm') }}
          </el-button>
        </span>
      </template>
    </el-dialog>
  </PageShell>
</template>

<style scoped>
.appeal-page__panel :deep(.el-table) {
  --el-table-border-color: var(--ui-border);
  --el-table-header-bg-color: rgba(148, 163, 184, 0.08);
  --el-table-row-hover-bg-color: rgba(99, 102, 241, 0.05);
}

:deep(.appeal-action-button.el-button) {
  border-radius: 999px;
  padding-inline: 0.8rem;
  font-weight: 600;
}

.appeal-assign-cell {
  display: flex;
  min-height: 54px;
  align-items: center;
  justify-content: center;
}

.appeal-secondary-actions {
  display: flex;
  min-height: 54px;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
  justify-content: center;
}

:deep(.appeal-action-button--primary.el-button) {
  border-color: color-mix(in srgb, var(--ui-primary) 26%, var(--ui-border));
  background: color-mix(in srgb, var(--ui-primary) 12%, var(--ui-mix-base));
  color: var(--ui-primary-strong);
}

:deep(.appeal-action-button--primary.el-button:hover) {
  border-color: color-mix(in srgb, var(--ui-primary) 42%, var(--ui-border));
  background: color-mix(in srgb, var(--ui-primary) 18%, var(--ui-mix-base));
  color: var(--ui-primary-strong);
}

:deep(.appeal-action-button--success.el-button) {
  border-color: var(--badge-success-border);
  background: var(--badge-success-bg);
  color: var(--badge-success-text);
}

:deep(.appeal-action-button--success.el-button:hover) {
  border-color: var(--badge-success-text);
  background: color-mix(in srgb, var(--badge-success-text) 20%, transparent);
  color: var(--badge-success-text);
}

:deep(.appeal-action-button--info.el-button) {
  border-color: var(--badge-primary-border);
  background: var(--badge-primary-bg);
  color: var(--badge-primary-text);
}

:deep(.appeal-action-button--info.el-button:hover) {
  border-color: var(--badge-primary-text);
  background: color-mix(in srgb, var(--badge-primary-text) 20%, transparent);
  color: var(--badge-primary-text);
}

</style>

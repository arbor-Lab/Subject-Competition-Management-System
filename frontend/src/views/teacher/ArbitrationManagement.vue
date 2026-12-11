<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getAssignedAppeals, submitArbitration, type AppealResponse } from '@/api/appeal'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { Timer, Document, Check } from '@element-plus/icons-vue'
import PageShell from '@/components/ui/PageShell.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import FormPanel from '@/components/ui/FormPanel.vue'

const { t } = useI18n()
const appeals = ref<AppealResponse[]>([])
const loading = ref(false)

const arbitrateDialogVisible = ref(false)
const currentAppeal = ref<AppealResponse | null>(null)
const arbitrateForm = ref({
    reason: ''
})
const arbitrateLoading = ref(false)

const fetchAppeals = async () => {
    loading.value = true
    try {
        appeals.value = await getAssignedAppeals()
    } catch (e) {
        console.error(e)
    } finally {
        loading.value = false
    }
}

const openArbitrateDialog = (appeal: AppealResponse) => {
    currentAppeal.value = appeal
    arbitrateForm.value.reason = ''
    arbitrateDialogVisible.value = true
}

const submitArbitrate = async () => {
    if (!currentAppeal.value || !arbitrateForm.value.reason) {
        ElMessage.warning(t('common.placeholder'))
        return
    }
    arbitrateLoading.value = true
    try {
        await submitArbitration(currentAppeal.value.id, arbitrateForm.value.reason)
        ElMessage.success(t('common.success'))
        arbitrateDialogVisible.value = false
        fetchAppeals()
    } catch (e: any) {
        console.error(e)
        ElMessage.error(e.response?.data?.message || e.message || t('common.status.failed'))
    } finally {
        arbitrateLoading.value = false
    }
}

const openFile = (url: string) => {
    window.open(url, '_blank')
}

onMounted(() => {
    fetchAppeals()
})
</script>

<template>
  <PageShell
    :title="t('appeal.arbitrateTitle')"
    :subtitle="t('appeal.arbitrateSubtitle')"
    max-width="1320px"
  >
    <template #eyebrow>{{ t('nav.arbitrationManagement') }}</template>
    <template #actions>
      <el-button @click="fetchAppeals" :icon="Timer">{{ t('common.refresh') }}</el-button>
    </template>

    <div class="ui-panel arbitration-page__panel" v-loading="loading">
      <div class="ui-panel__body !p-0">
      <el-table :data="appeals" stripe style="width: 100%">
        <template #empty>
          <div class="py-10">
            <EmptyState
              :title="t('common.noData')"
              :description="t('appeal.assignedToMe')"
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
        <el-table-column prop="createTime" :label="t('common.createTime')" width="180">
           <template #default="{ row }">
              <span class="text-sm text-[var(--ui-text-soft)]">{{ new Date(row.createTime).toLocaleString() }}</span>
           </template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" width="180" fixed="right">
          <template #default="{ row }">
            <div class="flex gap-2">
              <el-button 
                v-if="row.status === 'PROCESSING'"
                type="primary" 
                size="small" 
                link 
                :icon="Check"
                @click="openArbitrateDialog(row)"
              >
                {{ t('appeal.arbitrateAction') }}
              </el-button>
              <el-button 
                v-if="row.fileUrl"
                type="info" 
                size="small" 
                link 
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

    <!-- Arbitrate Appeal Dialog -->
    <el-dialog 
        v-model="arbitrateDialogVisible" 
        :title="t('appeal.arbitrateAction')" 
        width="600px"
    >
      <div class="ui-dialog-stack">
        <FormPanel v-if="currentAppeal">
          <template #header>
            <div class="ui-dialog-heading">
              <div>
                <h3 class="ui-dialog-title">{{ currentAppeal.workTitle }}</h3>
                <p class="ui-dialog-description">{{ t('appeal.reason') }}</p>
              </div>
              <StatusBadge :label="t(`appeal.status.${currentAppeal.status}`)" :tone="currentAppeal.status === 'RESOLVED' ? 'success' : (currentAppeal.status === 'REJECTED' ? 'danger' : 'warning')" />
            </div>
          </template>
          <p class="ui-dialog-quote">"{{ currentAppeal.reason }}"</p>
        </FormPanel>

        <FormPanel>
          <template #header>
            <div>
              <h3 class="ui-dialog-title">{{ t('appeal.arbitrateReason') }}</h3>
              <p class="ui-dialog-description">{{ t('appeal.arbitrateReasonPlaceholder') }}</p>
            </div>
          </template>
          <el-form :model="arbitrateForm" label-position="top">
            <el-form-item :label="t('appeal.arbitrateReason')" required>
              <el-input 
                v-model="arbitrateForm.reason" 
                type="textarea" 
                :rows="6" 
                :placeholder="t('appeal.arbitrateReasonPlaceholder')"
              />
            </el-form-item>
          </el-form>
        </FormPanel>
      </div>
      <template #footer>
        <span class="ui-dialog-actions ui-dialog-actions--end">
          <el-button @click="arbitrateDialogVisible = false" class="!rounded-full px-6">{{ t('common.cancel') }}</el-button>
          <el-button type="primary" :loading="arbitrateLoading" @click="submitArbitrate" class="!rounded-full px-6">
            {{ t('common.confirm') }}
          </el-button>
        </span>
      </template>
    </el-dialog>
  </PageShell>
</template>

<style scoped>
.arbitration-page__panel :deep(.el-table) {
    --el-table-border-color: var(--ui-border);
    --el-table-header-bg-color: rgba(148, 163, 184, 0.08);
    --el-table-row-hover-bg-color: rgba(99, 102, 241, 0.05);
}

</style>

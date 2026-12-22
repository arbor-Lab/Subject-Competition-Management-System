<template>
  <PageShell
    :title="t('admin.expertTag.title')"
    :subtitle="t('admin.expertTag.desc')"
    max-width="1280px"
  >
    <template #eyebrow>{{ t('nav.expertTagManagement') }}</template>

    <section class="ui-panel">
      <div class="ui-panel__body expert-tag-layout">
        <div class="expert-tag-toolbar">
          <el-radio-group v-model="activeView" size="small">
            <el-radio-button label="domain">{{ t('admin.expertTag.domainView') }}</el-radio-button>
            <el-radio-button label="capability">{{ t('admin.expertTag.capabilityView') }}</el-radio-button>
          </el-radio-group>

          <div class="expert-tag-toolbar__actions">
            <div class="expert-tag-header__stats">
              <StatusBadge :label="`${tags.length} ${t('admin.expertTag.domainUnit')}`" tone="primary" :dot="false" variant="outline" />
              <StatusBadge :label="`${capabilityRows.length} ${t('admin.expertTag.capabilityUnit')}`" tone="success" :dot="false" variant="outline" />
            </div>
            <el-input
              v-model="searchKeyword"
              :placeholder="t('admin.expertTag.searchPlaceholder')"
              clearable
              class="expert-tag-toolbar__search"
            />
            <el-button type="primary" :icon="Plus" @click="handleAdd">
              {{ t('admin.expertTag.addTag') }}
            </el-button>
          </div>
        </div>

        <div v-if="activeView === 'domain'" class="expert-tag-domain-view">
          <section class="ui-panel expert-tag-subpanel">
            <div class="ui-panel__header">
              <div>
                <h3 class="expert-tag-panel__title expert-tag-panel__title--section">{{ t('admin.expertTag.domainListTitle') }}</h3>
              </div>
            </div>
            <div class="ui-panel__body expert-tag-subpanel__body">
              <div class="ui-table-scroll">
              <el-table
                :data="filteredTags"
                v-loading="loading"
                row-key="id"
                highlight-current-row
                max-height="62vh"
                style="width: 100%"
                @current-change="handleSelectTag"
              >
                <template #empty>
                  <div class="py-10">
                    <EmptyState :title="t('common.noData')" :description="t('admin.expertTag.domainEmpty')" :icon="Plus" />
                  </div>
                </template>
                <el-table-column prop="name" :label="t('admin.expertTag.tagName')" min-width="200">
                  <template #default="{ row }">
                    <button type="button" class="expert-tag-row-anchor" @click="handleSelectTag(row)">
                      <span class="expert-tag-row-anchor__title">{{ row.name }}</span>
                    </button>
                  </template>
                </el-table-column>
                <el-table-column :label="t('admin.expertTag.relatedSkills')" min-width="280">
                  <template #default="{ row }">
                    <div class="expert-tag-preview">
                      <el-tag
                        v-for="skill in previewRelatedTags(row.relatedTags || [])"
                        :key="skill"
                        size="small"
                        effect="plain"
                      >
                        {{ skill }}
                      </el-tag>
                      <span v-if="(row.relatedTags?.length || 0) > previewLimit" class="expert-tag-preview__more">
                        +{{ (row.relatedTags?.length || 0) - previewLimit }}
                      </span>
                    </div>
                  </template>
                </el-table-column>
                <el-table-column :label="t('admin.expertTag.capabilityCount')" width="120" align="center">
                  <template #default="{ row }">
                    <StatusBadge :label="String(row.relatedTags?.length || 0)" tone="success" :dot="false" variant="outline" />
                  </template>
                </el-table-column>
              </el-table>
              </div>
            </div>
          </section>

          <aside class="expert-tag-detail">
            <section class="ui-panel expert-tag-subpanel expert-tag-detail__panel">
              <div v-if="selectedTag" class="ui-panel__header expert-tag-detail__header">
                <div class="expert-tag-detail__header-copy">
                  <h3 class="expert-tag-panel__title expert-tag-panel__title--section">{{ t('admin.expertTag.detailTitle') }}</h3>
                  <p class="expert-tag-detail__name">{{ selectedTag.name }}</p>
                </div>
                <div class="expert-tag-detail__actions">
                  <el-button class="expert-tag-action-btn" :icon="Edit" size="small" @click="handleEdit(selectedTag)">
                    {{ t('common.edit') }}
                  </el-button>
                  <el-button class="expert-tag-action-btn expert-tag-action-btn--danger" :icon="Delete" size="small" type="danger" plain @click="handleDelete(selectedTag)">
                    {{ t('common.delete') }}
                  </el-button>
                </div>
              </div>
              <div v-if="selectedTag" class="ui-panel__body expert-tag-detail__body">
                <div class="expert-tag-detail__overview">
                  <div class="expert-tag-detail__block expert-tag-detail__block--surface">
                    <p class="expert-tag-detail__label">{{ t('admin.expertTag.tagDesc') }}</p>
                    <p class="expert-tag-detail__text">
                      {{ selectedTag.description || t('admin.expertTag.noDescription') }}
                    </p>
                  </div>
                  <div class="expert-tag-detail__block expert-tag-detail__block--metric">
                    <p class="expert-tag-detail__label">{{ t('admin.expertTag.capabilityCount') }}</p>
                    <strong class="expert-tag-detail__metric-value">{{ selectedTag.relatedTags?.length || 0 }}</strong>
                    <p class="expert-tag-detail__metric-meta">
                      {{ selectedTag.relatedTags?.length || 0 }} {{ t('admin.expertTag.capabilityUnit') }}
                    </p>
                  </div>
                </div>
                <div class="expert-tag-detail__block">
                  <div class="expert-tag-detail__heading">
                    <p class="expert-tag-detail__label">{{ t('admin.expertTag.relatedSkills') }}</p>
                    <StatusBadge :label="String(selectedTag.relatedTags?.length || 0)" tone="success" :dot="false" variant="outline" />
                  </div>
                  <div v-if="selectedTag.relatedTags?.length" class="expert-tag-detail__tag-grid">
                    <div
                      v-for="skill in selectedTag.relatedTags"
                      :key="skill"
                      class="expert-tag-detail__tag-item"
                    >
                      {{ skill }}
                    </div>
                  </div>
                  <p v-else class="expert-tag-detail__empty">{{ t('admin.expertTag.noCapabilities') }}</p>
                </div>
              </div>
              <div v-else class="ui-panel__body">
                <EmptyState
                  :title="t('admin.expertTag.selectDomainTitle')"
                  :description="t('admin.expertTag.selectDomainDesc')"
                  :icon="Edit"
                />
              </div>
            </section>
          </aside>
        </div>

        <section v-else class="ui-panel expert-tag-subpanel">
          <div class="ui-panel__header">
            <div>
              <p class="expert-tag-panel__caption">{{ t('admin.expertTag.capabilityLibraryTitle') }}</p>
              <p class="expert-tag-panel__helper">{{ t('admin.expertTag.capabilityLibraryDesc') }}</p>
            </div>
            <StatusBadge :label="String(filteredCapabilityRows.length)" tone="success" :dot="false" variant="outline" />
          </div>
          <div class="ui-panel__body expert-tag-subpanel__body">
            <div class="ui-table-scroll">
            <el-table :data="filteredCapabilityRows" v-loading="loading" row-key="name" max-height="64vh" style="width: 100%">
              <template #empty>
                <div class="py-10">
                  <EmptyState :title="t('common.noData')" :description="t('admin.expertTag.capabilityEmpty')" :icon="Plus" />
                </div>
              </template>
              <el-table-column prop="name" :label="t('admin.expertTag.relatedSkills')" min-width="220" />
              <el-table-column :label="t('admin.expertTag.domainUnit')" min-width="260">
                <template #default="{ row }">
                  <div class="expert-tag-preview">
                    <el-tag v-for="domain in row.domains" :key="domain" size="small" effect="plain">
                      {{ domain }}
                    </el-tag>
                  </div>
                </template>
              </el-table-column>
              <el-table-column :label="t('admin.expertTag.referencedCount')" width="130" align="center">
                <template #default="{ row }">
                  <StatusBadge :label="String(row.domains.length)" tone="primary" :dot="false" variant="outline" />
                </template>
              </el-table-column>
              <el-table-column :label="t('common.operations')" width="150" fixed="right">
                <template #default="{ row }">
                  <el-button size="small" @click="jumpToDomain(row.domains[0])">
                    {{ t('common.view') }}
                  </el-button>
                </template>
              </el-table-column>
            </el-table>
            </div>
          </div>
        </section>
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? t('admin.expertTag.editTag') : t('admin.expertTag.addTag')"
      width="500px"
      destroy-on-close
    >
      <el-form :model="form" label-position="top">
        <el-form-item :label="t('admin.expertTag.tagName')" required>
          <el-input v-model="form.name" :placeholder="t('admin.expertTag.tagNamePlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('admin.expertTag.tagDesc')">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item :label="t('admin.expertTag.relatedSkills')">
          <el-select
            v-model="form.relatedTags"
            multiple
            filterable
            allow-create
            default-first-option
            :placeholder="t('admin.expertTag.relatedTagsPlaceholder')"
            class="w-full"
          >
            <template v-for="group in predefinedTags" :key="group.name">
              <el-option
                v-for="tag in group.tags"
                :key="tag"
                :label="tag"
                :value="tag"
              />
            </template>
          </el-select>
          <p class="text-xs text-neutral-400 mt-2">
            {{ t('admin.expertTag.relatedTagsTip') }}
          </p>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">
          {{ t('common.confirm') }}
        </el-button>
      </template>
    </el-dialog>
  </PageShell>
</template>

<script setup lang="ts">
import { ref, onMounted, reactive, computed, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { Plus, Edit, Delete } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'
import { getPredefinedTags } from '@/utils/tagUtils'
import PageShell from '@/components/ui/PageShell.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'

interface ExpertTag {
  id: number
  name: string
  description: string
  relatedTags: string[]
}

interface CapabilityRow {
  name: string
  domains: string[]
}

const { t } = useI18n()
const loading = ref(false)
const submitting = ref(false)
const dialogVisible = ref(false)
const tags = ref<ExpertTag[]>([])
const editingId = ref<number | null>(null)
const predefinedTags = computed(() => getPredefinedTags(t))
const activeView = ref<'domain' | 'capability'>('domain')
const searchKeyword = ref('')
const selectedTagId = ref<number | null>(null)
const previewLimit = 4

const form = reactive({
  name: '',
  description: '',
  relatedTags: [] as string[]
})

const normalizedKeyword = computed(() => searchKeyword.value.trim().toLowerCase())

const filteredTags = computed(() => {
  if (!normalizedKeyword.value) return tags.value
  return tags.value.filter(tag =>
    tag.name.toLowerCase().includes(normalizedKeyword.value) ||
    (tag.description || '').toLowerCase().includes(normalizedKeyword.value) ||
    (tag.relatedTags || []).some(skill => skill.toLowerCase().includes(normalizedKeyword.value))
  )
})

const selectedTag = computed(() => {
  const available = filteredTags.value
  if (!available.length) return null
  if (!selectedTagId.value) return available[0]
  return available.find(tag => tag.id === selectedTagId.value) || available[0]
})

const capabilityRows = computed<CapabilityRow[]>(() => {
  const usage = new Map<string, Set<string>>()
  tags.value.forEach(tag => {
    ;(tag.relatedTags || []).forEach(skill => {
      const key = skill.trim()
      if (!key) return
      if (!usage.has(key)) usage.set(key, new Set<string>())
      usage.get(key)?.add(tag.name)
    })
  })
  return Array.from(usage.entries())
    .map(([name, domains]) => ({ name, domains: Array.from(domains) }))
    .sort((a, b) => a.name.localeCompare(b.name, 'zh-Hans-CN'))
})

const filteredCapabilityRows = computed(() => {
  if (!normalizedKeyword.value) return capabilityRows.value
  return capabilityRows.value.filter(row =>
    row.name.toLowerCase().includes(normalizedKeyword.value) ||
    row.domains.some(domain => domain.toLowerCase().includes(normalizedKeyword.value))
  )
})

const syncSelection = () => {
  if (!filteredTags.value.length) {
    selectedTagId.value = null
    return
  }
  if (!selectedTagId.value || !filteredTags.value.some(tag => tag.id === selectedTagId.value)) {
    selectedTagId.value = filteredTags.value[0].id
  }
}

const fetchTags = async () => {
  loading.value = true
  try {
    const res = await request.get('/admin/expert-tags')
    tags.value = res as unknown as ExpertTag[]
    syncSelection()
  } catch (error: any) {
    ElMessage.error(error.message || t('admin.expertTag.fetchFailed'))
  } finally {
    loading.value = false
  }
}

const handleAdd = () => {
  editingId.value = null
  form.name = ''
  form.description = ''
  form.relatedTags = []
  dialogVisible.value = true
}

const handleEdit = (row: ExpertTag) => {
  editingId.value = row.id
  form.name = row.name
  form.description = row.description
  form.relatedTags = [...(row.relatedTags || [])]
  dialogVisible.value = true
}

const handleSelectTag = (row?: ExpertTag | null) => {
  if (!row) return
  selectedTagId.value = row.id
}

const jumpToDomain = (domainName?: string) => {
  if (!domainName) return
  const target = tags.value.find(tag => tag.name === domainName)
  if (!target) return
  activeView.value = 'domain'
  selectedTagId.value = target.id
}

const handleDelete = (row: ExpertTag) => {
  ElMessageBox.confirm(
    t('admin.expertTag.deleteConfirm'),
    t('common.warning'),
    { type: 'warning' }
  ).then(async () => {
    try {
      await request.delete(`/admin/expert-tags/${row.id}`)
      ElMessage.success(t('common.success'))
      await fetchTags()
    } catch (error: any) {
      ElMessage.error(error.message || t('admin.expertTag.operationFailed'))
    }
  })
}

const submitForm = async () => {
  if (!form.name) {
    ElMessage.warning(t('admin.expertTag.tagNamePlaceholder'))
    return
  }

  submitting.value = true
  try {
    if (editingId.value) {
      await request.put(`/admin/expert-tags/${editingId.value}`, form)
      selectedTagId.value = editingId.value
    } else {
      await request.post('/admin/expert-tags', form)
    }
    ElMessage.success(t('common.success'))
    dialogVisible.value = false
    await fetchTags()
  } catch (error: any) {
    ElMessage.error(error.message || t('admin.expertTag.operationFailed'))
  } finally {
    submitting.value = false
  }
}

const previewRelatedTags = (items: string[]) => items.slice(0, previewLimit)

watch(searchKeyword, syncSelection)

onMounted(fetchTags)
</script>

<style scoped>
.expert-tag-layout {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.expert-tag-header__stats {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.expert-tag-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.expert-tag-toolbar :deep(.el-radio-group) {
  display: inline-flex;
}

.expert-tag-toolbar :deep(.el-radio-button__inner) {
  min-height: 44px;
  padding: 0 22px;
  font-size: 0.98rem;
  font-weight: 700;
  line-height: 42px;
  border-radius: 999px;
}

.expert-tag-toolbar__actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-left: auto;
  justify-content: flex-end;
}

.expert-tag-toolbar :deep(.el-button),
.expert-tag-detail__actions :deep(.el-button) {
  min-height: 38px;
  padding: 0 16px;
  border-radius: 999px;
  font-weight: 600;
  box-shadow: none;
}

.expert-tag-toolbar__search {
  width: min(320px, 100%);
}

.expert-tag-domain-view {
  display: grid;
  gap: 20px;
  grid-template-columns: minmax(0, 1.24fr) minmax(380px, 0.94fr);
}

.expert-tag-subpanel {
  min-height: 0;
}

.expert-tag-subpanel__body {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.expert-tag-panel__caption {
  margin: 0;
  font-size: 0.76rem;
  font-weight: 700;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--ui-primary-strong);
  font-family: inherit;
}

.expert-tag-panel__title {
  margin: 10px 0 0;
  font-size: 1.25rem;
  line-height: 1.35;
  font-weight: 700;
  color: var(--ui-text);
  font-family: inherit;
}

.expert-tag-panel__title--section {
  margin-top: 8px;
  font-size: 1.45rem;
  line-height: 1.25;
}

.expert-tag-panel__helper {
  margin: 6px 0 0;
  max-width: 40rem;
  color: var(--ui-text-soft);
  font-size: 0.92rem;
  line-height: 1.65;
  font-family: inherit;
}

.expert-tag-row-anchor {
  display: flex;
  width: 100%;
  flex-direction: column;
  gap: 0;
  text-align: left;
  padding: 4px 0;
  font-family: inherit;
}

.expert-tag-row-anchor__title {
  color: var(--ui-text);
  font-weight: 700;
  font-size: 0.97rem;
  line-height: 1.45;
  font-family: inherit;
}

.expert-tag-preview {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.expert-tag-preview__more {
  display: inline-flex;
  align-items: center;
  padding: 0 8px;
  border-radius: 999px;
  background: color-mix(in srgb, var(--ui-primary) 12%, transparent);
  color: var(--ui-primary);
  font-size: 0.75rem;
  font-weight: 700;
}

.expert-tag-detail {
  position: relative;
}

.expert-tag-detail__panel {
  position: sticky;
  top: 92px;
}

.expert-tag-detail__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}

.expert-tag-detail__header-copy {
  flex: 1 1 auto;
  min-width: 0;
}

.expert-tag-detail__name {
  margin: 6px 0 0;
  color: var(--ui-text-soft);
  font-size: 0.98rem;
  line-height: 1.55;
  font-weight: 500;
  font-family: inherit;
}

.expert-tag-detail__actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-left: auto;
  justify-content: flex-end;
  align-self: flex-start;
}

.expert-tag-action-btn {
  border-color: color-mix(in srgb, var(--ui-primary) 14%, var(--ui-border));
  background: color-mix(in srgb, var(--ui-primary) 6%, var(--ui-surface-strong));
  color: var(--ui-primary-strong);
}

.expert-tag-action-btn:hover,
.expert-tag-action-btn:focus-visible {
  border-color: color-mix(in srgb, var(--ui-primary) 22%, var(--ui-border-strong));
  background: color-mix(in srgb, var(--ui-primary) 11%, var(--ui-surface-strong));
  color: var(--ui-primary-strong);
}

.expert-tag-action-btn--danger {
  border-color: var(--badge-danger-border);
  background: var(--badge-danger-bg);
  color: var(--badge-danger-text);
}

.expert-tag-action-btn--danger:hover,
.expert-tag-action-btn--danger:focus-visible {
  border-color: var(--badge-danger-text);
  background: color-mix(in srgb, var(--badge-danger-text) 20%, transparent);
  color: var(--badge-danger-text);
}

.expert-tag-detail__body {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.expert-tag-detail__overview {
  display: grid;
  gap: 14px;
  grid-template-columns: minmax(0, 1.45fr) minmax(180px, 0.7fr);
}

.expert-tag-detail__block {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.expert-tag-detail__block--surface,
.expert-tag-detail__block--metric {
  min-height: 100%;
  padding: 18px 20px;
  border: 1px solid var(--ui-border);
  border-radius: 18px;
  background:
    linear-gradient(180deg, color-mix(in srgb, var(--ui-surface-strong) 96%, transparent) 0%, var(--ui-surface-soft) 100%);
}

.expert-tag-detail__block--metric {
  justify-content: center;
  gap: 6px;
  background:
    linear-gradient(180deg, color-mix(in srgb, var(--ui-primary) 6%, var(--ui-surface-strong)) 0%, var(--ui-surface-soft) 100%);
}

.expert-tag-detail__heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.expert-tag-detail__label {
  margin: 0;
  font-size: 0.78rem;
  font-weight: 700;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--ui-text-soft);
  font-family: inherit;
}

.expert-tag-detail__text,
.expert-tag-detail__empty {
  margin: 0;
  color: var(--ui-text);
  line-height: 1.7;
  font-family: inherit;
}

.expert-tag-detail__metric-value {
  color: var(--ui-text);
  font-size: clamp(2rem, 3vw, 2.75rem);
  line-height: 1;
  font-weight: 700;
  font-family: inherit;
}

.expert-tag-detail__metric-meta {
  margin: 0;
  color: var(--ui-text-soft);
  font-size: 0.88rem;
  line-height: 1.5;
  font-family: inherit;
}

.expert-tag-detail__empty {
  color: var(--ui-text-soft);
}

.expert-tag-detail__tag-grid {
  display: grid;
  gap: 10px;
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.expert-tag-detail__tag-item {
  display: flex;
  min-height: 44px;
  align-items: center;
  padding: 10px 14px;
  border: 1px solid color-mix(in srgb, var(--ui-primary) 12%, var(--ui-border));
  border-radius: 14px;
  background: color-mix(in srgb, var(--ui-primary) 5%, var(--ui-surface-strong));
  color: var(--ui-text);
  font-size: 0.92rem;
  line-height: 1.45;
  font-weight: 600;
  font-family: inherit;
}

@media (max-width: 1100px) {
  .expert-tag-domain-view {
    grid-template-columns: 1fr;
  }

  .expert-tag-detail__panel {
    position: static;
  }

  .expert-tag-detail__overview {
    grid-template-columns: 1fr;
  }

  .expert-tag-detail__tag-grid {
    grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
  }
}

@media (max-width: 900px) {
  .expert-tag-toolbar {
    flex-direction: column;
    align-items: stretch;
  }

  .expert-tag-toolbar__actions,
  .expert-tag-header__stats,
  .expert-tag-detail__actions {
    width: 100%;
    justify-content: flex-start;
    margin-left: 0;
  }

  .expert-tag-toolbar__search {
    width: 100%;
  }

  .expert-tag-detail__header {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>

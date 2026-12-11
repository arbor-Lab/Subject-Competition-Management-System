<script setup lang="ts">
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Plus, Refresh, Delete, Edit, Upload, UploadFilled, More, Key, User, Filter } from '@element-plus/icons-vue'
import request from '@/utils/request'
import { getTagBootstrap, type DomainWithCapabilities, type TagLite } from '@/api/tags'
import { useAuthStore } from '@/stores/auth'
import { getAvatarUrl, getRoleColorClass, getUserDisplayName, getUserDisplayUid } from '@/utils/user'
import { useI18n } from 'vue-i18n'
import PageShell from '@/components/ui/PageShell.vue'
import PageSection from '@/components/ui/PageSection.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import FormPanel from '@/components/ui/FormPanel.vue'
import TagList from '@/components/ui/TagList.vue'
import CapabilityDomainPicker from '@/components/ui/CapabilityDomainPicker.vue'

const { t } = useI18n()
const authStore = useAuthStore()
const loading = ref(false)
const users = ref([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(10)
const importDialogVisible = ref(false)

const uploadHeaders = computed(() => ({
  Authorization: `Bearer ${authStore.user?.token}`
}))

const handleImportSuccess = (response: any) => {
  ElMessage.success(response || t('admin.userManage.importSuccess'))
  importDialogVisible.value = false
  fetchUsers()
}

const handleImportError = (error: any) => {
  console.error('Import error:', error)
  ElMessage.error(t('admin.userManage.importError') + ': ' + (error.message || 'Unknown error'))
}

const searchForm = reactive({
  uid: '',
  role: '',
  status: ''
})

const dialogVisible = ref(false)
const dialogType = ref<'create' | 'edit'>('create')
const userForm = reactive({
  uid: '',
  password: '',
  email: '',
  phone: '',
  nickname: '',
  roles: [] as string[],
  status: 1,
  // Profile fields
  realName: '',
  college: '',
  major: '',
  title: '',
  affiliation: '',
  departmentId: null as number | null,
  expertTagIds: [] as number[],
  selectedCapabilityIds: [] as number[],
  reviewDomainIds: [] as number[]
})

const departments = ref<any[]>([])
const domainOptions = ref<TagLite[]>([])
const capabilityDomainMappings = ref<DomainWithCapabilities[]>([])

const fetchMetadata = async () => {
    try {
        const [deptRes, tagBootstrap] = await Promise.all([
            request.get('/metadata/departments'),
            getTagBootstrap()
        ])
        departments.value = deptRes as unknown as any[]
        domainOptions.value = tagBootstrap.domains || []
        capabilityDomainMappings.value = tagBootstrap.domainMappings || []
    } catch (error) {
        console.error('Failed to fetch metadata', error)
    }
}

const selectedRole = computed({
  get: () => userForm.roles && userForm.roles.length > 0 ? userForm.roles[0] : '',
  set: (val) => {
    userForm.roles = val ? [val] : []
  }
})

const rules = computed(() => {
  const commonRules = {
    email: [
      { type: 'email', message: t('common.emailInvalid'), trigger: ['blur', 'change'] }
    ]
  }

  if (selectedRole.value === 'ROLE_STUDENT') {
    return {
      ...commonRules,
      uid: [
        { required: true, message: t('admin.userManage.idPlaceholder'), trigger: 'blur' },
        { pattern: /^[0-9]{10}$/, message: t('admin.userManage.idPlaceholder'), trigger: 'blur' }
      ],
      password: [
        { required: dialogType.value === 'create', message: t('admin.userManage.pwdPlaceholder'), trigger: 'blur' },
        { min: 6, max: 40, message: t('admin.userManage.resetPwdError'), trigger: 'blur' }
      ],
      realName: [{ required: true, message: t('admin.userManage.namePlaceholder'), trigger: 'blur' }],
      college: [{ required: true, message: t('admin.userManage.collegePlaceholder'), trigger: 'blur' }],
      major: [{ required: true, message: t('admin.userManage.majorPlaceholder'), trigger: 'blur' }]
    }
  } else if (selectedRole.value === 'ROLE_TEACHER') {
    return {
      ...commonRules,
      uid: [
        { required: true, message: t('admin.userManage.idPlaceholder'), trigger: 'blur' },
        { pattern: /^[0-9]{10}$/, message: t('admin.userManage.idPlaceholder'), trigger: 'blur' }
      ],
      password: [
        { required: dialogType.value === 'create', message: t('admin.userManage.pwdPlaceholder'), trigger: 'blur' },
        { min: 6, max: 40, message: t('admin.userManage.resetPwdError'), trigger: 'blur' }
      ],
      realName: [{ required: true, message: t('admin.userManage.namePlaceholder'), trigger: 'blur' }],
      college: [{ required: true, message: t('admin.userManage.collegePlaceholder'), trigger: 'blur' }],
      title: [{ required: true, message: t('admin.userManage.titlePlaceholder'), trigger: 'blur' }]
    }
  } else if (selectedRole.value === 'ROLE_DEPT_ADMIN') {
    return {
      ...commonRules,
      uid: [
        { required: true, message: t('admin.userManage.idPlaceholder'), trigger: 'blur' },
        { pattern: /^[0-9]{10}$/, message: t('admin.userManage.idPlaceholder'), trigger: 'blur' }
      ],
      password: [
        { required: dialogType.value === 'create', message: t('admin.userManage.pwdPlaceholder'), trigger: 'blur' },
        { min: 6, max: 40, message: t('admin.userManage.resetPwdError'), trigger: 'blur' }
      ],
      realName: [{ required: true, message: t('admin.userManage.namePlaceholder'), trigger: 'blur' }],
      departmentId: [{ required: true, message: t('admin.userManage.deptPlaceholder'), trigger: 'change' }]
    }
  } else if (selectedRole.value === 'ROLE_EXPERT') {
    return {
      ...commonRules,
      uid: [
        { required: true, message: t('admin.userManage.idPlaceholder'), trigger: 'blur' }
      ],
      password: [
        { required: dialogType.value === 'create', message: t('admin.userManage.pwdPlaceholder'), trigger: 'blur' },
        { min: 6, max: 40, message: t('admin.userManage.resetPwdError'), trigger: 'blur' }
      ],
      realName: [{ required: true, message: t('admin.userManage.namePlaceholder'), trigger: 'blur' }],
      affiliation: [{ required: true, message: t('admin.userManage.affiliationPlaceholder'), trigger: 'blur' }]
    }
  } else {
    // Admin or default
    return {
      ...commonRules,
      uid: [
        { required: true, message: t('admin.userManage.idPlaceholder'), trigger: 'blur' },
        { pattern: /^[0-9]{10}$/, message: t('admin.userManage.idPlaceholder'), trigger: 'blur' }
      ],
      password: [
        { required: dialogType.value === 'create', message: t('admin.userManage.pwdPlaceholder'), trigger: 'blur' },
        { min: 6, max: 40, message: t('admin.userManage.resetPwdError'), trigger: 'blur' }
      ]
    }
  }
})

const formRef = ref()

const fetchUsers = async () => {
  loading.value = true
  try {
    const params = {
      page: currentPage.value - 1,
      size: pageSize.value,
      uid: searchForm.uid || undefined,
      role: searchForm.role || undefined,
      status: (searchForm.status === '' || searchForm.status === null) ? undefined : searchForm.status
    }
    const response: any = await request.get('/admin/users', { params })
    if (response && response.content) {
      users.value = response.content
      total.value = response.totalElements
    } else {
      users.value = []
      total.value = 0
    }
  } catch (error: any) {
    ElMessage.error(error.message || t('common.status.failed'))
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  currentPage.value = 1
  fetchUsers()
}

const handleReset = () => {
  searchForm.uid = ''
  searchForm.role = ''
  searchForm.status = ''
  handleSearch()
}

const handleCreate = () => {
  dialogType.value = 'create'
  resetUserForm()
  dialogVisible.value = true
}

const handleEdit = (row: any) => {
  dialogType.value = 'edit'
  Object.assign(userForm, row)
  userForm.password = '' // Don't show password
  
  if (row.profile) {
    userForm.realName = row.profile.realName
    userForm.college = row.profile.college
    userForm.major = row.profile.major
    userForm.title = row.profile.title
    userForm.affiliation = row.profile.affiliation
  }
  
  // Set department/tag ids from nested objects if they exist
  if (row.department) {
    userForm.departmentId = row.department.id
  }
  userForm.selectedCapabilityIds = row.selectedCapabilities?.map((tag: any) => tag.id) || []
  userForm.reviewDomainIds = row.reviewDomains?.map((tag: any) => tag.id) || []
  userForm.expertTagIds = row.expertTags?.map((tag: any) => tag.id) || userForm.reviewDomainIds
  
  dialogVisible.value = true
}

const resetUserForm = () => {
  userForm.uid = ''
  userForm.password = ''
  userForm.email = ''
  userForm.phone = ''
  userForm.nickname = ''
  userForm.roles = ['ROLE_STUDENT'] // Default to student
  userForm.status = 1
  userForm.realName = ''
  userForm.college = ''
  userForm.major = ''
  userForm.title = ''
  userForm.affiliation = ''
  userForm.departmentId = null
  userForm.expertTagIds = []
  userForm.selectedCapabilityIds = []
  userForm.reviewDomainIds = []
}

const handleSubmit = async () => {
  if (!formRef.value) return
  await formRef.value.validate(async (valid: boolean) => {
    if (valid) {
      try {
        const payload: any = {
          ...userForm,
          selectedCapabilityIds: selectedRole.value === 'ROLE_STUDENT' ? userForm.selectedCapabilityIds : [],
          reviewDomainIds: (selectedRole.value === 'ROLE_TEACHER' || selectedRole.value === 'ROLE_EXPERT')
            ? userForm.reviewDomainIds
            : []
        }
        if (selectedRole.value !== 'ROLE_TEACHER' && selectedRole.value !== 'ROLE_EXPERT') {
          payload.expertTagIds = []
        } else {
          payload.expertTagIds = userForm.reviewDomainIds
        }
        if (dialogType.value === 'create') {
          await request.post('/admin/users', payload)
          ElMessage.success(t('common.status.success'))
        } else {
          await request.put(`/admin/users/${userForm.uid}`, payload)
          ElMessage.success(t('common.status.success'))
          
          // 如果修改的是当前登录用户，同步更新 authStore 中的状态
          if (userForm.uid === authStore.user?.uid) {
            await authStore.fetchProfile()
          }
        }
        dialogVisible.value = false
        fetchUsers()
      } catch (error: any) {
        ElMessage.error(error.message || t('common.status.failed'))
      }
    }
  })
}

const handleDelete = (row: any) => {
  ElMessageBox.confirm(
    t('admin.userManage.deleteConfirm'),
    t('common.warning'),
    {
      confirmButtonText: t('common.confirm'),
      cancelButtonText: t('common.cancel'),
      type: 'warning',
    }
  ).then(async () => {
    try {
      await request.delete(`/admin/users/${row.uid}`)
      ElMessage.success(t('common.status.success'))
      fetchUsers()
    } catch (error) {
      ElMessage.error(t('common.status.failed'))
    }
  })
}

const handleResetPassword = (row: any) => {
  ElMessageBox.prompt(t('admin.userManage.resetPwdPrompt'), t('admin.userManage.resetPassword'), {
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel'),
    inputPattern: /^.{6,}$/,
    inputErrorMessage: t('admin.userManage.resetPwdError')
  }).then(async ({ value }) => {
    try {
      await request.post(`/admin/users/${row.uid}/reset-password`, { password: value })
      ElMessage.success(t('common.status.success'))
    } catch (error) {
      ElMessage.error(t('common.status.failed'))
    }
  })
}

const handleStatusToggle = async (row: any) => {
  const newStatus = row.status === 1 ? 0 : 1
  const actionText = newStatus === 1 ? t('admin.userManage.activate') : t('admin.userManage.freeze')
  
  try {
    await request.put(`/admin/users/${row.uid}`, { status: newStatus })
    ElMessage.success(`${actionText}${t('common.status.success')}`)
    fetchUsers()
    
    // 如果修改的是当前登录用户，同步更新 authStore 中的状态
    if (row.uid === authStore.user?.uid) {
      await authStore.fetchProfile()
    }
  } catch (error: any) {
    ElMessage.error(`${actionText}${t('common.status.failed')}: ` + (error.message || 'Unknown error'))
  }
}

const getRoleTagType = (role: string) => {
  switch (role) {
    case 'ROLE_ADMIN': return 'danger'
    case 'ROLE_DEPT_ADMIN': return 'success'
    case 'ROLE_TEACHER': return 'warning'
    case 'ROLE_EXPERT': return 'warning'
    case 'ROLE_STUDENT': return 'info'
    default: return 'info'
  }
}

const getRoleLabel = (role: string) => {
  switch (role) {
    case 'ROLE_ADMIN': return t('admin.userManage.admin')
    case 'ROLE_DEPT_ADMIN': return t('admin.userManage.dept_admin')
    case 'ROLE_TEACHER': return t('admin.userManage.teacher')
    case 'ROLE_EXPERT': return t('admin.userManage.expert')
    case 'ROLE_STUDENT': return t('admin.userManage.student')
    default: return role
  }
}

const formatDate = (date: any) => {
  if (!date) return '-'
  const d = new Date(date)
  return d.toLocaleString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit'
  })
}

const getUserTagLabels = (user: any) => {
  if (user?.selectedCapabilities?.length) {
    return user.selectedCapabilities.map((tag: any) => tag?.name || tag).filter(Boolean)
  }
  if (user?.reviewDomains?.length) {
    return user.reviewDomains.map((tag: any) => tag?.name || tag).filter(Boolean)
  }
  if (user?.tagProfile?.selectedCapabilities?.length) {
    return user.tagProfile.selectedCapabilities.map((tag: any) => tag?.name || tag).filter(Boolean)
  }
  if (user?.tagProfile?.reviewDomains?.length) {
    return user.tagProfile.reviewDomains.map((tag: any) => tag?.name || tag).filter(Boolean)
  }
  if (user?.expertTags?.length) {
    return user.expertTags.map((tag: any) => tag?.name || tag).filter(Boolean)
  }
  return user?.skillTags || []
}

const getUserTagLabel = (user: any) => {
  if (user?.roles?.includes('ROLE_STUDENT')) {
    return t('profile.skillTags')
  }
  if (user?.roles?.includes('ROLE_TEACHER') || user?.roles?.includes('ROLE_EXPERT')) {
    return t('competition.expertTags')
  }
  return t('profile.skillTags')
}

const getUidLabel = computed(() => {
  if (selectedRole.value === 'ROLE_STUDENT') return t('admin.userManage.studentId')
  if (selectedRole.value === 'ROLE_TEACHER') return t('admin.userManage.teacherId')
  return t('admin.userManage.uid')
})

const getUidPlaceholder = computed(() => {
  if (selectedRole.value === 'ROLE_STUDENT' || selectedRole.value === 'ROLE_TEACHER') {
    return t('admin.userManage.idPlaceholder')
  }
  return t('admin.userManage.uid')
})

const roleOptions = computed(() => [
  { value: 'ROLE_STUDENT', label: t('admin.userManage.student') },
  { value: 'ROLE_TEACHER', label: t('admin.userManage.teacher') },
  { value: 'ROLE_EXPERT', label: t('admin.userManage.expert') },
  { value: 'ROLE_DEPT_ADMIN', label: t('admin.userManage.dept_admin') },
  { value: 'ROLE_ADMIN', label: t('admin.userManage.admin') }
])

onMounted(() => {
  fetchUsers()
  fetchMetadata()
})
</script>

<template>
  <PageShell :title="t('admin.userManage.pageTitle')" max-width="1320px">
    <template #eyebrow>{{ t('nav.userManagement') }}</template>

    <div class="user-management-page space-y-6">
      <PageSection :title="t('common.search')" :description="t('admin.userManage.searchUser')" :surface="false">
        <div class="ui-panel">
          <div class="ui-panel__body">
            <el-form :model="searchForm" class="user-management-page__search-form">
              <el-form-item :label="t('admin.userManage.uid')">
                <el-input
                  v-model="searchForm.uid"
                  :placeholder="t('admin.userManage.searchUser')"
                  clearable
                  @keyup.enter="handleSearch"
                >
                  <template #prefix>
                    <el-icon><Search /></el-icon>
                  </template>
                </el-input>
              </el-form-item>
              <el-form-item :label="t('admin.userManage.role')">
                <el-select v-model="searchForm.role" :placeholder="t('admin.userManage.searchRole')" clearable>
                  <template #prefix>
                    <el-icon><Filter /></el-icon>
                  </template>
                  <el-option :label="t('admin.userManage.admin')" value="ROLE_ADMIN" />
                  <el-option :label="t('admin.userManage.teacher')" value="ROLE_TEACHER" />
                  <el-option :label="t('admin.userManage.expert')" value="ROLE_EXPERT" />
                  <el-option :label="t('admin.userManage.student')" value="ROLE_STUDENT" />
                  <el-option :label="t('admin.userManage.dept_admin')" value="ROLE_DEPT_ADMIN" />
                </el-select>
              </el-form-item>
              <el-form-item :label="t('admin.userManage.status')">
                <el-select v-model="searchForm.status" :placeholder="t('admin.userManage.searchStatus')" clearable>
                  <el-option :label="t('admin.userManage.active')" :value="1" />
                  <el-option :label="t('admin.userManage.frozen')" :value="0" />
                </el-select>
              </el-form-item>
              <div class="user-management-page__search-actions">
                <el-button type="primary" :icon="Search" class="user-management-page__primary-button" @click="handleSearch">{{ t('common.search') }}</el-button>
                <el-button :icon="Refresh" @click="handleReset">{{ t('common.reset') }}</el-button>
              </div>
            </el-form>
          </div>
        </div>
      </PageSection>

      <PageSection :title="t('admin.userManage.pageTitle')" :surface="false">
        <template #toolbar>
          <div class="flex items-center gap-3">
            <el-button type="success" :icon="Upload" @click="importDialogVisible = true">
              {{ t('admin.userManage.import') }}
            </el-button>
            <el-button type="primary" :icon="Plus" @click="handleCreate">
              {{ t('admin.userManage.create') }}
            </el-button>
          </div>
        </template>
        <div class="ui-panel user-management-page__table-panel">
          <div class="ui-panel__body user-management-page__table-body">
            <el-table
              v-loading="loading"
              :data="users"
              style="width: 100%"
              stripe
              row-class-name="user-table-row"
              header-cell-class-name="user-table-header"
            >
              <template #empty>
                <div class="py-10">
                  <EmptyState :title="t('common.noData')" :description="t('admin.userManage.searchUser')" :icon="User" />
                </div>
              </template>

              <el-table-column prop="uid" label="UID" width="120" align="center" />

              <el-table-column :label="t('profile.avatar')" width="100" align="center">
                <template #default="scope">
                  <el-avatar
                    :size="44"
                    :src="getAvatarUrl(scope.row.avatar)"
                    :class="[getRoleColorClass(scope.row.roles), 'shadow-sm border-2 border-white']"
                  />
                </template>
              </el-table-column>

              <el-table-column prop="uid" :label="t('admin.userManage.uid')" min-width="140">
                <template #default="scope">
                  <div class="font-semibold text-[var(--ui-text)]">{{ getUserDisplayUid(scope.row) }}</div>
                  <div class="text-xs text-[var(--ui-text-soft)]">{{ getUserDisplayName(scope.row) || '-' }}</div>
                </template>
              </el-table-column>

              <el-table-column prop="email" :label="t('admin.userManage.email')" min-width="180" show-overflow-tooltip />

              <el-table-column :label="t('admin.userManage.role')" min-width="160">
                <template #default="scope">
                  <div class="flex flex-wrap gap-1.5">
                    <el-tag
                      v-for="role in scope.row.roles"
                      :key="role"
                      size="small"
                      effect="light"
                      :type="getRoleTagType(role)"
                      round
                    >
                      {{ getRoleLabel(role) }}
                    </el-tag>
                  </div>
                </template>
              </el-table-column>

              <el-table-column :label="t('admin.userManage.tagProfile')" min-width="220">
                <template #default="scope">
                  <div v-if="getUserTagLabels(scope.row).length" class="space-y-1.5">
                    <div class="text-[11px] font-semibold text-[var(--ui-text-soft)]">
                      {{ getUserTagLabel(scope.row) }}
                    </div>
                    <TagList :items="getUserTagLabels(scope.row)" :limit="3" />
                  </div>
                  <span v-else class="text-sm text-[var(--ui-text-soft)]">-</span>
                </template>
              </el-table-column>

              <el-table-column :label="t('admin.userManage.status')" width="120" align="center">
                <template #default="scope">
                  <StatusBadge
                    :label="scope.row.status === 1 ? t('admin.userManage.active') : t('admin.userManage.frozen')"
                    :tone="scope.row.status === 1 ? 'success' : 'danger'"
                  />
                </template>
              </el-table-column>

              <el-table-column :label="t('admin.userManage.createTime')" width="170" align="center">
                <template #default="scope">
                  <span class="text-sm text-[var(--ui-text-soft)]">
                    {{ formatDate(scope.row.createTime) }}
                  </span>
                </template>
              </el-table-column>

              <el-table-column :label="t('admin.userManage.actions')" width="220" align="center">
                <template #default="scope">
                  <div class="flex justify-center items-center gap-2">
                    <el-button
                      type="primary"
                      link
                      :icon="Edit"
                      @click="handleEdit(scope.row)"
                    >
                      {{ t('common.edit') }}
                    </el-button>

                    <el-divider direction="vertical" />

                    <el-button
                      :type="scope.row.status === 1 ? 'warning' : 'success'"
                      link
                      @click="handleStatusToggle(scope.row)"
                    >
                      {{ scope.row.status === 1 ? t('admin.userManage.freeze') : t('admin.userManage.activate') }}
                    </el-button>

                    <el-divider direction="vertical" />

                    <el-dropdown trigger="click">
                      <el-button type="info" link :icon="More">更多</el-button>
                      <template #dropdown>
                        <el-dropdown-menu>
                          <el-dropdown-item :icon="Key" @click="handleResetPassword(scope.row)">
                            {{ t('admin.userManage.resetPassword') }}
                          </el-dropdown-item>
                          <el-dropdown-item divided type="danger" :icon="Delete" @click="handleDelete(scope.row)" class="!text-danger">
                            {{ t('common.delete') }}
                          </el-dropdown-item>
                        </el-dropdown-menu>
                      </template>
                    </el-dropdown>
                  </div>
                </template>
              </el-table-column>
            </el-table>

            <div class="user-management-page__pagination">
              <span class="text-sm text-[var(--ui-text-soft)]">
                {{ users.length }} / {{ total }}
              </span>
              <el-pagination
                v-model:current-page="currentPage"
                v-model:page-size="pageSize"
                :page-sizes="[10, 20, 50, 100]"
                layout="total, sizes, prev, pager, next, jumper"
                :total="total"
                background
                @size-change="fetchUsers"
                @current-change="fetchUsers"
              />
            </div>
          </div>
        </div>
      </PageSection>
    </div>

    <!-- Import Dialog -->
    <el-dialog 
      v-model="importDialogVisible" 
      :title="t('admin.userManage.importTitle')" 
      width="500px"
      destroy-on-close
      class="rounded-dialog"
    >
      <div class="user-import-dialog">
        <FormPanel>
          <template #header>
            <div>
              <h3 class="user-dialog-section__title">{{ t('admin.userManage.importTitle') }}</h3>
              <p class="user-dialog-section__description">{{ t('admin.userManage.importTip') }}</p>
            </div>
          </template>

          <div class="user-import-dialog__body">
            <el-upload
              class="user-import-upload"
              drag
              action="/api/admin/users/import"
              :headers="uploadHeaders"
              :on-success="handleImportSuccess"
              :on-error="handleImportError"
              accept=".csv"
              :show-file-list="false"
            >
              <el-icon class="el-icon--upload text-primary"><upload-filled /></el-icon>
              <div class="el-upload__text" v-html="t('admin.userManage.importDrag')"></div>
            </el-upload>

            <div class="user-import-dialog__footer">
              <StatusBadge label="CSV" tone="primary" :dot="false" variant="outline" />
            </div>
          </div>
        </FormPanel>
      </div>
    </el-dialog>

    <!-- User Form Dialog -->
    <el-dialog
      v-model="dialogVisible"
      :title="dialogType === 'create' ? t('admin.userManage.create') : t('admin.userManage.edit')"
      width="760px"
      destroy-on-close
      class="rounded-dialog"
    >
      <el-form 
        ref="formRef" 
        :model="userForm" 
        :rules="rules" 
        label-position="top"
        class="user-form user-dialog-form"
      >
        <FormPanel>
          <template #header>
            <div class="user-dialog-section">
              <div>
                <h3 class="user-dialog-section__title">{{ t('admin.userManage.roleType') }}</h3>
                <p class="user-dialog-section__description">{{ dialogType === 'create' ? t('admin.userManage.create') : t('admin.userManage.edit') }}</p>
              </div>
              <StatusBadge :label="getRoleLabel(selectedRole)" tone="primary" variant="outline" :dot="false" />
            </div>
          </template>

          <el-form-item :label="t('admin.userManage.roleType')" required class="!mb-0">
            <el-radio-group v-model="selectedRole" :disabled="dialogType === 'edit'" class="user-dialog-form__roles">
              <el-radio-button v-for="role in roleOptions" :key="role.value" :label="role.value">
                {{ role.label }}
              </el-radio-button>
            </el-radio-group>
          </el-form-item>
        </FormPanel>

        <FormPanel>
          <template #header>
            <div>
              <h3 class="user-dialog-section__title">{{ t('common.basic', '基础信息') }}</h3>
              <p class="user-dialog-section__description">{{ t('admin.userManage.uid') }} / {{ t('admin.userManage.email') }}</p>
            </div>
          </template>

          <div class="user-dialog-grid">
            <el-form-item :label="getUidLabel" prop="uid">
              <el-input
                v-model="userForm.uid"
                :disabled="dialogType === 'edit'"
                :placeholder="getUidPlaceholder"
              >
                <template #prefix>
                  <el-icon><User /></el-icon>
                </template>
              </el-input>
            </el-form-item>

            <el-form-item v-if="dialogType === 'create'" :label="t('admin.userManage.password')" prop="password">
              <el-input v-model="userForm.password" type="password" show-password :placeholder="t('admin.userManage.pwdPlaceholder')">
                <template #prefix>
                  <el-icon><Key /></el-icon>
                </template>
              </el-input>
            </el-form-item>

            <el-form-item :label="t('admin.userManage.nickname')" prop="nickname">
              <el-input v-model="userForm.nickname" :placeholder="t('common.optional')" :disabled="dialogType === 'edit'" />
            </el-form-item>

            <el-form-item :label="t('admin.userManage.email')" prop="email">
              <el-input v-model="userForm.email" placeholder="example@domain.com" />
            </el-form-item>
          </div>
        </FormPanel>

        <FormPanel v-if="selectedRole !== 'ROLE_ADMIN'">
          <template #header>
            <div>
              <h3 class="user-dialog-section__title">{{ t('admin.userManage.detailSection') }}</h3>
              <p class="user-dialog-section__description">{{ t('admin.userManage.realName') }} / {{ t('admin.userManage.department') }}</p>
            </div>
          </template>

          <div class="user-dialog-grid">
            <el-form-item :label="t('admin.userManage.realName')" prop="realName">
              <el-input v-model="userForm.realName" :placeholder="t('admin.userManage.namePlaceholder')" />
            </el-form-item>

            <el-form-item :label="t('admin.userManage.department')" prop="departmentId">
              <el-select v-model="userForm.departmentId" :placeholder="t('admin.userManage.deptPlaceholder')" class="w-full" filterable>
                <el-option
                  v-for="dept in departments"
                  :key="dept.id"
                  :label="dept.name"
                  :value="dept.id"
                />
              </el-select>
            </el-form-item>

            <el-form-item :label="t('admin.userManage.college')" prop="college">
              <el-input v-model="userForm.college" :placeholder="t('admin.userManage.collegePlaceholder')" />
            </el-form-item>

            <el-form-item v-if="selectedRole === 'ROLE_STUDENT'" :label="t('admin.userManage.major')" prop="major">
              <el-input v-model="userForm.major" :placeholder="t('admin.userManage.majorPlaceholder')" />
            </el-form-item>

            <el-form-item v-if="selectedRole === 'ROLE_TEACHER'" :label="t('admin.userManage.title')" prop="title">
              <el-input v-model="userForm.title" :placeholder="t('admin.userManage.titlePlaceholder')" />
            </el-form-item>

            <el-form-item v-if="selectedRole === 'ROLE_EXPERT'" :label="t('admin.userManage.affiliation')" prop="affiliation">
              <el-input v-model="userForm.affiliation" :placeholder="t('admin.userManage.affiliationPlaceholder')" />
            </el-form-item>

            <el-form-item
              v-if="selectedRole === 'ROLE_TEACHER' || selectedRole === 'ROLE_EXPERT'"
              class="user-dialog-grid__wide"
              :label="t('admin.userManage.expertTags')"
              prop="reviewDomainIds"
            >
              <el-select
                v-model="userForm.reviewDomainIds"
                multiple
                filterable
                collapse-tags
                collapse-tags-tooltip
                :placeholder="t('admin.userManage.tagPlaceholder')"
                class="w-full"
              >
                <el-option
                  v-for="tag in domainOptions"
                  :key="tag.id"
                  :label="tag.name"
                  :value="tag.id"
                />
              </el-select>
            </el-form-item>

            <el-form-item
              v-if="selectedRole === 'ROLE_STUDENT'"
              class="user-dialog-grid__wide"
              :label="t('profile.skillTags')"
              prop="selectedCapabilityIds"
            >
              <CapabilityDomainPicker
                v-model="userForm.selectedCapabilityIds"
                :domain-mappings="capabilityDomainMappings"
                :placeholder="t('profile.skillTagsPlaceholder')"
                :max-collapse-tags="3"
              />
            </el-form-item>
          </div>
        </FormPanel>
      </el-form>
      <template #footer>
        <div class="dialog-footer border-t pt-4 px-2">
          <el-button @click="dialogVisible = false">{{ t('common.cancel') }}</el-button>
          <el-button type="primary" @click="handleSubmit" class="user-management-page__primary-button w-24">{{ t('common.confirm') }}</el-button>
        </div>
      </template>
    </el-dialog>
  </PageShell>
</template>

<style scoped>
.user-management-page__search-form {
  display: flex;
  gap: 16px;
  align-items: end;
  flex-wrap: wrap;
}

.user-management-page__search-form :deep(.el-form-item) {
  margin-bottom: 0;
  flex: 1;
  min-width: 160px;
}

.user-management-page__search-actions {
  display: flex;
  gap: 12px;
  align-items: center;
  flex-shrink: 0;
}

.user-management-page :deep(.page-section__toolbar) {
  flex-wrap: wrap;
  justify-content: flex-end;
}

.user-management-page :deep(.page-section) {
  border-radius: 0;
}

.user-management-page :deep(.page-section__header) {
  border-radius: 0;
}

.user-management-page__primary-button :deep(span),
.user-management-page__primary-button :deep(i) {
  color: #fff !important;
}

.user-management-page__table-panel {
  overflow: hidden;
}

.user-management-page__table-panel :deep(.el-table) {
  --el-table-border-color: var(--ui-border);
  --el-table-header-bg-color: rgba(148, 163, 184, 0.08);
  --el-table-row-hover-bg-color: rgba(99, 102, 241, 0.05);
  border-radius: 0;
  overflow: visible;
  background: var(--ui-surface-strong);
}

.user-management-page__table-body {
  padding: 0;
}

.user-management-page__table-panel :deep(.el-table__inner-wrapper) {
  border-radius: inherit;
}

.user-management-page__table-panel :deep(.el-table__header-wrapper),
.user-management-page__table-panel :deep(.el-table__body-wrapper) {
  background: var(--ui-surface-strong);
}

.user-management-page__table-panel :deep(.el-table__fixed-right),
.user-management-page__table-panel :deep(.el-table__fixed-right-patch) {
  background: var(--ui-surface-strong);
}

.user-management-page__table-panel :deep(.el-table__fixed-right) {
  box-shadow: -12px 0 24px rgba(15, 23, 42, 0.06);
}

.user-management-page__table-panel :deep(.el-table th:first-child .cell),
.user-management-page__table-panel :deep(.el-table td:first-child .cell) {
  padding-left: 24px;
}

.user-management-page__table-panel :deep(.el-table th:last-child .cell),
.user-management-page__table-panel :deep(.el-table td:last-child .cell) {
  padding-right: 24px;
}

.user-management-page__table-panel :deep(.el-table th .cell),
.user-management-page__table-panel :deep(.el-table td .cell) {
  line-height: 1.45;
}

.user-table-header {
  background-color: rgba(148, 163, 184, 0.08) !important;
  color: var(--ui-text-muted) !important;
  font-weight: 600 !important;
  height: 50px;
}

.user-table-row {
  height: 70px;
}

.user-management-page__pagination {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  padding: 18px 18px 20px;
}

.user-dialog-form {
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin-top: 8px;
}

.user-dialog-form :deep(.ui-panel__body) {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.user-dialog-form :deep(.el-form-item) {
  margin-bottom: 0;
}

.user-dialog-form__roles {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.user-dialog-form__roles :deep(.el-radio-button__inner) {
  min-width: 112px;
}

.user-dialog-form__roles :deep(.el-radio-button__inner) {
  color: var(--ui-text-soft);
  border-color: var(--ui-border);
  background: var(--ui-surface);
}

.user-dialog-form__roles :deep(.el-radio-button__original-radio:checked + .el-radio-button__inner) {
  color: #fff !important;
  background: var(--ui-primary) !important;
  border-color: var(--ui-primary) !important;
  box-shadow: none !important;
}

.user-dialog-section {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
}

.user-dialog-section__title {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: var(--ui-text);
}

.user-dialog-section__description {
  margin: 6px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--ui-text-soft);
}

.user-dialog-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.user-dialog-grid__wide {
  grid-column: 1 / -1;
}

.user-import-dialog {
  padding-top: 6px;
}

.user-import-dialog__body {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.user-import-dialog__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.user-form :deep(.el-form-item__label) {
  font-weight: 500;
}

.user-management-page :deep(.el-button--primary),
.rounded-dialog :deep(.el-button--primary),
.user-management-page :deep(.el-button--success),
.rounded-dialog :deep(.el-button--success) {
  color: #fff !important;
}

.user-management-page :deep(.el-button--primary span),
.rounded-dialog :deep(.el-button--primary span),
.user-management-page :deep(.el-button--primary i),
.rounded-dialog :deep(.el-button--primary i),
.user-management-page :deep(.el-button--success span),
.rounded-dialog :deep(.el-button--success span),
.user-management-page :deep(.el-button--success i),
.rounded-dialog :deep(.el-button--success i) {
  color: #fff !important;
}

.rounded-dialog :deep(.el-dialog) {
  border-radius: 16px;
  overflow: hidden;
}

.rounded-dialog :deep(.el-dialog__header) {
  margin-right: 0;
  padding: 20px 24px;
  border-bottom: 1px solid var(--ui-border);
}

.rounded-dialog :deep(.el-dialog__title) {
  font-weight: 600;
}

.user-import-upload :deep(.el-upload-dragger) {
  border-radius: 16px;
  padding: 40px 20px;
  background: var(--ui-surface-soft);
  border-color: var(--ui-border-strong);
}

@media (max-width: 960px) {
  .user-management-page :deep(.page-section__toolbar) {
    width: 100%;
    justify-content: flex-start;
  }

  .user-management-page__search-actions,
  .user-management-page__pagination {
    justify-content: flex-start;
    flex-wrap: wrap;
  }

  .user-dialog-grid {
    grid-template-columns: 1fr;
  }

  .user-dialog-section,
  .user-import-dialog__footer {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>

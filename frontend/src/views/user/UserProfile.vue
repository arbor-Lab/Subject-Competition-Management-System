<script setup lang="ts">
import { ref, onMounted, reactive, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { getEarnedAwards, uploadFile, getUserCard, getPublicProfile } from '@/api/user'
import { getRecommendedCompetitions } from '@/api/competition'
import {
  getTagBootstrap,
  updateProfileTags,
  autoClassifyTags,
  applyAutoClassifyTags,
  type DomainWithCapabilities,
  type TagLite,
  type TagAutoClassifyResponse
} from '@/api/tags'
import { sendFriendRequest, getFriendshipStatus } from '@/api/friend'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { buildRadarCategoriesFromMappings, buildRadarCategoryScores, formatTag } from '@/utils/tagUtils'
import { getMatchPercent } from '@/utils/match'
import { getCompetitionTagLabels } from '@/utils/tagProfile'
import ProfileCapabilityRadar from '@/components/charts/ProfileCapabilityRadar.vue'
import { getRoleColorClass, getAvatarUrl, getUserDisplayName } from '@/utils/user'
import { User, Message, Iphone, Picture, Check, Refresh, Trophy, Medal, Camera, School, Reading, Management, Star, Promotion, InfoFilled, StarFilled, Back, Plus, MagicStick } from '@element-plus/icons-vue'
import PageShell from '@/components/ui/PageShell.vue'
import CapabilityDomainPicker from '@/components/ui/CapabilityDomainPicker.vue'

const authStore = useAuthStore()
const route = useRoute()
const router = useRouter()
const { t, locale } = useI18n()
const loading = ref(false)
const uploading = ref(false)
const fileInput = ref<HTMLInputElement | null>(null)
const formRef = ref()
const earnedAwards = ref<string[]>([])
const recommendedCompetitions = ref<any[]>([])
const loadingRecommended = ref(false)
const capabilityOptions = ref<TagLite[]>([])
const domainOptions = ref<TagLite[]>([])
const domainMappings = ref<DomainWithCapabilities[]>([])

const aiClassifyText = ref('')
const aiClassifying = ref(false)
const aiApplying = ref(false)
const aiPreview = ref<TagAutoClassifyResponse | null>(null)
const aiPreviewText = ref('')

const userId = computed(() => (route.params.id as string) || authStore.user?.uid)
const isOwnProfile = computed(() => !route.params.id || route.params.id === authStore.user?.uid)
const friendshipStatus = ref('NONE')

const fetchFriendshipStatus = async () => {
  if (isOwnProfile.value || !userId.value) return
  try {
    const res = await getFriendshipStatus(userId.value) as any
    // res is directly the string status from backend, not wrapped in .data
    friendshipStatus.value = res?.data || res || 'NONE'
  } catch (error) {
    console.error('Failed to fetch friendship status:', error)
  }
}

const handleAddFriend = async () => {
  if (!userId.value) return
  try {
    const { value: message } = await ElMessageBox.prompt(
      t('friend.requestMessage'),
      t('friend.addFriend'),
      {
        confirmButtonText: t('common.confirm'),
        cancelButtonText: t('common.cancel'),
        inputValue: t('friend.requestIntroPrefix', { name: getUserDisplayName(authStore.user) }),
        inputPlaceholder: t('friend.messagePlaceholder')
      }
    )
    
    await sendFriendRequest(userId.value, message)
    ElMessage.success(t('friend.requestSent'))
    fetchFriendshipStatus()
  } catch (error: any) {
    if (error === 'cancel') return
    ElMessage.error(error.response?.data?.message || t('friend.sendFailed'))
  }
}

const startChat = () => {
  if (!userId.value) return
  router.push({ name: 'chat', query: { targetId: userId.value } })
}

const totalXP = computed(() => {
  if (!form.skillXP) return 0
  return Object.values(form.skillXP).reduce((acc, val) => acc + val, 0)
})

const overallLevel = computed(() => Math.floor(totalXP.value / 500) + 1)
const levelMaxXP = computed(() => overallLevel.value * 500)
const currentLevelXP = computed(() => totalXP.value % 500)

const capabilityMap = computed(() => new Map(capabilityOptions.value.map(tag => [tag.id, tag])))
const domainCodeMap = computed(() => {
  const map = new Map<string, TagLite>()
  for (const domain of domainOptions.value) {
    if (domain?.code) {
      map.set(domain.code.trim().toUpperCase(), domain)
    }
  }
  for (const dm of domainMappings.value) {
    if (dm.domain?.code) {
      const key = dm.domain.code.trim().toUpperCase()
      if (!map.has(key)) {
        map.set(key, dm.domain)
      }
    }
  }
  return map
})

const capabilityCodeMap = computed(() => {
  const map = new Map<string, TagLite>()
  for (const cap of capabilityOptions.value) {
    if (cap?.code) {
      map.set(cap.code.trim().toUpperCase(), cap)
    }
  }
  for (const dm of domainMappings.value) {
    for (const cap of dm.capabilities || []) {
      if (cap?.code) {
        const key = cap.code.trim().toUpperCase()
        if (!map.has(key)) {
          map.set(key, cap)
        }
      }
    }
  }
  return map
})

const resolveDomainLabel = (code: string | null | undefined): string => {
  if (!code) return '-'
  const tag = domainCodeMap.value.get(code.trim().toUpperCase())
  return tag ? formatTag(tag.name, locale.value) : code
}

const resolveCapabilityLabel = (code: string): string => {
  const tag = capabilityCodeMap.value.get(code.trim().toUpperCase())
  return tag ? formatTag(tag.name, locale.value) : code
}

const aiDecisionMeta = computed<{ type: 'success' | 'warning' | 'info'; label: string }>(() => {
  const decision = aiPreview.value?.decision
  if (decision === 'AUTO_APPLY') {
    return { type: 'success', label: t('profile.aiDecisionAutoApply') }
  }
  if (decision === 'PENDING_CONFIRM') {
    return { type: 'warning', label: t('profile.aiDecisionPendingConfirm') }
  }
  return { type: 'info', label: t('profile.aiDecisionIgnored') }
})

const canApplyAiPreview = computed(() => {
  const preview = aiPreview.value
  return Boolean(
    preview
    && !preview.degraded
    && preview.decision !== 'IGNORED'
    && preview.domainCode
    && preview.capabilityCodes.length > 0
  )
})
// 构建名称→标签的映射，优先从 bootstrap capabilities，
// 回退到 domainMappings 中的子能力，确保推荐标签也能映射到 ID
const capabilityNameMap = computed(() => {
  const map = new Map(capabilityOptions.value.map(tag => [tag.name.trim().toLowerCase(), tag]))
  // 回退：从 domainMappings 中提取子能力补齐映射
  for (const dm of domainMappings.value) {
    for (const cap of dm.capabilities || []) {
      const key = cap.name.trim().toLowerCase()
      if (!map.has(key)) {
        map.set(key, cap)
      }
    }
  }
  return map
})

const radarCategories = computed(() =>
  buildRadarCategoriesFromMappings(domainMappings.value, {
    selectedTags: form.skillTags,
    skillLevels: form.skillLevels,
    skillXP: form.skillXP,
    endorsements: form.endorsements,
    limit: 6
  })
)

// Skill Radar Chart Data
const radarData = computed(() => {
  const categories = radarCategories.value
  const data = buildRadarCategoryScores(categories, form.skillLevels, form.skillXP, form.endorsements)
  if (!isStudent.value) return []
  return data
})
const form = reactive({
  uid: '',
  email: '',
  realName: '',
  phone: '',
  avatar: '',
  roles: [] as string[],
  introduction: '',
  college: '',
  major: '',
  title: '',
  affiliation: '',
  skillTags: [] as string[],
  recommendedTags: [] as string[],
  skillLevels: {} as Record<string, number>,
  skillXP: {} as Record<string, number>,
  endorsements: {} as Record<string, number>,
  verifiedTags: [] as string[],
  awardsHistory: [] as string[]
})

const applyTagProfile = (user: any, preserveManualSkills = false) => {
  const tagProfile = user?.tagProfile
  if (!tagProfile) return

  if (!preserveManualSkills) {
    form.skillTags = (tagProfile.selectedCapabilities || []).map((tag: TagLite) => tag.name)
  }
  form.recommendedTags = (tagProfile.recommendedCapabilities || []).map((tag: TagLite) => tag.name)
  form.verifiedTags = (tagProfile.verifiedCapabilityIds || [])
    .map((id: number) => capabilityMap.value.get(id)?.name?.toLowerCase())
    .filter(Boolean) as string[]

  // 合并而非覆盖：fact 数据与 populateSkillProfile 的竞赛累计数据取最大值
  // 统一 key 为小写，避免大小写不一致导致查不到
  const norm = (s: string) => s.trim().toLowerCase()
  const mergedXP: Record<string, number> = { ...form.skillXP }
  const mergedLevels: Record<string, number> = { ...form.skillLevels }
  const mergedEndorsements: Record<string, number> = { ...form.endorsements }
  for (const fact of tagProfile.facts || []) {
    if (!fact?.tag?.name) continue
    const key = norm(fact.tag.name)
    mergedXP[key] = Math.max(mergedXP[key] || 0, fact.xp || 0)
    mergedLevels[key] = Math.max(mergedLevels[key] || 0, fact.level || 0)
    mergedEndorsements[key] = Math.max(mergedEndorsements[key] || 0, fact.endorsementCount || 0)
  }
  form.skillXP = mergedXP
  form.skillLevels = mergedLevels
  form.endorsements = mergedEndorsements
}

const displayRecommendedTags = computed(() => {
  if (!form.recommendedTags) return []
  // Filter out tags already in skillTags (case-insensitive)
  const selected = new Set(form.skillTags.map(t => t.trim().toLowerCase()))
  return form.recommendedTags.filter(tag => !selected.has(tag.trim().toLowerCase()))
})

const selectedCapabilityIds = computed<number[]>({
  get: () => {
    const ids: number[] = []
    for (const tag of form.skillTags) {
      const mapped = capabilityNameMap.value.get(tag.trim().toLowerCase())
      if (mapped && typeof mapped.id === 'number') {
        ids.push(mapped.id)
      } else {
        console.warn('[UserProfile] Cannot map tag to capability ID:', tag)
      }
    }
    return ids
  },
  set: (ids) => {
    form.skillTags = ids
      .map(id => capabilityMap.value.get(id)?.name)
      .filter((name): name is string => Boolean(name))
  }
})

// Award priority: 一等奖 > 二等奖 > 三等奖 > 特等奖 > 优胜奖 > others
const awardPriority = (name: string): number => {
  const n = name.trim()
  if (n.includes('一等奖') || n.includes('金奖') || n.includes('冠军')) return 0
  if (n.includes('二等奖') || n.includes('银奖') || n.includes('亚军')) return 1
  if (n.includes('三等奖') || n.includes('铜奖') || n.includes('季军')) return 2
  if (n.includes('特等奖')) return 3
  if (n.includes('优秀奖') || n.includes('优胜奖')) return 4
  return 5
}

const sortedAwards = computed(() =>
  [...earnedAwards.value].sort((a, b) => awardPriority(a) - awardPriority(b))
)

const showAllAwards = ref(false)

// 管理展示：用户可自定义选择展示哪3条获奖经历
const showAwardManager = ref(false)
const selectedAwardNames = ref<string[]>([])

// 从 localStorage 读取已保存的展示选择
const loadAwardSelection = () => {
  try {
    const saved = localStorage.getItem('profile_displayed_awards')
    if (saved) {
      const parsed = JSON.parse(saved)
      if (Array.isArray(parsed)) selectedAwardNames.value = parsed
    }
  } catch { /* ignore */ }
}

// 保存展示选择到 localStorage
const saveAwardSelection = () => {
  localStorage.setItem('profile_displayed_awards', JSON.stringify(selectedAwardNames.value))
  ElMessage.success(t('profile.awardSelectionSaved'))
  showAwardManager.value = false
}

// 当 awards 数据就绪时，初始化默认选择（前3个排序后的奖项）
const initDefaultSelection = () => {
  if (selectedAwardNames.value.length === 0 && sortedAwards.value.length > 0) {
    selectedAwardNames.value = sortedAwards.value.slice(0, 3)
  }
}

// 切换某个奖项的选中状态
const toggleAwardSelection = (awardName: string) => {
  const idx = selectedAwardNames.value.indexOf(awardName)
  if (idx >= 0) {
    selectedAwardNames.value.splice(idx, 1)
  } else {
    if (selectedAwardNames.value.length >= 3) {
      ElMessage.warning(t('profile.awardSelectLimit'))
      return
    }
    selectedAwardNames.value.push(awardName)
  }
}

// 显示选中的奖项（按原始排序保持顺序）
const displayedAwards = computed(() => {
  if (showAllAwards.value) return sortedAwards.value
  if (selectedAwardNames.value.length === 0) return sortedAwards.value.slice(0, 3)
  // 按原始排序顺序展示已选中的奖项
  const selectedSet = new Set(selectedAwardNames.value)
  return sortedAwards.value.filter(a => selectedSet.has(a)).slice(0, 3)
})

const isStudent = computed(() => form.roles.includes('ROLE_STUDENT'))
const isTeacher = computed(() => form.roles.includes('ROLE_TEACHER'))
const isExpert = computed(() => form.roles.includes('ROLE_EXPERT'))
const canSeeRecommendations = computed(() => isExpert.value || isTeacher.value)

const roleColorClass = computed(() => {
  return getRoleColorClass(authStore.user?.roles)
})

const handleAddTag = (tag: string) => {
  if (!form.skillTags) form.skillTags = []
  // 大小写不敏感去重，匹配 displayRecommendedTags 的过滤逻辑
  const alreadyExists = form.skillTags.some(t => t.trim().toLowerCase() === tag.trim().toLowerCase())
  if (!alreadyExists) {
    // 优先使用 capabilityNameMap 中的正式名称，保持与后端一致
    const mapped = capabilityNameMap.value.get(tag.trim().toLowerCase())
    const resolvedName = mapped?.name || tag
    form.skillTags.push(resolvedName)
    // 从推荐列表中移除（大小写不敏感）
    if (form.recommendedTags) {
      form.recommendedTags = form.recommendedTags.filter(
        t => t.trim().toLowerCase() !== tag.trim().toLowerCase()
      )
    }
    ElMessage({
      message: t('profile.tagAdded', { tag: resolvedName }),
      type: 'success',
      duration: 1500
    })
  }
}

const handleRemoveTag = (tag: string) => {
  if (!form.skillTags) return
  form.skillTags = form.skillTags.filter(t => t.trim().toLowerCase() !== tag.trim().toLowerCase())
}

const handleAiClassifyPreview = async () => {
  const effectiveText = (aiClassifyText.value || form.introduction || '').trim()
  if (!effectiveText) {
    ElMessage.warning(t('profile.aiClassifyEmptyText'))
    return
  }

  aiClassifying.value = true
  try {
    const res = await autoClassifyTags({
      text: effectiveText,
      contextType: 'USER_PROFILE'
    })
    aiPreview.value = res
    aiPreviewText.value = effectiveText
  } catch (error: any) {
    console.error('AI tag auto-classify preview failed:', error)
    ElMessage.error(error?.response?.data?.message || error?.message || t('profile.aiClassifyFailed'))
  } finally {
    aiClassifying.value = false
  }
}

const handleAiClassifyApply = async () => {
  if (!canApplyAiPreview.value || !aiPreview.value || !aiPreviewText.value) {
    return
  }

  aiApplying.value = true
  try {
    const res = await applyAutoClassifyTags({
      text: aiPreviewText.value,
      contextType: 'USER_PROFILE',
      targetId: form.uid || undefined,
      confirmed: aiPreview.value.decision === 'PENDING_CONFIRM'
    })
    if (res.applied) {
      const updatedUser = await authStore.fetchProfile()
      applyTagProfile(updatedUser, true)
      if (canSeeRecommendations.value) {
        await fetchRecommendedCompetitions()
      }
      aiPreview.value = null
      aiPreviewText.value = ''
      ElMessage.success(t('profile.aiClassifyApplied'))
    } else if (res.degraded) {
      aiPreview.value = res
    } else {
      aiPreview.value = res
      ElMessage.info(t('profile.aiClassifyNotApplied'))
    }
  } catch (error: any) {
    console.error('AI tag auto-classify apply failed:', error)
    ElMessage.error(error?.response?.data?.message || error?.message || t('profile.aiClassifyFailed'))
  } finally {
    aiApplying.value = false
  }
}

const clearAiPreview = () => {
  aiPreview.value = null
  aiPreviewText.value = ''
}

const rules = computed(() => ({
  email: [
    { required: true, message: t('recruitment.fillRequired'), trigger: 'blur' },
    { type: 'email', message: t('login.inputRequired'), trigger: ['blur', 'change'] }
  ]
}))

onMounted(async () => {
  try {
    try {
      const bootstrap = await getTagBootstrap()
      domainOptions.value = bootstrap.domains || []
      capabilityOptions.value = bootstrap.capabilities || []
      domainMappings.value = bootstrap.domainMappings || []
    } catch (bootstrapError) {
      console.error('Failed to fetch tag bootstrap:', bootstrapError)
      domainOptions.value = []
      capabilityOptions.value = []
      domainMappings.value = []
    }

    let user;
    if (isOwnProfile.value) {
      user = await authStore.fetchProfile()
      // Fetch earned awards only for own profile or via specific public API if available
      const awards = await getEarnedAwards()
      earnedAwards.value = awards
      loadAwardSelection()
      initDefaultSelection()
    } else {
      user = await getPublicProfile(userId.value!) as any
      // Handle the data structure which might be wrapped in .data
      user = user.data || user
      
      const statusRes = await getFriendshipStatus(userId.value!) as any
      friendshipStatus.value = statusRes?.data || statusRes || 'NONE'
      
      // For public profile, awardsHistory should come from the user object itself
      earnedAwards.value = user.awardsHistory || []
      loadAwardSelection()
      initDefaultSelection()
    }
    Object.assign(form, user)
    
    // Ensure arrays and objects are initialized to avoid undefined/null errors
    if (!form.skillTags) form.skillTags = []
    if (!form.awardsHistory) form.awardsHistory = []
    if (!form.skillLevels) form.skillLevels = {}
    if (!form.skillXP) form.skillXP = {}
    if (!form.endorsements) form.endorsements = {}
    applyTagProfile(user)
    await fetchRecommendedCompetitions()
  } catch (error: any) {
    console.error('Profile fetch error:', error)
    const msg = error.response?.data?.message || error.message || t('login.loginFailed')
    ElMessage.error(msg)
  }
})

const handleSubmit = async () => {
  if (!formRef.value) return
  await formRef.value.validate(async (valid: boolean) => {
    if (valid) {
      loading.value = true
      try {
        // 1. 先保存能力标签
        const currentIds = selectedCapabilityIds.value
        console.log('[Profile Save] form.skillTags:', JSON.stringify(form.skillTags))
        console.log('[Profile Save] resolved IDs:', JSON.stringify(currentIds))
        // 只有当 name→id 映射成功（currentIds 非空），或 form.skillTags 为空（清空标签），才调用 API
        if (currentIds.length > 0 || form.skillTags.length === 0) {
          await updateProfileTags(currentIds)
        } else if (form.skillTags.length > 0) {
          console.error('[Profile Save] 以下标签无法映射到 ID，保存失败:', form.skillTags)
          ElMessage.error('部分能力标签无法识别，请刷新页面后重试')
        }
        
        // 2. 再保存基本资料
        await authStore.updateProfile({
          email: form.email,
          phone: form.phone,
          avatar: form.avatar,
          introduction: form.introduction,
          college: form.college,
          major: form.major,
          title: form.title,
          skillLevels: form.skillLevels,
          awardsHistory: form.awardsHistory
        })
        
        // 3. 刷新档案并只更新标签相关字段，不动 skillTags
        const updatedUser = await authStore.fetchProfile()
        // 先应用标签档案，确保 skillTags / recommendedTags 等来自统一标签系统
        applyTagProfile(updatedUser)
        // 再同步非标签字段（避免 Object.assign 覆盖标签数据）
        form.email = updatedUser.email
        form.phone = updatedUser.phone
        form.avatar = updatedUser.avatar
        form.introduction = updatedUser.introduction
        form.college = updatedUser.college
        form.major = updatedUser.major
        form.title = updatedUser.title
        form.roles = updatedUser.roles || form.roles
        form.affiliation = updatedUser.affiliation || form.affiliation
        form.awardsHistory = updatedUser.awardsHistory || form.awardsHistory
        form.uid = updatedUser.uid || form.uid
        form.realName = updatedUser.realName || form.realName
        
        ElMessage.success(t('common.save') + ' ' + t('common.success'))
        
        // 4. 刷新推荐竞赛
        if (canSeeRecommendations.value) {
          await fetchRecommendedCompetitions()
        }
      } catch (error: any) {
        ElMessage.error(error.message || t('common.status.failed'))
      } finally {
        loading.value = false
      }
    }
  })
}

const fetchRecommendedCompetitions = async () => {
  loadingRecommended.value = true
  try {
    const res = await getRecommendedCompetitions()
    recommendedCompetitions.value = Array.isArray(res) ? res : []
  } catch (error) {
    console.error('Failed to fetch recommended competitions:', error)
    recommendedCompetitions.value = []
  } finally {
    loadingRecommended.value = false
  }
}

const triggerUpload = () => {
  fileInput.value?.click()
}

const handleFileChange = async (event: Event) => {
  const target = event.target as HTMLInputElement
  const file = target.files?.[0]
  if (!file) return

  // Validation rules
  const isJPGorPNG = file.type === 'image/jpeg' || file.type === 'image/png' || file.type === 'image/gif' || file.type === 'image/webp'
  const isLt2M = file.size / 1024 / 1024 < 2

  if (!isJPGorPNG) {
    ElMessage.error(t('profile.uploadFormatError'))
    return
  }
  if (!isLt2M) {
    ElMessage.error(t('profile.uploadSizeError'))
    return
  }

  const formData = new FormData()
  formData.append('file', file)

  uploading.value = true
  try {
    const response: any = await uploadFile(formData)
    form.avatar = response
    // Update auth store immediately to reflect changes globally
    await authStore.updateProfile({ avatar: response })
    await authStore.fetchProfile() // Ensure full sync
    ElMessage.success(t('profile.uploadSuccess'))
  } catch (error: any) {
    console.error('Upload error:', error)
    ElMessage.error(error.response?.data?.message || t('common.status.failed'))
  } finally {
    uploading.value = false
    // Reset file input
    target.value = ''
  }
}
</script>

<template>
  <PageShell
    :title="isOwnProfile ? t('profile.basicInfo') : (getUserDisplayName(form) || t('nav.profile'))"
    :subtitle="isOwnProfile ? t('profile.pageSubtitle') : (form.introduction || t('profile.publicSubtitle'))"
    max-width="1280px"
  >
    <template #eyebrow>{{ t('nav.profile') }}</template>
    <template #actions>
      <el-button v-if="isOwnProfile" @click="authStore.fetchProfile()" :icon="Refresh">{{ t('profile.refresh') }}</el-button>
      <el-button v-else @click="router.back()" :icon="Back">{{ t('common.back') }}</el-button>
    </template>
    <div class="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <!-- Left Column: Avatar & Summary -->
        <div class="lg:col-span-1 space-y-6">
            <section class="ui-panel">
              <div class="ui-panel__body text-center">
                <div class="relative inline-block mb-4">
                    <el-avatar 
                        :size="96" 
                        :src="getAvatarUrl(form.avatar)" 
                        class="border-4 border-primary-50 mx-auto !text-3xl"
                        :class="roleColorClass"
                    />
                    <!-- Upload Trigger -->
                    <div v-if="isOwnProfile" @click="triggerUpload" class="absolute bottom-0 right-0 flex cursor-pointer items-center justify-center rounded-full border border-[var(--ui-border)] bg-[var(--ui-surface-strong)] p-2 text-[var(--ui-text-soft)] shadow-[var(--ui-shadow-sm)] transition-all hover:scale-110 hover:text-primary-600">
                         <el-icon v-if="!uploading" :size="16"><Camera /></el-icon>
                         <el-icon v-else class="is-loading" :size="16"><Refresh /></el-icon>
                    </div>
                    <input type="file" ref="fileInput" class="hidden" accept="image/*" @change="handleFileChange" />
                </div>
                
                <h2 class="text-xl font-semibold text-[var(--ui-text)]">{{ getUserDisplayName(form) }}</h2>
                <p class="mb-2 text-sm text-[var(--ui-text-soft)]">{{ form.email }}</p>
                
                <div v-if="form.college || form.major || form.title" class="mb-4 space-y-1 text-sm text-[var(--ui-text-muted)]">
                    <div v-if="form.college" class="flex items-center justify-center gap-1">
                        <el-icon class="text-primary-500"><School /></el-icon>
                        {{ form.college }}
                    </div>
                    <div v-if="isStudent && form.major" class="text-xs text-[var(--ui-text-soft)]">
                        {{ form.major }}
                    </div>
                    <div v-if="isTeacher && form.title" class="text-xs font-medium text-[var(--ui-text-soft)]">
                        {{ form.title }}
                    </div>
                </div>

                <div class="flex flex-wrap justify-center gap-2 mb-6">
                    <span v-for="role in form.roles" :key="role" class="px-2 py-1 bg-primary-50 text-primary-700 text-xs rounded border border-primary-100 font-medium">
                        {{ t('roles.' + role.replace('ROLE_', '').toLowerCase()) }}
                    </span>
                </div>

                <!-- Global XP Bar -->
                <div v-if="isStudent" class="mb-6 px-4">
                    <div class="flex items-center justify-between mb-2">
                        <div class="flex items-center gap-1.5">
                            <div class="bg-primary-600 text-white text-[10px] font-black px-1.5 py-0.5 rounded italic shadow-sm">LV.{{ overallLevel }}</div>
                            <span class="text-xs font-bold text-[var(--ui-text-muted)]">{{ t('profile.totalXP') }}</span>
                        </div>
                        <span class="text-[10px] font-bold text-primary-600">{{ totalXP }} / {{ overallLevel * 500 }} XP</span>
                    </div>
                    <div class="relative h-2.5 overflow-hidden rounded-full border border-[var(--ui-border)] bg-[var(--ui-surface-soft)] p-[1px] shadow-inner">
                        <div 
                            class="h-full bg-gradient-to-r from-primary-500 via-blue-600 to-indigo-600 transition-all duration-1000 ease-out rounded-full relative"
                            :style="{ width: `${Math.min((totalXP / (overallLevel * 500)) * 100, 100)}%` }"
                        >
                            <div class="absolute inset-0 bg-gradient-to-r from-transparent via-white/30 to-transparent -translate-x-full animate-shimmer"></div>
                        </div>
                    </div>
                    <p class="mt-1.5 text-center text-[9px] text-[var(--ui-text-soft)]">{{ t('profile.currentLevel', { level: overallLevel }) }}</p>
                </div>

                <!-- Friend Actions -->
                <div v-if="!isOwnProfile" class="flex flex-col gap-2 mb-4 px-4">
                    <el-button 
                        v-if="friendshipStatus === 'NONE' || friendshipStatus === 'REJECTED'" 
                        type="primary" 
                        class="w-full !rounded-xl"
                        @click="handleAddFriend"
                    >
                        {{ t('profile.addFriend') }}
                    </el-button>
                    <el-button 
                        v-else-if="friendshipStatus === 'SENT'" 
                        type="info" 
                        disabled 
                        class="w-full !rounded-xl"
                    >
                        {{ t('profile.requestSent') }}
                    </el-button>
                    <el-button 
                        v-else-if="friendshipStatus === 'PENDING'" 
                        type="warning" 
                        class="w-full !rounded-xl"
                        @click="router.push('/user/friends')"
                    >
                        {{ t('profile.pendingApproval') }}
                    </el-button>
                    <el-button 
                        v-else-if="friendshipStatus === 'ACCEPTED'" 
                        type="success" 
                        class="w-full !rounded-xl"
                        @click="startChat"
                    >
                        {{ t('profile.sendMessage') }}
                    </el-button>
                </div>
                <!-- Radar Chart -->
                <div v-if="isStudent && radarData.length > 0" class="mt-4 border-t border-[var(--ui-border)] px-2 pt-4">
                     <ProfileCapabilityRadar :data="radarData" />
                </div>
                <div v-else-if="form.skillTags && form.skillTags.length" class="mt-4 border-t border-[var(--ui-border)] pt-4">
                     <div class="flex flex-wrap justify-center gap-1">
                        <el-tag v-for="tag in form.skillTags" :key="tag" size="small" type="info">{{ formatTag(tag, locale) }}</el-tag>
                     </div>
                </div>
              </div>
            </section>

            <!-- Awards Display Card -->
            <section class="ui-panel">
              <div class="ui-panel__body">
                <div class="flex items-center justify-between mb-4 border-b border-[var(--ui-border)] pb-2">
                    <h3 class="flex items-center text-md font-semibold text-[var(--ui-text)]">
                        <el-icon class="mr-2 text-primary-600"><Trophy /></el-icon>
                        {{ isTeacher ? t('profile.teamAwardsHistory') : t('profile.awardsHistory') }}
                    </h3>
                    <span v-if="earnedAwards && earnedAwards.length" class="text-[11px] text-[var(--ui-text-soft)]">
                        {{ displayedAwards.length }} / {{ earnedAwards.length }}
                    </span>
                </div>
                <div v-if="earnedAwards && earnedAwards.length">
                    <div class="space-y-2">
                        <div v-for="(award, idx) in displayedAwards" :key="award"
                            class="flex items-center gap-2 rounded-lg border border-[var(--ui-border)] bg-[var(--ui-surface-soft)] px-3 py-2 text-sm text-[var(--ui-text-muted)] transition-all hover:border-primary-200 hover:shadow-sm"
                        >
                            <span class="flex-shrink-0 w-5 h-5 rounded-full bg-primary-100 text-primary-700 flex items-center justify-center text-[10px] font-bold">{{ idx + 1 }}</span>
                            <el-icon class="flex-shrink-0 text-amber-500"><Medal /></el-icon>
                            <span class="leading-tight flex-1">{{ award }}</span>
                        </div>
                    </div>
                    <div v-if="earnedAwards.length > 3" class="mt-3 flex gap-2 flex-wrap">
                        <el-button size="small" text type="primary" @click="showAllAwards = !showAllAwards">
                            {{ showAllAwards ? t('common.collapse') : t('common.viewAll') + ' (' + earnedAwards.length + ')' }}
                        </el-button>
                        <el-button v-if="isOwnProfile" size="small" text type="primary" @click="showAwardManager = true">
                            <el-icon class="mr-1"><Management /></el-icon>
                            {{ t('profile.manageDisplayAwards') }}
                        </el-button>
                    </div>
                </div>
                <div class="rounded-lg border border-dashed border-[var(--ui-border-strong)] bg-[var(--ui-surface-soft)] py-8 text-center text-sm text-[var(--ui-text-soft)]" v-else>
                    {{ t('common.noData') }}
                </div>
              </div>
            </section>

            <!-- Award Display Management Dialog -->
            <el-dialog v-model="showAwardManager" :title="t('profile.manageDisplayAwards')" width="520px" :close-on-click-modal="false">
                <p class="text-sm text-[var(--ui-text-soft)] mb-4">{{ t('profile.awardSelectHint') }}</p>
                <div class="space-y-2 max-h-80 overflow-y-auto">
                    <div v-for="award in sortedAwards" :key="award"
                        class="flex items-center gap-3 rounded-lg border px-3 py-2.5 cursor-pointer transition-all"
                        :class="selectedAwardNames.includes(award)
                            ? 'border-primary-300 bg-primary-50/50'
                            : 'border-[var(--ui-border)] hover:border-primary-200'"
                        @click="toggleAwardSelection(award)"
                    >
                        <el-icon v-if="selectedAwardNames.includes(award)" class="text-primary-600 flex-shrink-0"><Check /></el-icon>
                        <el-icon v-else class="text-[var(--ui-text-muted)] flex-shrink-0 opacity-30"><Check /></el-icon>
                        <el-icon class="flex-shrink-0 text-amber-500"><Medal /></el-icon>
                        <span class="text-sm text-[var(--ui-text)] flex-1">{{ award }}</span>
                        <span class="text-[10px] text-[var(--ui-text-soft)]">{{ selectedAwardNames.includes(award) ? t('profile.selected') : '' }}</span>
                    </div>
                </div>
                <div class="mt-3 text-xs text-[var(--ui-text-soft)]">
                    {{ t('profile.awardSelectCount', { count: selectedAwardNames.length }) }}
                </div>
                <template #footer>
                    <el-button @click="showAwardManager = false">{{ t('common.cancel') }}</el-button>
                    <el-button type="primary" @click="saveAwardSelection">{{ t('common.confirm') }}</el-button>
                </template>
            </el-dialog>
        </div>

        <!-- Right Column: Edit Form -->
        <div class="lg:col-span-2">
            <section class="ui-panel">
              <div class="ui-panel__body">
                <h3 class="mb-6 border-b border-[var(--ui-border)] pb-2 text-lg font-semibold text-[var(--ui-text)]">
                  {{ isOwnProfile ? t('profile.basicInfo') : t('profile.publicOverview') }}
                </h3>
                
                <el-form :model="form" :rules="rules" ref="formRef" label-position="top" size="large">
                    <div class="grid grid-cols-1 md:grid-cols-2 gap-6">
                        <!-- 1. Account (UID) -->
                        <el-form-item :label="t('admin.userManage.uid')">
                            <el-input v-model="form.uid" disabled :prefix-icon="User" />
                        </el-form-item>

                        <!-- 2. Name (RealName) - Replaces Nickname -->
                        <el-form-item :label="t('profile.realName')">
                            <el-input v-model="form.realName" disabled :prefix-icon="User" />
                        </el-form-item>

                        <!-- 3. College -->
                        <el-form-item :label="t('profile.college')" prop="college">
                            <el-input v-model="form.college" disabled :prefix-icon="School" :placeholder="t('profile.collegePlaceholder')" />
                        </el-form-item>

                        <!-- 4. Major (Student) -->
                        <el-form-item v-if="isStudent" :label="t('profile.major')" prop="major">
                            <el-input v-model="form.major" disabled :prefix-icon="Reading" :placeholder="t('profile.majorPlaceholder')" />
                        </el-form-item>

                        <!-- Title (Teacher) - Takes 4th spot if Teacher -->
                        <el-form-item v-if="isTeacher" :label="t('profile.title')" prop="title">
                            <el-input v-model="form.title" disabled :prefix-icon="Management" :placeholder="t('profile.titlePlaceholder')" />
                        </el-form-item>

                        <!-- Editable Fields follow -->
                        <el-form-item :label="t('profile.email')" prop="email">
                            <el-input v-model="form.email" :prefix-icon="Message" :disabled="!isOwnProfile" :placeholder="!isOwnProfile ? t('common.notPublic') : ''" />
                        </el-form-item>

                        <el-form-item :label="t('profile.phone')" prop="phone">
                            <el-input v-model="form.phone" :prefix-icon="Iphone" :disabled="!isOwnProfile" :placeholder="!isOwnProfile ? t('common.notPublic') : ''" />
                        </el-form-item>
                        
                         <div class="md:col-span-2">
                            <el-form-item :label="t('profile.introduction')" prop="introduction">
                                <el-input v-model="form.introduction" type="textarea" :rows="3" :placeholder="!isOwnProfile ? t('profile.emptyIntroduction') : t('profile.introductionPlaceholder')" :disabled="!isOwnProfile" />
                            </el-form-item>
                        </div>
                        
                         <div class="md:col-span-2">
                            <el-form-item :label="isOwnProfile ? t('profile.skillTags') : t('profile.expertise')" prop="skillTags">
                                <div class="w-full space-y-4">
                                    <CapabilityDomainPicker
                                        v-if="isOwnProfile"
                                        v-model="selectedCapabilityIds"
                                        :domain-mappings="domainMappings"
                                        :placeholder="t('profile.skillTagsPlaceholder')"
                                        :disabled="!isOwnProfile"
                                        :max-collapse-tags="3"
                                    />

                                    <!-- AI 智能标签归类 -->
                                    <div
                                        v-if="isOwnProfile"
                                        class="rounded-xl border border-[var(--ui-border)] bg-[var(--ui-surface-soft)] p-4 space-y-3"
                                    >
                                        <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                                            <div class="flex items-start gap-2.5 min-w-0">
                                                <div class="flex-shrink-0 flex h-8 w-8 items-center justify-center rounded-lg bg-primary-600/10 text-primary-600">
                                                    <el-icon :size="16"><MagicStick /></el-icon>
                                                </div>
                                                <div class="min-w-0">
                                                    <div class="text-xs font-bold text-[var(--ui-text)]">{{ t('profile.aiClassifyTitle') }}</div>
                                                    <div class="text-[11px] text-[var(--ui-text-soft)] leading-relaxed mt-0.5">{{ t('profile.aiClassifySubtitle') }}</div>
                                                </div>
                                            </div>
                                            <el-button
                                                size="small"
                                                type="primary"
                                                plain
                                                :icon="MagicStick"
                                                :loading="aiClassifying"
                                                class="shrink-0"
                                                @click="handleAiClassifyPreview"
                                            >
                                                {{ t('profile.aiClassifyAction') }}
                                            </el-button>
                                        </div>

                                        <el-input
                                            v-model="aiClassifyText"
                                            type="textarea"
                                            :rows="2"
                                            :placeholder="t('profile.aiClassifyInputPlaceholder')"
                                        />

                                        <div
                                            v-if="aiPreview"
                                            class="rounded-lg border border-[var(--ui-border)] bg-[var(--ui-surface-strong)] p-3.5 space-y-3"
                                        >
                                            <template v-if="aiPreview.degraded">
                                                <el-alert
                                                    type="warning"
                                                    :closable="false"
                                                    show-icon
                                                    :title="t('profile.aiClassifyDegradedTitle')"
                                                    :description="t('profile.aiClassifyDegradedDesc')"
                                                />
                                                <div class="flex justify-end">
                                                    <el-button size="small" text @click="clearAiPreview">{{ t('profile.aiClassifyDismissBtn') }}</el-button>
                                                </div>
                                            </template>
                                            <template v-else>
                                                <div class="flex flex-wrap items-center justify-between gap-2 border-b border-[var(--ui-border)] pb-2.5">
                                                    <div class="flex flex-wrap items-center gap-2">
                                                        <span class="text-xs font-medium text-[var(--ui-text-soft)]">{{ t('profile.aiClassifyDecision') }}:</span>
                                                        <el-tag size="small" :type="aiDecisionMeta.type" effect="light" round>
                                                            {{ aiDecisionMeta.label }}
                                                        </el-tag>
                                                    </div>
                                                    <div class="text-xs font-semibold text-primary-600">
                                                        {{ t('profile.aiClassifyConfidence') }}: {{ Math.round(aiPreview.confidence * 100) }}%
                                                    </div>
                                                </div>

                                                <div class="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
                                                    <div>
                                                        <div class="text-[11px] font-medium text-[var(--ui-text-soft)] mb-1">{{ t('profile.aiClassifyDomain') }}</div>
                                                        <div class="flex flex-wrap items-center gap-1.5">
                                                            <el-tag size="small" type="primary" effect="light">
                                                                {{ resolveDomainLabel(aiPreview.domainCode) }}
                                                            </el-tag>
                                                            <span v-if="aiPreview.domainCode" class="text-[10px] text-[var(--ui-text-soft)] font-mono">{{ aiPreview.domainCode }}</span>
                                                        </div>
                                                    </div>
                                                    <div>
                                                        <div class="text-[11px] font-medium text-[var(--ui-text-soft)] mb-1">{{ t('profile.aiClassifyCapabilities') }}</div>
                                                        <div v-if="aiPreview.capabilityCodes.length > 0" class="flex flex-wrap gap-1.5">
                                                            <el-tag
                                                                v-for="capCode in aiPreview.capabilityCodes"
                                                                :key="capCode"
                                                                size="small"
                                                                type="success"
                                                                effect="plain"
                                                            >
                                                                {{ resolveCapabilityLabel(capCode) }}
                                                            </el-tag>
                                                        </div>
                                                        <span v-else class="text-[11px] text-[var(--ui-text-soft)]">{{ t('profile.aiClassifyNoCapabilities') }}</span>
                                                    </div>
                                                </div>

                                                <div v-if="aiPreview.reason" class="text-xs text-[var(--ui-text-muted)] bg-[var(--ui-surface-soft)] rounded-md px-3 py-2">
                                                    <span class="font-semibold text-[var(--ui-text)] mr-1">{{ t('profile.aiClassifyReason') }}:</span>
                                                    <span>{{ aiPreview.reason }}</span>
                                                </div>

                                                <div v-if="!canApplyAiPreview" class="text-[11px] text-amber-600 dark:text-amber-400">
                                                    {{ t('profile.aiClassifyIgnoredHint') }}
                                                </div>

                                                <div class="flex items-center justify-end gap-2 pt-1">
                                                    <el-button size="small" text @click="clearAiPreview">{{ t('profile.aiClassifyDismissBtn') }}</el-button>
                                                    <el-button
                                                        size="small"
                                                        type="primary"
                                                        :loading="aiApplying"
                                                        :disabled="!canApplyAiPreview"
                                                        @click="handleAiClassifyApply"
                                                    >
                                                        {{ t('profile.aiClassifyApplyBtn') }}
                                                    </el-button>
                                                </div>
                                            </template>
                                        </div>
                                    </div>
                                    
                                    <!-- Read-only tags view for public profile -->
                                    <div v-else class="flex flex-wrap gap-2">
                                        <el-tag 
                                          v-for="tag in form.skillTags" 
                                          :key="tag"
                                          type="primary"
                                          effect="light"
                                          round
                                          class="!border-primary-100 !bg-primary-50/50 !text-primary-700"
                                        >
                                          {{ formatTag(tag, locale) }}
                                        </el-tag>
                                        <span v-if="!form.skillTags?.length" class="text-sm text-[var(--ui-text-soft)]">{{ t('profile.noSkillTags') }}</span>
                                    </div>
                                    
                                    <!-- 检测到新实战能力 -->
                                     <div v-if="isOwnProfile && displayRecommendedTags.length > 0" class="rounded-xl border border-amber-200 dark:border-amber-800 bg-gradient-to-br from-amber-50 to-orange-50 dark:from-amber-950/40 dark:to-orange-950/30 p-4">
                                         <div class="flex items-center gap-3 mb-3">
                                             <div class="flex-shrink-0 flex h-9 w-9 items-center justify-center rounded-xl bg-amber-500 shadow-sm">
                                                 <el-icon class="text-white" :size="16"><Promotion /></el-icon>
                                             </div>
                                             <div class="min-w-0 flex-1">
                                                 <div class="text-xs font-bold text-amber-800 dark:text-amber-200">{{ t('profile.newSkillDetected') }}</div>
                                                 <div class="text-[10px] text-amber-600/80 dark:text-amber-400/80 mt-0.5">{{ t('profile.detectedFromAwards') }}</div>
                                             </div>
                                             <el-tag size="small" round type="warning" effect="plain" class="!border-amber-300 dark:!border-amber-700 !text-amber-700 dark:!text-amber-300 shrink-0">
                                                 {{ t('profile.pendingSync', { count: displayRecommendedTags.length }) }}
                                             </el-tag>
                                         </div>
                                         <div class="flex flex-wrap gap-2">
                                             <span
                                                v-for="tag in displayRecommendedTags"
                                                :key="tag"
                                                class="inline-flex items-center gap-1.5 cursor-pointer rounded-full border border-amber-300 dark:border-amber-700 bg-white dark:bg-neutral-800 px-3 py-1.5 text-xs font-medium text-amber-700 dark:text-amber-300 shadow-sm transition-all hover:bg-amber-500 hover:text-white hover:border-amber-500 hover:shadow-md active:scale-95"
                                                @click="handleAddTag(tag)"
                                            >
                                                {{ formatTag(tag, locale) }}
                                                <el-icon :size="12"><Plus /></el-icon>
                                            </span>
                                         </div>
                                     </div>

                                     <!-- Compact Skill Cards -->
                                     <div v-if="form.skillTags && form.skillTags.length > 0" class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3 mt-4">
                                         <div v-for="tag in form.skillTags" :key="tag" 
                                            class="group relative flex flex-col overflow-hidden rounded-xl border border-[var(--ui-border)] bg-[var(--ui-surface-strong)] p-3 transition-all hover:border-primary-200 hover:shadow-md"
                                         >
                                             <div class="flex items-center justify-between mb-2 relative z-10">
                                                 <span class="mr-2 truncate text-xs font-bold text-[var(--ui-text-muted)]">{{ formatTag(tag, locale) }}</span>
                                                 <el-button 
                                                    link 
                                                    type="danger" 
                                                    class="!p-0 opacity-0 group-hover:opacity-100 transition-opacity text-[10px]" 
                                                    @click="handleRemoveTag(tag)"
                                                 >
                                                     {{ t('common.remove') }}
                                                 </el-button>
                                             </div>

                                             <div class="space-y-2 relative z-10">
                                                 <!-- Compact Progress Bar -->
                                                 <div class="relative h-1.5 overflow-hidden rounded-full border border-[var(--ui-border)] bg-[var(--ui-surface-soft)] shadow-inner">
                                                     <div 
                                                        class="absolute top-0 left-0 h-full bg-gradient-to-r from-primary-500 to-blue-600 transition-all duration-500 ease-out rounded-full shadow-[0_0_8px_rgba(37,99,235,0.3)]"
                                                        :style="{ width: `${Math.min(((form.skillXP?.[tag.toLowerCase()] || 0) / 500) * 100, 100)}%` }"
                                                     >
                                                        <div class="absolute inset-0 bg-gradient-to-r from-transparent via-white/20 to-transparent -translate-x-full animate-shimmer"></div>
                                                     </div>
                                                 </div>
                                                 
                                                 <!-- Compact Stats -->
                                                 <div class="flex items-center justify-between text-[9px]">
                                                     <div class="flex items-center gap-2">
                                                         <span class="text-primary-600 font-bold">{{ (form.skillXP?.[tag.toLowerCase()] || 0) }} / 500 XP</span>
                                                         <span class="text-[var(--ui-text-soft)]">|</span>
                                                         <span class="font-bold text-[var(--ui-text-muted)]">{{ t('profile.endorsementsCount', { count: form.endorsements?.[tag.toLowerCase()] || 0 }) }}</span>
                                                     </div>
                                                     <div class="flex items-center gap-0.5">
                                                         <el-icon v-for="i in (form.skillLevels[tag.toLowerCase()] || 0)" :key="i" class="text-amber-400" :size="8"><StarFilled /></el-icon>
                                                     </div>
                                                 </div>
                                             </div>
                                         </div>
                                     </div>
                                 </div>
                            </el-form-item>
                        </div>
                    </div>

                    <div v-if="isOwnProfile" class="mt-6 flex justify-end border-t border-[var(--ui-border)] pt-4">
                         <el-button @click="$router.back()">{{ t('common.cancel') }}</el-button>
                         <el-button type="primary" @click="handleSubmit" :loading="loading" :icon="Check" class="!bg-primary-600 !border-primary-600">
                             {{ t('common.save') }} {{ t('profile.changes') }}
                         </el-button>
                    </div>
                </el-form>
              </div>
            </section>

            <!-- Recommended Competitions -->
            <section v-if="canSeeRecommendations && (recommendedCompetitions?.length ?? 0) > 0" class="ui-panel mt-6 animate-fade-in">
                <div class="ui-panel__header flex items-center justify-between bg-[var(--ui-surface-soft)]">
                    <div class="flex items-center gap-2">
                        <el-icon class="text-primary-600"><Medal /></el-icon>
                        <h3 class="text-sm font-bold tracking-tight text-[var(--ui-text)]">{{ t('profile.recommendedCompetitions') }}</h3>
                    </div>
                    <el-tag size="small" type="info" effect="plain" class="!border-[var(--ui-border)] !text-[var(--ui-text-soft)]">
                        {{ recommendedCompetitions?.length || 0 }} {{ t('competition.list.title') }}
                    </el-tag>
                </div>
                <div class="ui-panel__body">
                    <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
                        <div v-for="comp in recommendedCompetitions" :key="comp.id" 
                            class="group cursor-pointer rounded-lg border border-[var(--ui-border)] bg-[var(--ui-surface-strong)] p-4 transition-all hover:border-primary-200 hover:bg-primary-50/30"
                            @click="$router.push(`/competition/${comp.id}`)"
                        >
                            <div class="flex items-start justify-between mb-2">
                                <h4 class="line-clamp-1 text-sm font-bold text-[var(--ui-text)] transition-colors group-hover:text-primary-600">{{ comp.title }}</h4>
                                <el-tag size="small" effect="dark" :type="getMatchPercent(comp.matchScore) >= 80 ? 'success' : 'warning'" class="!border-none !scale-90">
                                    {{ getMatchPercent(comp.matchScore) }}%
                                </el-tag>
                            </div>
                            <p class="mb-3 h-8 line-clamp-2 text-xs text-[var(--ui-text-soft)]">{{ comp.description }}</p>
                            <div class="flex flex-wrap gap-1">
                                <el-tag v-for="tag in getCompetitionTagLabels(comp)" :key="tag" size="small" class="!border-[var(--ui-border)] !bg-[var(--ui-surface-soft)] !text-[var(--ui-text-muted)]">
                                    {{ tag }}
                                </el-tag>
                            </div>
                        </div>
                    </div>
                </div>
            </section>
        </div>
    </div>
  </PageShell>
</template>

<style scoped>
@keyframes shimmer {
  0% { transform: translateX(-100%); }
  100% { transform: translateX(100%); }
}

.animate-shimmer {
  animation: shimmer 2s infinite linear;
}
</style>

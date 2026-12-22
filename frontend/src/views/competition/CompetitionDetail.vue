<script setup lang="ts">
import { ref, onMounted, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { 
    getCompetitionById, 
    reserveCompetition,
    announceCompetitionResults,
    cancelCompetition,
    startCompetitionReview
} from '@/api/competition'
import { getPublicReviewsByWork } from '@/api/review'
import { createTeam, getTeamsByCompetition, joinTeam, submitTeamRegistration } from '@/api/team'
import { submitWork, getWorksByCompetition, setFinalVersion, rollbackVersion } from '@/api/work'
import { createAppeal, remindCaptainToAppeal } from '@/api/appeal'
import { uploadFile } from '@/api/user'
import { getMatchingExperts } from '@/api/expert'
import { useAuthStore } from '@/stores/auth'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { Trophy, Calendar, Timer, Document, User, Medal, School, Loading, MagicStick, StarFilled } from '@element-plus/icons-vue'
import { getRoleColorClass, getAvatarUrl, getUserDisplayName } from '@/utils/user'
import { formatTag } from '@/utils/tagUtils'
import { getUserDisplayTagLabels, getVerifiedTagNameSet } from '@/utils/tagProfile'
import { getStatusConfig } from '@/utils/competitionUtils'
import PageShell from '@/components/ui/PageShell.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import FormPanel from '@/components/ui/FormPanel.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import VerifiedTagList from '@/components/ui/VerifiedTagList.vue'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const { t, locale } = useI18n()

const competition = ref<any>(null)
const loading = ref(false)
const reserveLoading = ref(false)
const teams = ref<any[]>([])
const teamLoading = ref(false)
const createTeamDialogVisible = ref(false)
const createTeamForm = ref({
  name: '',
  slogan: ''
})
const createTeamLoading = ref(false)
const personalRegistrationLoading = ref(false)

const submitWorkDialogVisible = ref(false)
const submitWorkForm = ref({
    title: '',
    description: '',
    fileUrl: ''
})
const submitWorkLoading = ref(false)

const appealDialogVisible = ref(false)
const appealForm = ref({
    workId: null as number | null,
    reason: '',
    fileUrl: ''
})
const appealLoading = ref(false)
const appealUploading = ref(false)
const appealEvidenceInputRef = ref<HTMLInputElement | null>(null)

const works = ref<any[]>([])
const worksLoading = ref(false)
const reviewDialogVisible = ref(false)
const selectedWorkReviews = ref<any[]>([])
const selectedWorkTitle = ref('')
const reviewLoading = ref(false)
const autoOpenedAppealWorkId = ref<number | null>(null)

const competitionId = computed(() => Number(route.params.id))

const isAdmin = computed(() => {
    if (!authStore.user) return false
    const roles = authStore.user.roles || []
    return roles.includes('ROLE_ADMIN') || roles.includes('ROLE_DEPT_ADMIN')
})

const matchingExperts = ref<any[]>([])
const expertLoading = ref(false)

const getExpertDisplayTags = (expert: any) => {
    return getUserDisplayTagLabels(expert)
}

const getExpertVerifiedTags = (expert: any) => {
    return getVerifiedTagNameSet(expert)
}

onMounted(() => {
    console.log('CompetitionDetail mounted, ID:', route.params.id, 'Parsed ID:', competitionId.value)
    if (isNaN(competitionId.value) || competitionId.value <= 0) {
        console.error('Invalid competition ID:', route.params.id)
        ElMessage.error(t('common.status.failed'))
        router.push('/')
        return
    }
    fetchCompetition()
})

watch(() => competitionId.value, (newId) => {
    if (newId > 0) {
        fetchCompetition()
    }
})

const resolveAppealWorkIdFromQuery = () => {
    const raw = route.query.openAppealWorkId
    const value = Array.isArray(raw) ? raw[0] : raw
    if (!value) return null
    const parsed = Number(value)
    return Number.isFinite(parsed) && parsed > 0 ? parsed : null
}

const maybeOpenAppealFromQuery = () => {
    const workId = resolveAppealWorkIdFromQuery()
    if (!workId || autoOpenedAppealWorkId.value === workId) return

    const targetRow = resultsData.value.find(row => row.id === workId)
    if (!targetRow || !isCaptainOfTeam(targetRow)) return

    autoOpenedAppealWorkId.value = workId
    openAppealDialog(targetRow)

    const nextQuery = { ...route.query }
    delete nextQuery.openAppealWorkId
    router.replace({ path: route.path, query: nextQuery })
}

const fetchMatchingExperts = async () => {
    if (!isAdmin.value || isNaN(competitionId.value) || competitionId.value <= 0) return
    expertLoading.value = true
    try {
        console.log('Fetching matching experts for competition:', competitionId.value)
        const response: any = await getMatchingExperts(competitionId.value)
        matchingExperts.value = response
    } catch (error) {
        console.error('Failed to fetch matching experts', error)
    } finally {
        expertLoading.value = false
    }
}

const isRegistrationNotStarted = computed(() => {
    if (!competition.value) return false
    const now = new Date()
    return competition.value.status === 'PUBLISHED' && 
           competition.value.regStartTime && new Date(competition.value.regStartTime) > now
})

const isRegistrationClosed = computed(() => {
    if (!competition.value) return false
    const now = new Date()
    // Only registration status and not expired is considered "open"
    if (competition.value.status === 'REGISTRATION') {
        return competition.value.regEndTime && new Date(competition.value.regEndTime) < now
    }
    // Other states after publication that are not "registration not started" are considered "registration closed"
    const closedStatuses = ['PREPARING', 'ONGOING', 'REVIEWING', 'RESULT_ANNOUNCED', 'ENDED', 'CANCELLED']
    return closedStatuses.includes(competition.value.status)
})

const isCompetitionStarted = computed(() => {
    if (!competition.value) return false
    const now = new Date()
    const startedStatuses = ['REGISTRATION', 'PREPARING', 'ONGOING']
    const forbiddenStatuses = ['REVIEWING', 'RESULT_ANNOUNCED', 'ENDED', 'CANCELLED']
    if (forbiddenStatuses.includes(competition.value.status)) return false
    return startedStatuses.includes(competition.value.status) || 
           (competition.value.compStartTime && new Date(competition.value.compStartTime) < now)
})

const isCompetitionEnded = computed(() => {
    if (!competition.value) return false
    const now = new Date()
    const endedStatuses = ['REVIEWING', 'RESULT_ANNOUNCED', 'ENDED']
    return endedStatuses.includes(competition.value.status) || 
           (competition.value.compEndTime && new Date(competition.value.compEndTime) < now)
})

const isResultVisible = computed(() => {
    if (!competition.value) return false
    const now = new Date()
    const visibleStatuses = ['RESULT_ANNOUNCED', 'ENDED']
    return visibleStatuses.includes(competition.value.status) || 
           (competition.value.conclusionTime && new Date(competition.value.conclusionTime) < now)
})

const timelineEvents = computed(() => {
    if (!competition.value) return []
    const events = [
        {
            timestamp: competition.value.regStartTime,
            content: t('competition.milestones.registrationStart'),
            type: competition.value.regStartTime && new Date(competition.value.regStartTime) <= new Date() ? 'success' : 'primary'
        },
        {
            timestamp: competition.value.regEndTime,
            content: t('competition.milestones.registrationEnd'),
            type: competition.value.regEndTime && new Date(competition.value.regEndTime) <= new Date() ? 'success' : 'primary'
        },
        {
            timestamp: competition.value.compStartTime,
            content: t('competition.milestones.competitionStart'),
            type: competition.value.compStartTime && new Date(competition.value.compStartTime) <= new Date() ? 'success' : 'primary'
        },
        {
            timestamp: competition.value.compEndTime,
            content: t('competition.milestones.competitionEnd'),
            type: competition.value.compEndTime && new Date(competition.value.compEndTime) <= new Date() ? 'success' : 'primary'
        },
        {
            timestamp: competition.value.reviewStartTime,
            content: t('competition.milestones.reviewStart'),
            type: competition.value.reviewStartTime && new Date(competition.value.reviewStartTime) <= new Date() ? 'success' : 'primary'
        },
        {
            timestamp: competition.value.reviewEndTime,
            content: t('competition.milestones.reviewEnd'),
            type: competition.value.reviewEndTime && new Date(competition.value.reviewEndTime) <= new Date() ? 'success' : 'primary'
        },
        {
            timestamp: competition.value.conclusionTime,
            content: t('competition.milestones.conclusion'),
            type: competition.value.conclusionTime && new Date(competition.value.conclusionTime) <= new Date() ? 'success' : 'primary'
        },
        {
            timestamp: competition.value.createTime,
            content: t('competition.milestones.created'),
            type: competition.value.createTime && new Date(competition.value.createTime) <= new Date() ? 'success' : 'primary'
        }
    ]
    
    // Sort events that have timestamps, and put TBD ones at the end (or where they belong)
    return events.sort((a, b) => {
        if (!a.timestamp && !b.timestamp) return 0
        if (!a.timestamp) return 1
        if (!b.timestamp) return -1
        return new Date(a.timestamp).getTime() - new Date(b.timestamp).getTime()
    })
})

const handleAppeal = async () => {
    if (!appealForm.value.workId) {
        ElMessage.error(t('common.status.failed'))
        return
    }

    if (!appealForm.value.reason.trim()) {
        ElMessage.warning(t('appeal.reasonPlaceholder'))
        return
    }
    
    appealLoading.value = true
    try {
        await createAppeal(appealForm.value as any)
        ElMessage.success(t('appeal.success'))
        appealDialogVisible.value = false
        // Reset form
        appealForm.value = {
            workId: null,
            reason: '',
            fileUrl: ''
        }
    } catch (e: any) {
        ElMessage.error(e.message || t('common.status.failed'))
    } finally {
        appealLoading.value = false
    }
}

const handleRemindCaptain = async (work: any) => {
    try {
        await ElMessageBox.confirm(
            t('appeal.remindConfirm'),
            t('common.confirm'),
            { type: 'info' }
        )
        await remindCaptainToAppeal(work.id)
        ElMessage.success(t('appeal.remindSuccess'))
    } catch (e: any) {
        if (e !== 'cancel') {
            ElMessage.error(e.message || t('common.status.failed'))
        }
    }
}

const triggerAppealEvidenceUpload = () => {
    appealEvidenceInputRef.value?.click()
}

const handleAppealEvidenceChange = async (event: Event) => {
    const target = event.target as HTMLInputElement
    const file = target.files?.[0]
    if (!file) return

    const allowedTypes = ['image/jpeg', 'image/png', 'image/webp', 'application/pdf']
    const isAllowedType = allowedTypes.includes(file.type)
    const isLt10M = file.size / 1024 / 1024 < 10

    if (!isAllowedType) {
        ElMessage.error(t('appeal.uploadFormatError'))
        target.value = ''
        return
    }

    if (!isLt10M) {
        ElMessage.error(t('appeal.uploadSizeError'))
        target.value = ''
        return
    }

    const formData = new FormData()
    formData.append('file', file)

    appealUploading.value = true
    try {
        const response: any = await uploadFile(formData)
        appealForm.value.fileUrl = response
        ElMessage.success(t('appeal.uploadSuccess'))
    } catch (error: any) {
        ElMessage.error(error.message || t('common.status.failed'))
    } finally {
        appealUploading.value = false
        target.value = ''
    }
}

const openAppealDialog = (work: any) => {
    appealForm.value = {
        workId: work.id,
        reason: '',
        fileUrl: ''
    }
    appealDialogVisible.value = true
}

const resultsData = computed(() => {
    if (!teams.value.length) return []
    // 仅显示报名成功、参赛中、已结束的参赛队伍，或者已有奖项的队伍
    const participatingStatuses = ['APPROVED', 'COMPETING', 'ENDED']
    return teams.value
        .filter(team => participatingStatuses.includes(team.status) || !!team.award)
        .map(team => {
            const work = works.value.find(w => w.teamId === team.id)
            return {
                id: work ? work.id : null,
                teamId: team.id,
                teamName: team.name,
                // 优先使用 team 对象中的作品信息，如果不存在则从 works 数组中查找
                title: team.workTitle || (work ? work.title : '-'),
                score: (team.score !== undefined && team.score !== null) ? team.score : (work ? work.score : null),
                award: team.award,
                members: team.members
            }
        })
})

watch(
    () => [route.query.openAppealWorkId, resultsData.value.length, teamLoading.value, worksLoading.value],
    () => {
        maybeOpenAppealFromQuery()
    },
    { immediate: true }
)

const isStudent = computed(() => {
    return authStore.user?.roles?.includes('ROLE_STUDENT')
})

const winners = computed(() => {
    return teams.value.filter(t => t.award)
})

const groupedWinners = computed(() => {
    const groups: Record<string, any[]> = {}
    winners.value.forEach(winner => {
        const award = winner.award || 'OTHERS'
        if (!groups[award]) {
            groups[award] = []
        }
        groups[award].push(winner)
    })
    
    // If competition award params exist, use them to order the groups
    if (competition.value?.awardParams) {
        const orderedGroups: Record<string, any[]> = {}
        competition.value.awardParams.forEach((param: any) => {
            if (groups[param.name]) {
                orderedGroups[param.name] = groups[param.name]
                delete groups[param.name]
            }
        })
        // Add any remaining groups that weren't in awardParams
        return { ...orderedGroups, ...groups }
    }
    
    return groups
})

const isTopAward = (awardName: string) => {
    return awardName.includes('一') || awardName.includes('特') || 
           awardName.toLowerCase().includes('first') || 
           awardName.toLowerCase().includes('grand') ||
           awardName.includes('金') || 
           awardName.toLowerCase().includes('gold')
}

const getLocalizedAward = (awardName: string) => {
    return t(`competition.awards.${awardName}`) === `competition.awards.${awardName}` 
        ? awardName 
        : t(`competition.awards.${awardName}`)
}

const canReview = computed(() => {
    if (!authStore.user || !competition.value) return false
    const hasReviewRole = authStore.user.roles.includes('ROLE_TEACHER') || 
                         authStore.user.roles.includes('ROLE_ADMIN') ||
                         authStore.user.roles.includes('ROLE_EXPERT')
    return hasReviewRole && competition.value.status === 'REVIEWING'
})

const canReserve = computed(() => {
    if (!competition.value || !authStore.user) return false
    return competition.value.status === 'PUBLISHED'
})

const handleStatusTransition = async (action: 'announce' | 'cancel' | 'start-review') => {
    try {
        let confirmText = ''
        
        switch (action) {
            case 'announce': confirmText = t('competition.actionConfirms.announce'); break
            case 'cancel': confirmText = t('competition.actionConfirms.cancel'); break
            case 'start-review': confirmText = t('competition.actionConfirms.startReview'); break
        }

        if (confirmText) {
            await ElMessageBox.confirm(confirmText, t('common.confirm'), { type: 'warning' })
        }

        loading.value = true
        switch (action) {
            case 'announce': await announceCompetitionResults(competitionId.value); break
            case 'cancel': await cancelCompetition(competitionId.value); break
            case 'start-review': await startCompetitionReview(competitionId.value); break
        }

        ElMessage.success(t('common.success'))
        await fetchCompetition()
    } catch (e: any) {
        if (e !== 'cancel') console.error(e)
    } finally {
        loading.value = false
    }
}

const getTeamStatusType = (status: string) => {
    switch (status) {
        case 'GATHERING': return 'primary'
        case 'APPROVED': return 'success'
        case 'COMPETING': return 'danger'
        case 'ENDED': return 'info'
        default: return 'info'
    }
}

const handleReserve = async () => {
    try {
        await ElMessageBox.confirm(
            t('competition.reserveConfirm'),
            t('common.confirm'),
            {
                confirmButtonText: t('common.confirm'),
                cancelButtonText: t('common.cancel'),
                type: 'info'
            }
        )
        
        reserveLoading.value = true
        await reserveCompetition(competitionId.value)
        ElMessage.success(t('competition.reserveSuccess'))
    } catch (e: any) {
        if (e !== 'cancel') {
            console.error(e)
        }
    } finally {
        reserveLoading.value = false
    }
}

const handleViewReviews = async (row: any) => {
    selectedWorkTitle.value = row.title
    reviewLoading.value = true
    reviewDialogVisible.value = true
    try {
        const res: any = await getPublicReviewsByWork(row.id)
        selectedWorkReviews.value = res
    } catch (e: any) {
        ElMessage.error(e.message || '获取评审记录失败')
        reviewDialogVisible.value = false
    } finally {
        reviewLoading.value = false
    }
}

const fetchWorks = async () => {
    if (!competitionId.value || competitionId.value <= 0) return
    worksLoading.value = true
    try {
        const res: any = await getWorksByCompetition(competitionId.value)
        works.value = res
    } catch (e) {
        console.error(e)
    } finally {
        worksLoading.value = false
    }
}

const fetchCompetition = async () => {
  if (!competitionId.value || competitionId.value <= 0) return
  loading.value = true
  try {
    console.log('Calling getCompetitionById with ID:', competitionId.value)
    const response: any = await getCompetitionById(competitionId.value)
    console.log('Received response for competition:', response)
    competition.value = response
    
    // Fetch related data after competition info is loaded
    fetchTeams()
    fetchMatchingExperts()
    fetchWorks()
  } catch (error) {
    console.error('Failed to fetch competition:', error)
    ElMessage.error(t('common.status.failed'))
    router.push('/')
  } finally {
    loading.value = false
  }
}

const fetchTeams = async () => {
  if (!competitionId.value || competitionId.value <= 0) return
  teamLoading.value = true
  try {
    const response: any = await getTeamsByCompetition(competitionId.value, isCompetitionEnded.value)
    teams.value = response
  } catch (error) {
    console.error('Failed to fetch teams:', error)
  } finally {
    teamLoading.value = false
  }
}

const handleCreateTeam = async () => {
  if (!createTeamForm.value.name) {
    ElMessage.warning(t('recruitment.fillRequired'))
    return
  }
  createTeamLoading.value = true
  try {
    await createTeam({
      competitionId: competitionId.value,
      name: createTeamForm.value.name,
      slogan: createTeamForm.value.slogan
    })
    ElMessage.success(t('common.success'))
    createTeamDialogVisible.value = false
    createTeamForm.value = { name: '', slogan: '' }
    fetchTeams()
  } catch (error: any) {
    ElMessage.error(error.message || t('common.status.failed'))
  } finally {
    createTeamLoading.value = false
  }
}

const handlePersonalRegistration = async () => {
  try {
    await ElMessageBox.confirm(
      t('competition.personalRegistrationConfirm'),
      t('competition.personalRegistration'),
      {
        confirmButtonText: t('common.confirm'),
        cancelButtonText: t('common.cancel'),
        type: 'info'
      }
    )

    personalRegistrationLoading.value = true
    const teamResponse: any = await createTeam({
      competitionId: competitionId.value,
      name: getUserDisplayName(authStore.user) || t('competition.personalTeamName'),
      slogan: t('competition.personalTeamSlogan')
    })
    
    // Automatically submit registration for personal teams
    if (teamResponse && teamResponse.id) {
      await submitTeamRegistration(teamResponse.id)
    }
    
    ElMessage.success(t('common.success'))
    fetchTeams()
  } catch (error: any) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || t('common.status.failed'))
    }
  } finally {
    personalRegistrationLoading.value = false
  }
}

const handleJoinTeam = async (team: any) => {
  try {
    await ElMessageBox.confirm(
      t('competition.joinConfirm', { name: team.name }),
      t('recruitment.join'),
      {
        confirmButtonText: t('recruitment.join'),
        cancelButtonText: t('common.cancel'),
        type: 'info',
      }
    )
    
    await joinTeam(team.id)
    ElMessage.success(t('recruitment.joinSuccess'))
    fetchTeams()
  } catch (error: any) {
    if (error !== 'cancel') {
        ElMessage.error(error.message || t('common.status.failed'))
    }
  }
}

const isUserInTeam = (row: any) => {
    if (!authStore.user) return false
    const team = teams.value.find(t => t.id === row.teamId)
    if (!team) return false
    return team.members.some((m: any) => m.uid === authStore.user?.uid)
}

const isCaptainOfTeam = (row: any) => {
    if (!authStore.user) return false
    const team = teams.value.find(t => t.id === row.teamId)
    if (!team) return false
    return team.captainUid === authStore.user.uid
}

const hasJoinedAnyTeam = computed(() => {
    if (!authStore.user) return false
    
    // 教师不受此限制
    const isTeacher = authStore.user.roles?.includes('ROLE_TEACHER')
    if (isTeacher) return false

    return teams.value.some(team => team.members.some((m: any) => m.uid === authStore.user?.uid && m.role !== 'ADVISOR'))
})

const myTeam = computed(() => {
    if (!authStore.user) return null
    return teams.value.find(team => team.members.some((m: any) => m.uid === authStore.user?.uid))
})

const myWork = computed(() => {
    if (!myTeam.value) return null
    return works.value.find(work => work.teamId === myTeam.value.id) || null
})

const isCaptain = computed(() => {
    if (!myTeam.value || !authStore.user) return false
    return myTeam.value.captainUid === authStore.user.uid
})

const myResultRow = computed(() => {
    if (!myTeam.value) return null
    return resultsData.value.find(row => row.teamId === myTeam.value?.id) || null
})

const canAppealCurrentWork = computed(() => {
    return Boolean(
        isStudent.value &&
        isCaptain.value &&
        myResultRow.value?.id &&
        myResultRow.value?.score !== null
    )
})

const canRemindCaptainCurrentWork = computed(() => {
    return Boolean(
        isStudent.value &&
        !isCaptain.value &&
        myResultRow.value?.id &&
        myResultRow.value?.score !== null &&
        isUserInTeam(myResultRow.value)
    )
})

const handleSubmitWork = async () => {
    if (!myTeam.value) return
    if (!submitWorkForm.value.title || !submitWorkForm.value.fileUrl) {
        ElMessage.warning(t('recruitment.fillRequired'))
        return
    }
    
    submitWorkLoading.value = true
    try {
        await submitWork({
            teamId: myTeam.value.id,
            title: submitWorkForm.value.title,
            description: submitWorkForm.value.description,
            fileUrl: submitWorkForm.value.fileUrl
        })
        ElMessage.success(t('common.success'))
        submitWorkDialogVisible.value = false
        submitWorkForm.value = { title: '', description: '', fileUrl: '' }
        // Refresh to get latest work and versions
        fetchTeams()
        fetchWorks()
    } catch (error: any) {
        ElMessage.error(error.message || t('common.status.failed'))
    } finally {
        submitWorkLoading.value = false
    }
}

const handleSetFinalVersion = async (workId: number, versionId: number) => {
    try {
        await setFinalVersion(workId, versionId)
        ElMessage.success(t('common.success'))
        fetchWorks()
    } catch (error: any) {
        ElMessage.error(error.message || t('common.status.failed'))
    }
}

const handleRollbackVersion = async (workId: number, versionId: number) => {
    try {
        await ElMessageBox.confirm(
            t('work.rollbackConfirm'),
            t('common.warning'),
            { type: 'warning' }
        )
        await rollbackVersion(workId, versionId)
        ElMessage.success(t('common.success'))
        fetchWorks()
    } catch (error: any) {
        if (error !== 'cancel') {
            ElMessage.error(error.message || t('common.status.failed'))
        }
    }
}

const openSubmitWorkDialog = () => {
    submitWorkForm.value = {
        title: myWork.value?.title || '',
        description: myWork.value?.description || '',
        fileUrl: myWork.value?.fileUrl || ''
    }
    submitWorkDialogVisible.value = true
}

const getLevelLabel = (level: string) => {
    return t(`competition.levels.${level}`) || level
}

const getTypeLabel = (type: string) => {
    return t(`competition.types.${type}`) || type
}
</script>

<template>
  <PageShell
    :title="t('competition.detail')"
    :subtitle="competition?.hostUnit || t('competition.description')"
    max-width="1280px"
    v-loading="loading"
  >
    <template #eyebrow>{{ t('nav.competitions') }}</template>
    <template #actions>
      <el-button
        v-if="canReserve"
        type="primary"
        :loading="reserveLoading"
        @click="handleReserve"
        class="!px-6"
      >
        {{ t('competition.reserve') }}
      </el-button>
    </template>
    <!-- Sticky Page Header -->
    <div v-if="competition" class="sticky top-0 z-50 bg-white/90 dark:bg-neutral-900/90 backdrop-blur-md px-4 sm:px-6 py-3 mb-6 border border-[var(--ui-border)] shadow-sm rounded-[18px]">
        <el-page-header @back="router.back()" :title="t('common.back')">
            <template #content>
                <div class="flex items-center gap-3 min-w-0">
                    <span class="text-base sm:text-lg font-bold truncate max-w-[200px] sm:max-w-[400px] text-gray-900 dark:text-neutral-100">{{ competition.title }}</span>
                </div>
            </template>
            <template #extra>
                <div class="flex flex-wrap items-center gap-2 sm:gap-3">
                    <StatusBadge :status="competition.status" :label="t(`competition.status.${competition.status}`)" />
                    <div class="h-4 w-px bg-gray-200 dark:bg-neutral-700 mx-2"></div>

                    <!-- Status Transition Buttons -->
                    <div class="flex items-center gap-2">
                        <!-- Admin: Announce Results -->
                        <el-button 
                            v-if="competition.status === 'REVIEWING' && isAdmin" 
                            type="success" 
                            @click="handleStatusTransition('announce')"
                        >
                            {{ t('competition.actions.announceResults') }}
                        </el-button>

                        <!-- Admin: Start Review -->
                        <el-button 
                            v-if="(competition.status === 'ONGOING' || competition.status === 'PUBLISHED') && isAdmin" 
                            type="warning" 
                            @click="handleStatusTransition('start-review')"
                        >
                            {{ t('competition.actions.startReview') }}
                        </el-button>

                        <!-- Admin/Creator: Cancel -->
                        <el-button 
                            v-if="['PUBLISHED', 'REGISTRATION'].includes(competition.status) && (isAdmin || authStore.user?.uid === competition.createdBy)" 
                            type="danger" 
                            plain
                            @click="handleStatusTransition('cancel')"
                        >
                            {{ t('competition.actions.cancel') }}
                        </el-button>
                    </div>
                </div>
            </template>
        </el-page-header>
    </div>

    <div v-if="competition" class="max-w-5xl mx-auto space-y-6">
      <!-- Main Info Card -->
      <div class="bg-[var(--ui-surface-strong)] rounded-xl border border-[var(--ui-border)] shadow-sm p-5 sm:p-8 relative overflow-hidden group hover:shadow-md transition-shadow duration-300">
        <!-- Background Decoration -->
        <div class="absolute top-0 right-0 w-64 h-64 bg-primary-50/50 dark:bg-primary-900/10 rounded-full blur-3xl -translate-y-1/2 translate-x-1/2 pointer-events-none"></div>

        <div class="relative z-10">
            <!-- Tags Row -->
            <div class="flex flex-wrap gap-2 mb-4">
                <span v-if="competition.level" class="px-2.5 py-1 bg-primary-50 dark:bg-primary-900/30 text-primary-600 dark:text-primary-400 text-xs rounded-md border border-primary-100 dark:border-primary-800 font-medium flex items-center gap-1">
                    <el-icon><Medal /></el-icon>
                    {{ getLevelLabel(competition.level) }}
                </span>
                <span v-if="competition.type" class="px-2.5 py-1 bg-green-50 dark:bg-green-900/30 text-green-600 dark:text-green-400 text-xs rounded-md border border-green-100 dark:border-green-800 font-medium flex items-center gap-1">
                    <el-icon><Trophy /></el-icon>
                    {{ getTypeLabel(competition.type) }}
                </span>
                <span v-for="tag in competition.tags" :key="tag" class="px-2.5 py-1 bg-[var(--ui-surface-soft)] text-[var(--ui-text-soft)] text-xs rounded-md border border-[var(--ui-border)]">
                    #{{ formatTag(tag, locale) }}
                </span>
            </div>

            <!-- Title -->
            <h1 class="text-2xl sm:text-3xl font-bold text-[var(--ui-text)] mb-4 leading-tight">{{ competition.title }}</h1>

            <!-- Host & Meta -->
            <div class="flex flex-wrap items-center gap-4 sm:gap-6 text-sm text-[var(--ui-text-soft)] mb-8 border-b border-[var(--ui-border)] pb-6 sm:pb-8">
                <div class="flex items-center gap-2">
                    <el-icon class="text-[var(--ui-text-soft)]"><School /></el-icon>
                    <span class="font-medium text-[var(--ui-text-muted)]">{{ competition.hostUnit }}</span>
                </div>
                <div v-if="competition.teamsCount !== undefined" class="flex items-center gap-2">
                    <el-icon class="text-[var(--ui-text-soft)]"><User /></el-icon>
                    <span>{{ competition.teamsCount }} {{ t('competition.teamsJoined') }}</span>
                </div>
            </div>

            <!-- Details Tabs -->
            <div class="mt-8">
                <div class="grid grid-cols-1 lg:grid-cols-3 gap-8">
                    <!-- Left: Description & Rules -->
                    <div class="lg:col-span-2 space-y-8">
                        <div>
                            <div class="flex items-center gap-2 mb-4 text-[var(--ui-text)]">
                                <el-icon class="text-primary-500"><Document /></el-icon>
                                <h3 class="font-bold text-lg">{{ t('competition.description') }}</h3>
                            </div>
                            <div class="text-[var(--ui-text-muted)] leading-relaxed rich-text-content" v-html="competition.description"></div>
                        </div>

                        <div>
                            <div class="flex items-center gap-2 mb-4 text-[var(--ui-text)]">
                                <el-icon class="text-primary-500"><Calendar /></el-icon>
                                <h3 class="font-bold text-lg">{{ t('competition.rules') }}</h3>
                            </div>
                            <div class="text-[var(--ui-text-muted)] leading-relaxed rich-text-content" v-html="competition.rules"></div>
                        </div>

                        <!-- Participation Requirements -->
                        <div class="bg-[var(--ui-surface-soft)] rounded-xl p-6 border border-[var(--ui-border)]">
                             <h3 class="flex items-center gap-2 text-lg font-bold text-[var(--ui-text)] mb-4">
                                <el-icon class="text-primary-600 dark:text-primary-400"><User /></el-icon>
                                {{ t('competition.participationRequirements') }}
                            </h3>
                            <div class="grid grid-cols-1 md:grid-cols-2 gap-6">
                                 <div class="flex flex-col">
                                     <span class="text-sm text-[var(--ui-text-soft)] mb-1">{{ t('competition.teamSize') }}</span>
                                     <span class="font-medium text-[var(--ui-text)]">
                                         {{ competition.minTeamMembers || 1 }} - {{ competition.maxParticipants || 5 }} {{ t('common.people') }}
                                     </span>
                                 </div>
                            </div>
                        </div>
                    </div>

                    <!-- Right: Timeline -->
                    <div class="space-y-8 sticky-sidebar">
                        <!-- Timeline -->
                        <div class="bg-[var(--ui-surface-soft)] rounded-xl p-6 border border-[var(--ui-border)]">
                            <div class="flex items-center gap-2 mb-6 text-[var(--ui-text)]">
                                <el-icon class="text-primary-500"><Timer /></el-icon>
                                <h3 class="font-bold text-lg">{{ t('competition.timeline') }}</h3>
                            </div>
                            <el-timeline>
                                <el-timeline-item
                                    v-for="(event, index) in timelineEvents"
                                    :key="index"
                                    :type="event.type"
                                    :timestamp="event.timestamp ? new Date(event.timestamp).toLocaleString(locale === 'zh' ? 'zh-CN' : 'en-US') : t('common.tbd')"
                                    size="large"
                                >
                                    {{ event.content }}
                                </el-timeline-item>
                            </el-timeline>
                        </div>
                    </div>
                </div>

                <!-- Scoring & Awards -->
                <div class="grid grid-cols-1 md:grid-cols-2 gap-6">
                    <!-- Scoring Criteria -->
                    <div class="bg-[var(--ui-surface-strong)] rounded-xl border border-[var(--ui-border)] p-6 shadow-sm">
                        <h3 class="flex items-center gap-2 text-lg font-bold text-[var(--ui-text)] mb-4">
                            <el-icon class="text-primary-600 dark:text-primary-400"><Document /></el-icon>
                            {{ t('competition.scoringCriteria') }}
                        </h3>
                        <ul v-if="competition.scoringParams && competition.scoringParams.length > 0" class="space-y-3">
                            <li v-for="(param, index) in competition.scoringParams" :key="index" class="flex justify-between items-center pb-2 border-b border-[var(--ui-border)] last:border-0">
                                <span class="text-[var(--ui-text-muted)]">{{ param.name }}</span>
                                <span class="font-semibold text-primary-600 dark:text-primary-400">{{ (Number(param.weight) * 100).toFixed(0) }}%</span>
                            </li>
                        </ul>
                        <div v-else class="text-[var(--ui-text-soft)] text-sm py-4 text-center">
                            {{ t('common.noData') }}
                        </div>
                    </div>

                    <!-- Awards Settings -->
                    <div class="bg-[var(--ui-surface-strong)] rounded-xl border border-[var(--ui-border)] p-6 shadow-sm">
                        <h3 class="flex items-center gap-2 text-lg font-bold text-[var(--ui-text)] mb-4">
                            <el-icon class="text-primary-600 dark:text-primary-400"><Trophy /></el-icon>
                            {{ t('competition.awardSettings') }}
                        </h3>
                        <ul v-if="competition.awardParams && competition.awardParams.length > 0" class="space-y-3">
                            <li v-for="(param, index) in competition.awardParams" :key="index" class="flex justify-between items-center pb-2 border-b border-[var(--ui-border)] last:border-0">
                                <span class="text-[var(--ui-text-muted)]">{{ param.name }}</span>
                                <span class="font-semibold text-orange-600 dark:text-orange-500">{{ param.count }} {{ t('common.teams') }}</span>
                            </li>
                        </ul>
                        <div v-else class="text-[var(--ui-text-soft)] text-sm py-4 text-center">
                            {{ t('common.noData') }}
                        </div>
                    </div>
                </div>
            </div>

            <!-- Action Buttons -->
            <div class="mt-8 pt-8 border-t border-[var(--ui-border)] flex flex-wrap gap-3 sm:gap-4">
                <el-button 
                    v-if="isCaptain && isCompetitionStarted" 
                    type="success" 
                    class="!rounded-full"
                    @click="openSubmitWorkDialog"
                >
                    {{ t('competition.submitWork') }}
                </el-button>
                <el-button 
                    v-if="canReview" 
                    type="warning" 
                    class="!rounded-full"
                    @click="router.push(`/competition/${competition.id}/review`)"
                >
                    {{ t('competition.reviewWorks') }}
                </el-button>
            </div>
        </div>
      </div>

      <!-- Results Section -->
      <div v-if="isCompetitionEnded" class="bg-white dark:bg-neutral-800 rounded-xl border border-gray-100 dark:border-neutral-700 shadow-sm p-6 overflow-hidden">
        <div class="flex flex-wrap items-center justify-between gap-4 mb-6">
            <div class="flex items-center gap-3">
                <div class="p-2 bg-orange-50 dark:bg-orange-900/30 text-orange-600 dark:text-orange-500 rounded-lg">
                    <el-icon><Trophy /></el-icon>
                </div>
                <h2 class="text-xl font-bold text-gray-900 dark:text-neutral-100">{{ t('competition.results') }}</h2>
            </div>
            <div v-if="canAppealCurrentWork || canRemindCaptainCurrentWork" class="flex flex-wrap items-center gap-2">
                <el-button
                    v-if="canAppealCurrentWork"
                    type="primary"
                    class="!rounded-full"
                    @click="openAppealDialog(myResultRow)"
                >
                    {{ t('appeal.submit') }}
                </el-button>
                <el-button
                    v-else-if="canRemindCaptainCurrentWork"
                    type="warning"
                    plain
                    class="!rounded-full"
                    @click="handleRemindCaptain(myResultRow)"
                >
                    {{ t('appeal.remind') }}
                </el-button>
            </div>
        </div>
        
        <!-- Winners (Show only in RESULT_ANNOUNCED or ENDED) -->
        <div v-if="winners.length > 0 && isResultVisible" class="mb-10">
            <h3 class="text-sm font-bold text-gray-500 dark:text-neutral-400 uppercase tracking-wider mb-6 flex items-center gap-2">
                <el-icon class="text-orange-500 dark:text-orange-400"><Trophy /></el-icon>
                {{ t('competition.winners') }}
            </h3>
            
            <div class="space-y-8">
                <div v-for="(teams, awardName) in groupedWinners" :key="awardName" class="relative">
                    <!-- Award Level Header -->
                    <div class="flex items-center gap-4 mb-4">
                        <div class="h-px flex-1 bg-gradient-to-r from-transparent to-orange-100 dark:to-orange-900/50"></div>
                        <el-tag 
                            :type="isTopAward(awardName) ? 'warning' : 'info'" 
                            effect="dark" 
                            class="!px-4 !py-1 !h-auto !text-sm font-bold rounded-full border-0 shadow-sm"
                        >
                            {{ getLocalizedAward(awardName) }}
                        </el-tag>
                        <div class="h-px flex-1 bg-gradient-to-l from-transparent to-orange-100 dark:to-orange-900/50"></div>
                    </div>

                    <!-- Teams Grid with Optimization for Many Teams -->
                    <div :class="[
                        'grid gap-3',
                        teams.length > 10 ? 'max-h-[300px] overflow-y-auto pr-2 custom-scrollbar' : '',
                        'grid-cols-1 sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5'
                    ]">
                        <div v-for="winner in teams" :key="winner.id" 
                            class="group p-3 rounded-xl border border-orange-100 dark:border-orange-900/30 bg-white dark:bg-neutral-800 hover:bg-orange-50/50 dark:hover:bg-orange-900/20 hover:border-orange-200 dark:hover:border-orange-800/50 hover:shadow-md transition-all duration-300 flex flex-col gap-2 relative overflow-hidden"
                        >
                            <div class="flex items-center gap-2 pr-2">
                                <span class="font-bold text-gray-900 dark:text-neutral-100 truncate text-sm flex-1">{{ winner.name }}</span>
                                <el-tag size="small" type="warning" effect="plain" class="!border-orange-200 dark:!border-orange-800">{{ getLocalizedAward(winner.award) }}</el-tag>
                                <el-icon v-if="isTopAward(winner.award)" class="text-orange-400 dark:text-orange-500 opacity-0 group-hover:opacity-100 transition-opacity"><StarFilled /></el-icon>
                            </div>
                            
                            <!-- Mini Members List -->
                            <div class="flex flex-wrap gap-1 mt-auto">
                                <span v-for="m in winner.members.slice(0, 3)" :key="m.id" 
                                    class="text-[10px] px-1.5 py-0.5 rounded bg-gray-50 dark:bg-neutral-700/50 text-gray-500 dark:text-neutral-400 border border-gray-100 dark:border-neutral-600"
                                >
                                    {{ getUserDisplayName(m) }}
                                </span>
                                <span v-if="winner.members.length > 3" class="text-[10px] text-gray-400 dark:text-neutral-500 ml-1">
                                    +{{ winner.members.length - 3 }}
                                </span>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </div>

        <div>
            <h3 class="text-sm font-bold text-gray-500 dark:text-neutral-400 uppercase tracking-wider mb-4">{{ t('competition.scores') }}</h3>
            <div class="ui-table-scroll">
            <el-table 
                 :data="resultsData" 
                 v-loading="worksLoading || teamLoading" 
                 border 
                 stripe 
                 style="width: 100%"
                 class="!rounded-lg overflow-hidden dark-table-override"
                 :row-class-name="({ row }: { row: any }) => row.award && isResultVisible ? 'bg-orange-50/50 dark:bg-orange-900/10' : ''"
             >
                <el-table-column prop="teamName" :label="t('team.name')" width="220">
                    <template #default="{ row }">
                        <div class="flex items-center gap-2">
                            <el-icon v-if="row.award && isResultVisible" class="text-orange-500"><StarFilled /></el-icon>
                            <span class="font-medium" :class="row.award && isResultVisible ? 'text-orange-700 dark:text-orange-500 font-bold' : ''">{{ row.teamName }}</span>
                            <el-tag v-if="row.award && isResultVisible" type="warning" size="small" effect="plain" class="!border-orange-200 dark:!border-orange-800">{{ getLocalizedAward(row.award) }}</el-tag>
                        </div>
                    </template>
                </el-table-column>
                <el-table-column prop="title" :label="t('work.title')" />
                
                <!-- Award Column (Show in RESULT_ANNOUNCED and ENDED) -->
                <el-table-column 
                    v-if="isResultVisible" 
                    prop="award" 
                    :label="t('competition.award')" 
                    width="120"
                >
                    <template #default="{ row }">
                        <span v-if="row.award" class="text-orange-600 dark:text-orange-500 font-bold">{{ row.award }}</span>
                        <span v-else class="text-gray-400 dark:text-neutral-600">-</span>
                    </template>
                </el-table-column>

                <el-table-column 
                    v-if="isResultVisible"
                    prop="score" 
                    :label="t('work.score')" 
                    width="140" 
                    align="center"
                >
                    <template #default="{ row }">
                        <div class="flex flex-col items-center gap-1">
                            <div class="flex items-center gap-2">
                                <span v-if="row.score !== null" class="font-bold text-lg text-blue-600 dark:text-blue-400">{{ row.score }}</span>
                                <span v-else class="text-gray-400 dark:text-neutral-600">-</span>
                                <el-button 
                                    v-if="row.id"
                                    type="info" 
                                    link 
                                    size="small" 
                                    @click="handleViewReviews(row)"
                                >
                                    <el-icon><View /></el-icon>
                                </el-button>
                            </div>
                            <template v-if="isStudent && row.score !== null && isUserInTeam(row)">
                                <el-button 
                                    v-if="isCaptainOfTeam(row)"
                                    type="primary"
                                    plain
                                    size="small" 
                                    class="!rounded-full"
                                    @click="openAppealDialog(row)"
                                >
                                    {{ t('appeal.submit') }}
                                </el-button>
                                <el-button 
                                    v-else
                                    type="warning" 
                                    plain
                                    size="small" 
                                    class="!rounded-full"
                                    @click="handleRemindCaptain(row)"
                                >
                                    {{ t('appeal.remind') }}
                                </el-button>
                            </template>
                        </div>
                    </template>
                </el-table-column>
            </el-table>
            </div>
        </div>
      </div>

      <!-- Matching Experts Section (Admin Only) -->
      <div v-if="isAdmin && matchingExperts.length > 0" class="bg-white dark:bg-neutral-800 rounded-xl border border-gray-100 dark:border-neutral-700 shadow-sm p-6">
        <div class="flex items-center gap-3 mb-6">
            <div class="p-2 bg-purple-50 dark:bg-purple-900/30 text-purple-600 dark:text-purple-400 rounded-lg">
                <el-icon><MagicStick /></el-icon>
            </div>
            <h2 class="text-xl font-bold text-gray-900 dark:text-neutral-100">{{ t('competition.recommendedExperts') }}</h2>
            <el-tag size="small" type="info">{{ t('competition.basedOnTags') }}</el-tag>
        </div>

        <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            <div v-for="expert in matchingExperts" :key="expert.id" class="flex items-center gap-4 p-4 rounded-lg border border-gray-50 dark:border-neutral-700/50 bg-gray-50/30 dark:bg-neutral-800/30 hover:bg-gray-50 dark:hover:bg-neutral-700/50 transition-colors">
                <el-avatar :size="48" :src="getAvatarUrl(expert.avatar)" :class="getRoleColorClass(expert.roles)" />
                <div class="flex-1 min-w-0">
                    <div class="flex items-center gap-1 font-bold text-gray-900 dark:text-neutral-100 truncate">
                        {{ getUserDisplayName(expert) }}
                        <el-tooltip v-if="getExpertVerifiedTags(expert).size > 0" :content="t('profile.verifiedSkill')">
                            <el-icon class="text-orange-500" :size="14"><Medal /></el-icon>
                        </el-tooltip>
                    </div>
                    <div class="text-xs text-gray-500 dark:text-neutral-400 truncate">{{ expert.title || t('roles.teacher') }} · {{ expert.college }}</div>
                    <VerifiedTagList
                      class="mt-1"
                      :items="getExpertDisplayTags(expert)"
                      :verified-names="getExpertVerifiedTags(expert)"
                      tone="success"
                    />
                </div>
            </div>
        </div>
      </div>

      <!-- Teams Section -->
      <div v-if="!isCompetitionEnded" class="bg-white dark:bg-neutral-800 rounded-xl border border-gray-100 dark:border-neutral-700 shadow-sm p-5 sm:p-6">
        <div class="flex flex-wrap justify-between items-center gap-3 mb-6">
            <div class="flex items-center gap-3">
                <div class="p-2 bg-blue-50 dark:bg-blue-900/30 text-blue-600 dark:text-blue-400 rounded-lg">
                    <el-icon><User /></el-icon>
                </div>
                <h2 class="text-xl font-bold text-gray-900 dark:text-neutral-100">{{ t('competition.teams') }}</h2>
            </div>
            <div class="flex items-center gap-2">
                <template v-if="!hasJoinedAnyTeam && !isRegistrationClosed && !isRegistrationNotStarted">
                    <el-button 
                        v-if="competition.minTeamMembers === 1"
                        type="success" 
                        @click="handlePersonalRegistration"
                        :loading="personalRegistrationLoading"
                        class="!rounded-full"
                    >
                        {{ t('competition.personalRegistration') }}
                    </el-button>
                    <el-button 
                        type="primary" 
                        @click="createTeamDialogVisible = true"
                        class="!rounded-full"
                    >
                        {{ t('competition.createTeam') }}
                    </el-button>
                </template>
                <el-button 
                    v-else
                    disabled
                    class="!rounded-full"
                >
                    {{ hasJoinedAnyTeam ? t('competition.alreadyInTeam') : (isRegistrationNotStarted ? t('competition.regNotStarted') : t('competition.regClosed')) }}
                </el-button>
            </div>
        </div>

        <div v-if="teamLoading" class="text-center py-12 text-gray-400 dark:text-neutral-500">
            <el-icon class="animate-spin text-2xl mb-2"><Loading /></el-icon>
            <div>{{ t('common.loading') }}</div>
        </div>
        <div v-else-if="teams.length === 0" class="text-center py-12 text-gray-400 dark:text-neutral-500 bg-gray-50 dark:bg-neutral-800/50 rounded-xl border border-dashed border-gray-200 dark:border-neutral-700">
            <el-icon class="text-4xl mb-3"><User /></el-icon>
            <p>{{ t('competition.noTeams') }}</p>
        </div>
        <div v-else class="grid gap-6 md:grid-cols-2 lg:grid-cols-3">
            <div v-for="team in teams" :key="team.id" class="bg-white dark:bg-neutral-800 rounded-xl border border-gray-100 dark:border-neutral-700 p-5 shadow-sm hover:shadow-md transition-all duration-300">
                <div class="flex justify-between items-start mb-3">
                    <span class="font-bold text-gray-900 dark:text-neutral-100 truncate flex-1 pr-2" :title="team.name">{{ team.name }}</span>
                    <el-tag size="small" :type="getTeamStatusType(team.status)" effect="light" round>{{ t('team.status.' + team.status) }}</el-tag>
                </div>
                
                <div class="text-sm text-gray-500 dark:text-neutral-400 mb-4 italic line-clamp-1 h-5" v-if="team.slogan">"{{ team.slogan }}"</div>
                <div class="text-sm text-gray-400 dark:text-neutral-500 mb-4 italic h-5" v-else>{{ t('common.noSlogan') }}</div>

                <div class="space-y-3 mb-4">
                    <div class="flex items-center gap-2">
                        <el-avatar 
                            :size="24" 
                            :src="getAvatarUrl(team.captainUid === authStore.user?.uid ? authStore.user?.avatar : team.captainAvatar)" 
                            :class="team.captainUid === authStore.user?.uid ? getRoleColorClass(authStore.user?.roles) : getRoleColorClass(team.captainRoles)"
                        />
                        <div class="text-xs text-gray-600 dark:text-neutral-300">
                            <span class="text-gray-400 dark:text-neutral-500 mr-1">{{ t('competition.captain') }}:</span>
                            <span class="font-medium">{{ team.captainName }}</span>
                        </div>
                    </div>
                    <div class="text-xs text-gray-600 dark:text-neutral-300 flex items-center gap-2">
                        <el-icon class="text-gray-400 dark:text-neutral-500"><User /></el-icon>
                        <span class="text-gray-400 dark:text-neutral-500">{{ t('competition.members') }}:</span>
                        <span class="font-medium">{{ team.members.length }}</span>
                    </div>
                </div>
                
                <!-- Team Results -->
                <div v-if="team.status === 'COMPETING' || team.status === 'ENDED'" class="mt-4 pt-4 border-t border-gray-50 dark:border-neutral-700/50 bg-gray-50/50 dark:bg-neutral-800/30 -mx-5 px-5 pb-1">
                    <div v-if="team.status === 'ENDED'" class="mb-3">
                        <div class="grid grid-cols-2 gap-2">
                            <div v-if="team.score !== null" class="bg-blue-50 dark:bg-blue-900/30 p-2 rounded text-center">
                                <div class="text-[10px] text-blue-500 dark:text-blue-400 uppercase">{{ t('team.score') }}</div>
                                <div class="text-sm font-bold text-blue-700 dark:text-blue-300">{{ team.score }}</div>
                            </div>
                            <div v-if="team.award" class="bg-orange-50 dark:bg-orange-900/30 p-2 rounded text-center">
                                <div class="text-[10px] text-orange-500 dark:text-orange-400 uppercase">{{ t('team.award') }}</div>
                                <div class="text-sm font-bold text-orange-700 dark:text-orange-300">{{ team.award }}</div>
                            </div>
                        </div>
                    </div>
                    
                    <div v-else>
                        <div v-if="team.score !== null" class="text-xs font-bold text-blue-600 dark:text-blue-400 mt-1 text-center">
                            {{ t('competition.scores') }}: {{ team.score }}
                        </div>
                    </div>
                </div>

                <div class="mt-4 pt-4 border-t border-gray-100 dark:border-neutral-700 flex justify-end items-center gap-2">
                    <template v-if="!isRegistrationClosed && !isRegistrationNotStarted">
                        <el-button 
                            v-if="!hasJoinedAnyTeam" 
                            type="primary" 
                            size="small" 
                            @click="handleJoinTeam(team)"
                            class="!rounded-md"
                        >
                            {{ t('recruitment.join') }}
                        </el-button>
                        <el-tag v-else-if="isUserInTeam(team)" type="success" size="small" effect="plain" round>{{ t('competition.myTeam') }}</el-tag>
                        <el-tag v-else type="info" size="small" effect="plain" round>{{ t('recruitment.alreadyInOtherTeam') }}</el-tag>
                    </template>
                </div>
            </div>
        </div>
      </div>
    </div>

    <!-- Create Team Dialog -->
    <el-dialog v-model="createTeamDialogVisible" :title="t('competition.createTeam')" width="500px">
        <div class="ui-dialog-stack">
            <FormPanel>
                <template #header>
                    <div>
                        <h3 class="ui-dialog-title">{{ t('competition.createTeam') }}</h3>
                        <p class="ui-dialog-description">{{ competition?.title || t('competition.detail') }}</p>
                    </div>
                </template>
                <el-form :model="createTeamForm" label-position="top">
                    <el-form-item :label="t('competition.teamName')" required>
                        <el-input v-model="createTeamForm.name" :placeholder="t('competition.teamNamePlaceholder')" />
                    </el-form-item>
                    <el-form-item :label="t('competition.teamSlogan')">
                        <el-input v-model="createTeamForm.slogan" :placeholder="t('competition.teamSloganPlaceholder')" />
                    </el-form-item>
                </el-form>
            </FormPanel>
        </div>
        <template #footer>
            <span class="ui-dialog-actions ui-dialog-actions--end">
                <el-button @click="createTeamDialogVisible = false">{{ t('common.cancel') }}</el-button>
                <el-button type="primary" @click="handleCreateTeam" :loading="createTeamLoading">
                    {{ t('common.create') }}
                </el-button>
            </span>
        </template>
    </el-dialog>

    <!-- Submit Work Dialog -->
    <el-dialog 
        v-model="submitWorkDialogVisible" 
        :title="myWork ? t('competition.updateWork') : t('competition.submitWork')" 
        width="600px"
        class="!rounded-2xl"
    >
        <div class="ui-dialog-stack">
        <FormPanel>
            <template #header>
                <div class="ui-dialog-heading">
                    <div>
                        <h3 class="ui-dialog-title">{{ myWork ? t('competition.updateWork') : t('competition.submitWork') }}</h3>
                        <p class="ui-dialog-description">{{ myTeam?.name || t('competition.myTeam') }}</p>
                    </div>
                    <StatusBadge v-if="competition?.status" :status="competition.status" :label="t(`competition.status.${competition.status}`)" />
                </div>
            </template>
            <el-form :model="submitWorkForm" label-position="top">
                <el-form-item :label="t('competition.workTitle')" required>
                    <el-input v-model="submitWorkForm.title" :placeholder="t('competition.workTitlePlaceholder')" />
                </el-form-item>
                <el-form-item :label="t('competition.fileUrl')" required>
                    <el-input v-model="submitWorkForm.fileUrl" placeholder="https://..." />
                </el-form-item>
                <el-form-item :label="t('competition.workDesc')">
                    <el-input 
                        v-model="submitWorkForm.description" 
                        type="textarea" 
                        :rows="4"
                        :placeholder="t('competition.workDescPlaceholder')" 
                    />
                </el-form-item>
            </el-form>
        </FormPanel>

        <!-- Version History Section -->
        <FormPanel v-if="myWork?.versions?.length > 0">
            <template #header>
                <div>
                    <h3 class="ui-dialog-title">{{ t('work.versions') }}</h3>
                    <p class="ui-dialog-description">{{ t('common.updateRecently') }}</p>
                </div>
            </template>
            <div class="max-h-[300px] overflow-y-auto space-y-3 pr-2 custom-scrollbar">
                <div 
                    v-for="version in myWork.versions" 
                    :key="version.id"
                    class="p-4 rounded-xl border border-[var(--ui-border)] bg-[var(--ui-surface-soft)] flex flex-col gap-2 hover:border-primary-200 transition-colors"
                >
                    <div class="flex justify-between items-start gap-4">
                        <div class="flex items-center gap-2 min-w-0">
                            <span class="font-bold text-[var(--ui-text)]">{{ t('work.versionNumber') }} v{{ version.versionNumber }}</span>
                            <StatusBadge v-if="version.isFinal" :label="t('work.finalVersion')" tone="success" :dot="false" />
                        </div>
                        <span class="text-xs text-[var(--ui-text-soft)]">{{ new Date(version.submitTime).toLocaleString() }}</span>
                    </div>
                    <div class="flex flex-col sm:flex-row sm:justify-between sm:items-center gap-2 sm:gap-3">
                        <el-link :href="version.fileUrl" target="_blank" type="primary" class="!text-xs truncate max-w-full sm:max-w-[300px]">
                            {{ version.fileUrl }}
                        </el-link>
                        <div class="flex flex-wrap gap-2 shrink-0">
                            <el-button 
                                v-if="!version.isFinal" 
                                type="primary" 
                                size="small" 
                                plain
                                class="!rounded-full !border-primary-200 dark:!border-primary-800 !bg-white dark:!bg-neutral-900 !text-primary-700 dark:!text-primary-300 hover:!bg-primary-50 dark:hover:!bg-primary-950"
                                @click="handleSetFinalVersion(myWork.id, version.id)"
                            >
                                {{ t('work.setFinal') }}
                            </el-button>
                            <el-button 
                                v-if="!version.isFinal" 
                                type="warning" 
                                size="small" 
                                plain
                                class="!rounded-full !border-amber-200 dark:!border-amber-800 !bg-white dark:!bg-neutral-900 !text-amber-700 dark:!text-amber-300 hover:!bg-amber-50 dark:hover:!bg-amber-950"
                                @click="handleRollbackVersion(myWork.id, version.id)"
                            >
                                {{ t('work.rollback') }}
                            </el-button>
                        </div>
                    </div>
                </div>
            </div>
        </FormPanel>
        </div>

        <template #footer>
            <span class="ui-dialog-actions ui-dialog-actions--end">
                <el-button @click="submitWorkDialogVisible = false">{{ t('common.cancel') }}</el-button>
                <el-button type="primary" @click="handleSubmitWork" :loading="submitWorkLoading" class="!rounded-full">
                    {{ t('common.submit') }}
                </el-button>
            </span>
        </template>
    </el-dialog>

    <!-- Appeal Dialog -->
    <el-dialog v-model="appealDialogVisible" :title="t('appeal.title')" width="500px">
        <div class="ui-dialog-stack">
            <FormPanel>
                <template #header>
                    <div>
                        <h3 class="ui-dialog-title">{{ t('appeal.title') }}</h3>
                        <p class="ui-dialog-description">{{ myWork?.title || t('competition.submitWork') }}</p>
                    </div>
                </template>
                <el-form :model="appealForm" label-position="top">
                    <el-form-item :label="t('appeal.reason')">
                        <el-input 
                            v-model="appealForm.reason" 
                            type="textarea" 
                            :rows="4" 
                            :placeholder="t('appeal.reasonPlaceholder')"
                        />
                    </el-form-item>
                    <el-form-item :label="t('appeal.file')">
                        <input
                            ref="appealEvidenceInputRef"
                            type="file"
                            accept=".pdf,image/png,image/jpeg,image/webp"
                            class="hidden"
                            @change="handleAppealEvidenceChange"
                        />
                        <el-input v-model="appealForm.fileUrl" :placeholder="t('common.fileUrlPlaceholder')">
                            <template #append>
                                <el-button :icon="Document" :loading="appealUploading" @click="triggerAppealEvidenceUpload">
                                    {{ t('common.upload') }}
                                </el-button>
                            </template>
                        </el-input>
                        <p class="text-xs text-[var(--ui-text-soft)] mt-1">{{ t('appeal.fileHint') }}</p>
                    </el-form-item>
                </el-form>
            </FormPanel>
        </div>
        <template #footer>
            <span class="ui-dialog-actions ui-dialog-actions--end">
                <el-button @click="appealDialogVisible = false">{{ t('common.cancel') }}</el-button>
                <el-button type="primary" :loading="appealLoading" @click="handleAppeal">
                    {{ t('appeal.submit') }}
                </el-button>
            </span>
        </template>
    </el-dialog>

    <!-- Review Records Dialog -->
    <el-dialog 
        v-model="reviewDialogVisible" 
        :title="`${t('review.history')} - ${selectedWorkTitle}`" 
        width="700px"
        class="!rounded-2xl"
    >
        <div v-loading="reviewLoading" class="min-h-[200px]">
            <div v-if="selectedWorkReviews.length > 0" class="space-y-6">
                <FormPanel v-for="review in selectedWorkReviews" :key="review.id">
                    <template #header>
                    <div class="flex justify-between items-start mb-4">
                        <div class="flex items-center gap-2">
                            <div class="p-1.5 bg-blue-50 dark:bg-blue-900/30 text-blue-600 dark:text-blue-400 rounded-lg">
                                <el-icon><User /></el-icon>
                            </div>
                            <div>
                                <div class="font-bold text-[var(--ui-text)]">{{ review.judgeNickname || t('review.expertReviewerFallback') }}</div>
                                <div class="text-[10px] text-[var(--ui-text-soft)] uppercase tracking-wider">{{ t('competition.expertReviewer') }}</div>
                            </div>
                        </div>
                        <div class="text-right">
                            <div class="text-2xl font-black text-blue-600 dark:text-blue-400 leading-none">{{ review.score }}</div>
                            <div class="text-[10px] text-[var(--ui-text-soft)] mt-1 uppercase tracking-wider">{{ t('work.score') }}</div>
                        </div>
                    </div>
                    </template>

                    <!-- Dimensional Scores -->
                    <div v-if="Object.keys(review.scores).length > 0" class="grid grid-cols-2 sm:grid-cols-3 gap-3 mb-4">
                        <div v-for="(score, key) in review.scores" :key="key" class="bg-[var(--ui-surface-soft)] p-2.5 rounded-lg border border-[var(--ui-border)] shadow-sm">
                            <div class="text-[10px] text-[var(--ui-text-soft)] mb-1 truncate">{{ key }}</div>
                            <div class="font-bold text-[var(--ui-text-muted)]">{{ score }}</div>
                        </div>
                    </div>

                    <!-- Expert Comment -->
                    <div class="bg-[var(--ui-surface-soft)] p-4 rounded-lg border border-dashed border-[var(--ui-border-strong)]">
                        <div class="text-xs font-bold text-[var(--ui-text-soft)] mb-2 flex items-center gap-1">
                            <el-icon><ChatLineRound /></el-icon>
                            {{ t('review.feedback') }}
                        </div>
                        <p class="text-sm text-[var(--ui-text-muted)] leading-relaxed italic">
                            "{{ review.comment || t('review.noComment') }}"
                        </p>
                    </div>
                </FormPanel>
            </div>
            <EmptyState v-else-if="!reviewLoading" :title="t('review.noHistory')" :description="selectedWorkTitle" :icon="Document" />
        </div>
    </el-dialog>
  </PageShell>
</template>

<style scoped>
.rich-text-content :deep(img) {
  max-width: 100%;
  height: auto;
  border-radius: 0.5rem;
}

.rich-text-content :deep(p) {
  margin-bottom: 1rem;
}

.rich-text-content :deep(ul), .rich-text-content :deep(ol) {
  padding-left: 1.5rem;
  margin-bottom: 1rem;
}

.rich-text-content :deep(ul) {
  list-style-type: disc;
}

.rich-text-content :deep(ol) {
  list-style-type: decimal;
}

.rich-text-content :deep(table) {
  border-collapse: collapse;
  width: 100%;
  margin-bottom: 1rem;
}

.rich-text-content :deep(th), .rich-text-content :deep(td) {
  border: 1px solid var(--ui-border);
  padding: 0.5rem;
}

.rich-text-content :deep(th) {
  background-color: var(--ui-surface-soft);
}

.sticky-sidebar {
  position: sticky;
  top: 5rem;
}

/* Override dark mode table row background for winners */
html.dark .dark-table-override .el-table__row.bg-orange-50\/50 > td {
    background-color: rgba(124, 45, 18, 0.1) !important;
}
</style>

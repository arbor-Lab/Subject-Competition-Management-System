<script setup lang="ts">
import { ref, onMounted, onUnmounted, computed, watch, nextTick } from 'vue'
import { useI18n } from 'vue-i18n'
import { useAuthStore } from '@/stores/auth'
import { useRoute, useRouter } from 'vue-router'
import {
    getAllTeams,
    getMyTeams,
    kickMember,
    inviteUser,
    handleApplication,
    updateTeam,
    getTeamApplications,
    searchUsersToInvite,
    getFriendsToInvite,
    transferCaptain,
    submitTeamRegistration,
    leaveTeam,
    dissolveTeam
} from '@/api/team'
import { createGroupFromTeam } from '@/api/chat'
import { getRecommendedAdvisors } from '@/api/recommendation'
import { endorseSkill } from '@/api/endorsement'
import { ElMessage, ElMessageBox } from 'element-plus'
import { User, Search, Edit, Plus, Trophy, ChatDotRound, MoreFilled } from '@element-plus/icons-vue'
import UserCardDialog from '@/components/UserCardDialog.vue'
import { getRoleColorClass, getAvatarUrl, getUserDisplayName, getUserDisplayUid } from '@/utils/user'
import { getUserDisplayTagLabels } from '@/utils/tagProfile'
import { getUserCapabilityLabels } from '@/utils/tagProfile'
import PageShell from '@/components/ui/PageShell.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import LoadingSkeleton from '@/components/ui/LoadingSkeleton.vue'
import FormPanel from '@/components/ui/FormPanel.vue'
import ActionTagList from '@/components/ui/ActionTagList.vue'

const { t } = useI18n()
const router = useRouter()
const authStore = useAuthStore()
const route = useRoute()
const loading = ref(false)
const teams = ref<any[]>([])
const manageDialogVisible = ref(false)
const currentTeam = ref<any>(null)
const activeTab = ref('members') 
const applications = ref<any[]>([])

const cardVisible = ref(false)
const selectedUserId = ref<string | null>(null)

// Filters
const showExpired = ref(false)

const isAdmin = computed(() => authStore.user?.roles?.includes('ROLE_ADMIN'))
const isCaptain = (team: any) => String(team.captainUid) === String(authStore.user?.uid)

const isTeamManageable = (team: any) => {
    if (!team) return false
    if (isAdmin.value) return true
    const unmanageableStatuses = ['ENDED', 'DISBANDED', 'NOT_REGISTERED', 'REJECTED']
    return !unmanageableStatuses.includes(team.status)
}

const isRegistrationStarted = (team: any) => {
    if (!team.regStartTime) return true
    return new Date() >= new Date(team.regStartTime)
}

const handleSubmitRegistration = async (team: any) => {
    try {
        await ElMessageBox.confirm(
            t('team.submitRegistrationConfirm'),
            t('common.confirm'),
            { type: 'warning' }
        )
        await submitTeamRegistration(team.id)
        ElMessage.success(t('team.registrationSuccess'))
        fetchTeams()
    } catch (e) {
        if (e !== 'cancel') console.error(e)
    }
}

// Invite Dialog
const inviteDialogVisible = ref(false)
const inviteRole = ref<'STUDENT' | 'TEACHER'>('STUDENT')
const inviteTeamId = ref<number | null>(null)
const inviteTab = ref('search')
const searchQuery = ref('')
const searchResults = ref<any[]>([])
const friendsList = ref<any[]>([])
const recommendedAdvisors = ref<any[]>([])
const inviteLoading = ref(false)
const applicationListRef = ref<HTMLElement | null>(null)
const pendingApplicationCount = computed(() =>
    applications.value.filter(app => app.status === 'PENDING').length
)

const openCard = (uid: string) => {
    selectedUserId.value = uid
    cardVisible.value = true
}

const getMemberSkillTags = (member: any) => {
    return getUserCapabilityLabels(member)
}

const fetchTeams = async () => {
    loading.value = true
    try {
        if (isAdmin.value) {
            const res = await getAllTeams()
            teams.value = res
        } else {
            // Pass includeEnded: true to get all teams, then filter locally if needed
            const res = await getMyTeams(true)
            // Filter only teams where user is captain
            teams.value = res.filter((team: any) => {
                const myMember = team.members.find((m: any) => m.uid === authStore.user?.uid)
                return myMember && myMember.role === 'CAPTAIN'
            })
        }
    } catch (e) {
        console.error(e)
    } finally {
        loading.value = false
    }
}

const fetchApplications = async () => {
    if (!currentTeam.value) return
    try {
        const res = await getTeamApplications(currentTeam.value.id)
        applications.value = res
    } catch (e) {
        console.error(e)
    }
}

const handleManage = (team: any) => {
    currentTeam.value = JSON.parse(JSON.stringify(team))
    manageDialogVisible.value = true
    activeTab.value = 'members'
    fetchApplications()
}

const handleTransferCaptain = async (member: any) => {
    try {
        await ElMessageBox.confirm(
            t('team.transferConfirm', { name: getUserDisplayName(member) }),
            t('common.confirm'),
            {
                confirmButtonText: t('team.confirm'),
                cancelButtonText: t('team.cancel'),
                type: 'warning'
            }
        )
        await transferCaptain(currentTeam.value.id, member.uid)
        ElMessage.success(t('team.transferSuccess'))
        manageDialogVisible.value = false // Close dialog as current user might no longer be captain
        await fetchTeams()
    } catch (e) {
        // Cancelled or error
        console.error(e)
    }
}

const handleKick = async (memberUid: string) => {
    try {
        await ElMessageBox.confirm(t('team.kickConfirm'), t('common.confirm'), {
            confirmButtonText: t('team.confirm'),
            cancelButtonText: t('team.cancel'),
            type: 'warning'
        })
        await kickMember(currentTeam.value.id, memberUid)
        ElMessage.success(t('team.kickSuccess'))
        await fetchTeams()
        // Update currentTeam if dialog is open
        const updated = teams.value.find(t => t.id === currentTeam.value.id)
        if (updated) currentTeam.value = JSON.parse(JSON.stringify(updated))
    } catch (e) {
        // Cancelled or error
    }
}

const startChatWithAdvisor = (advisor: any) => {
    inviteDialogVisible.value = false
    router.push({ name: 'Chat', query: { uid: advisor.userId } })
}

const handleInviteAdvisor = (team: any) => {
    if (getAdvisor(team) || !isTeamManageable(team)) return
    openInviteDialog(team.id, 'TEACHER')
}

const openInviteDialog = (teamId: number, role: 'STUDENT' | 'TEACHER') => {
    inviteTeamId.value = teamId
    inviteRole.value = role
    inviteTab.value = 'search'
    searchResults.value = []
    friendsList.value = []
    recommendedAdvisors.value = []
    inviteDialogVisible.value = true
    
    if (role === 'TEACHER') {
        fetchRecommendedAdvisors()
    }
}

const openFriendInviteDialog = (teamId: number) => {
    openInviteDialog(teamId, 'STUDENT')
    inviteTab.value = 'friends'
    fetchFriends()
}

const fetchRecommendedAdvisors = async () => {
    inviteLoading.value = true
    try {
        const res = await getRecommendedAdvisors(undefined, inviteTeamId.value || undefined)
        recommendedAdvisors.value = res
    } catch (e) {
        console.error(e)
    } finally {
        inviteLoading.value = false
    }
}

const handleSearch = async () => {
    if (!searchQuery.value) return
    inviteLoading.value = true
    try {
        const res = await searchUsersToInvite(searchQuery.value, inviteRole.value)
        searchResults.value = res
    } catch (e) {
        console.error(e)
    } finally {
        inviteLoading.value = false
    }
}

const fetchFriends = async () => {
    inviteLoading.value = true
    try {
        const res = await getFriendsToInvite(inviteRole.value)
        friendsList.value = res
    } catch (e) {
        console.error(e)
    } finally {
        inviteLoading.value = false
    }
}

const sortedFriendsList = computed(() => {
    if (!currentTeam.value || !friendsList.value) return friendsList.value
    
    const memberUids = currentTeam.value.members.map((m: any) => String(m.uid))
    
    const inTeam = []
    const notInTeam = []
    
    for (const friend of friendsList.value) {
        if (memberUids.includes(String(friend.uid))) {
            inTeam.push(friend)
        } else {
            notInTeam.push(friend)
        }
    }
    
    return [...notInTeam, ...inTeam]
})

const isMember = (uid: string) => {
    if (!currentTeam.value) return false
    return currentTeam.value.members.some((m: any) => String(m.uid) === String(uid))
}

const handleInviteUser = async (uid: string) => {
    if (!inviteTeamId.value) return
    try {
        await inviteUser(inviteTeamId.value, uid)
        ElMessage.success(t('team.inviteSuccess'))
        inviteDialogVisible.value = false
        // Clear search/friends
        searchQuery.value = ''
        searchResults.value = []
    } catch (e) {
        console.error(e)
    }
}

watch(inviteTab, (val) => {
    if (val === 'friends') {
        fetchFriends()
    }
})

const handleUpdateTeam = async () => {
    try {
        await updateTeam(currentTeam.value.id, {
            name: currentTeam.value.name,
            slogan: currentTeam.value.slogan
        })
        ElMessage.success(t('common.success'))
        manageDialogVisible.value = false
        fetchTeams()
    } catch (e) {
        console.error(e)
    }
}

const handleApp = async (appId: number, accept: boolean) => {
    try {
        await handleApplication(appId, accept)
        ElMessage.success(t('common.success'))
        await fetchApplications()
        await fetchTeams()
        const updated = teams.value.find(t => t.id === currentTeam.value.id)
        if (updated) currentTeam.value = JSON.parse(JSON.stringify(updated))
    } catch (e) {
        console.error(e)
    }
}

const filteredTeams = computed(() => {
    return teams.value.filter(team => {
        if (!showExpired.value) {
            // Check for status string
            return team.status !== 'DISBANDED' && team.status !== 'ENDED' && team.status !== 'NOT_REGISTERED'
        }
        return true
    })
})

const getAdvisor = (team: any) => {
    return team.members.find((m: any) => m.role === 'ADVISOR')
}

const getStudentMembers = (team: any) => {
    return team.members.filter((m: any) => m.role !== 'ADVISOR')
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

const getAppStatusType = (status: string) => {
    switch (status) {
        case 'PENDING': return 'warning'
        case 'ACCEPTED': return 'success'
        case 'REJECTED': return 'danger'
        case 'INVALIDATED': return 'info'
        default: return 'info'
    }
}

const formatApplicationRoles = (roles: string[] = []) => {
    if (!roles.length) return t('common.none')
    return roles
        .map(role => t(`role.${role.replace('ROLE_', '').toLowerCase()}`))
        .join(' / ')
}

const handleJumpToTeam = async () => {
    const teamId = route.query.teamId ? Number(route.query.teamId) : null
    if (!teamId) return

    // Ensure teams are loaded
    if (teams.value.length === 0) {
        await fetchTeams()
    }

    const targetTeam = teams.value.find(t => t.id === teamId)
    if (targetTeam) {
        handleManage(targetTeam)
        // Switch to applications tab
        activeTab.value = 'applications'
        
        // Wait for data and DOM to update for focus positioning
        await fetchApplications()
        await nextTick()
        if (applicationListRef.value) {
            applicationListRef.value.scrollIntoView({ behavior: 'smooth', block: 'start' })
        }

        // Clear query param to avoid re-opening on refresh (optional, but good UX)
        router.replace({ query: { ...route.query, teamId: undefined } })
    }
}

const isAdvisorUser = (team: any) => {
    const advisor = getAdvisor(team)
    return advisor && String(advisor.uid) === String(authStore.user?.uid)
}

const isStudentMember = (team: any) => {
    // Not captain and not advisor
    return !isCaptain(team) && !isAdvisorUser(team) && team.members.some((m: any) => String(m.uid) === String(authStore.user?.uid))
}

const handleCreateGroup = async (team: any) => {
    try {
        await ElMessageBox.confirm(
            t('chat.createGroupConfirm'),
            t('common.confirm'),
            {
                confirmButtonText: t('common.confirm'),
                cancelButtonText: t('common.cancel'),
                type: 'info'
            }
        )
        const res: any = await createGroupFromTeam(team.id)
        ElMessage.success(t('chat.createGroupSuccess'))
        await fetchTeams() // Refresh to update button state
        
        // Check if we got an ID, handle both direct data and axios response structure
        const groupId = res?.id || res?.data?.id
        if (groupId) {
            router.push({ path: '/chat', query: { targetId: groupId, type: 'GROUP' } })
        } else {
            router.push('/chat')
        }
    } catch (e: any) {
        if (e !== 'cancel') console.error(e)
    }
}

const handleGoToChat = (groupId: number) => {
    router.push({ path: '/chat', query: { targetId: groupId, type: 'GROUP' } })
}

const handleEndorse = async (recipientId: string, skillTag: string) => {
    try {
        await endorseSkill({
            recipientId,
            skillTag,
            competitionId: currentTeam.value.competitionId
        })
        ElMessage.success(t('common.success'))
    } catch (e: any) {
        ElMessage.error(e.response?.data?.message || t('common.status.failed'))
    }
}

const handleLeaveTeam = async (team: any) => {
    try {
        await ElMessageBox.confirm(
            t('team.leaveConfirm'),
            t('common.confirm'),
            {
                confirmButtonText: t('common.confirm'),
                cancelButtonText: t('common.cancel'),
                type: 'warning'
            }
        )
        await leaveTeam(team.id)
        ElMessage.success(t('team.leaveSuccess'))
        await fetchTeams()
    } catch (e: any) {
        if (e !== 'cancel') console.error(e)
    }
}

const handleDissolveTeam = async (team: any) => {
    try {
        await ElMessageBox.confirm(
            t('team.dissolveConfirm'),
            t('common.confirm'),
            {
                confirmButtonText: t('common.confirm'),
                cancelButtonText: t('common.cancel'),
                type: 'warning',
                confirmButtonClass: 'el-button--danger'
            }
        )
        await dissolveTeam(team.id)
        ElMessage.success(t('common.success'))
        await fetchTeams()
    } catch (e: any) {
        if (e !== 'cancel') console.error(e)
    }
}

const handleNewNotification = (event: any) => {
    const notif = event.detail
    if (notif.type === 'TEAM_APPLICATION' && currentTeam.value && Number(notif.targetId) === Number(currentTeam.value.id)) {
        fetchApplications()
    }
}

onMounted(async () => {
    await fetchTeams()
    await handleJumpToTeam()
    window.addEventListener('new-notification', handleNewNotification)
})

onUnmounted(() => {
    window.removeEventListener('new-notification', handleNewNotification)
})

// Watch query for changes (e.g. clicking notification while already on page)
watch(() => route.query.teamId, async (newId) => {
    if (newId) {
        await handleJumpToTeam()
    }
})
</script>

<style scoped>
@keyframes pulse-subtle {
  0%, 100% { opacity: 1; transform: scale(1); }
  50% { opacity: 0.95; transform: scale(1.005); }
}

.animate-pulse-subtle {
  animation: pulse-subtle 3s infinite ease-in-out;
}

@keyframes bounce-slow {
  0%, 100% { transform: translateY(0); }
  50% { transform: translateY(-3px); }
}

.animate-bounce-slow {
  animation: bounce-slow 2s infinite ease-in-out;
}

.team-applications-tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.team-applications-tab__dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: #ef4444;
  box-shadow: 0 0 0 2px rgba(255, 255, 255, 0.92);
}

:deep(.el-button--orange) {
  --el-button-bg-color: #f97316;
  --el-button-border-color: #f97316;
  --el-button-hover-bg-color: #fb923c;
  --el-button-hover-border-color: #fb923c;
  --el-button-active-bg-color: #ea580c;
  --el-button-active-border-color: #ea580c;
  --el-button-outline-color: #fdba74;
  color: #fff;
}

:deep(.el-button--orange.is-plain) {
  --el-button-bg-color: #fff7ed;
  --el-button-border-color: #ffedd5;
  --el-button-text-color: #f97316;
  --el-button-hover-text-color: #fff;
  --el-button-hover-bg-color: #f97316;
  --el-button-hover-border-color: #f97316;
}

:deep(.team-member-action) {
  border-radius: 999px;
  padding-inline: 0.75rem;
  font-weight: 600;
}

:deep(.team-member-action--primary) {
  background: color-mix(in srgb, var(--ui-primary) 12%, var(--ui-mix-base));
  border: 1px solid color-mix(in srgb, var(--ui-primary) 28%, var(--ui-border));
  color: var(--ui-primary-strong);
}

:deep(.team-member-action--primary:hover) {
  background: color-mix(in srgb, var(--ui-primary) 18%, var(--ui-mix-base));
  border-color: color-mix(in srgb, var(--ui-primary) 42%, var(--ui-border));
  color: var(--ui-primary-strong);
}

:deep(.team-member-action--secondary) {
  background: var(--ui-surface-strong);
  border: 1px solid var(--ui-border-strong);
  color: var(--ui-text-muted);
}

:deep(.team-member-action--secondary:hover) {
  background: color-mix(in srgb, var(--ui-primary) 10%, var(--ui-mix-base));
  border-color: color-mix(in srgb, var(--ui-primary) 30%, var(--ui-border));
  color: var(--ui-primary-strong);
}
</style>

<template>
    <PageShell
        :title="t('nav.teamManage')"
        :subtitle="t('team.manageSubtitle')"
        max-width="1320px"
        data-testid="team-management-page"
    >
        <template #eyebrow>{{ t('common.scms') }}</template>
        <div class="mb-6 flex items-center justify-between gap-4">
            <div class="min-w-0 flex items-center gap-4">
                <span class="text-sm font-medium text-[var(--ui-text-soft)]">{{ filteredTeams.length }} {{ t('team.members') }}</span>
            </div>
            <div class="flex justify-end">
                <el-checkbox v-model="showExpired" :label="t('team.showExpired')" border />
            </div>
        </div>

        <div v-if="loading">
            <LoadingSkeleton :rows="2" :columns="3" card-height="240px" />
        </div>
        
        <EmptyState
            v-else-if="filteredTeams.length === 0"
            :title="t('common.noData')"
            :description="t('team.manageTeam')"
            :icon="User"
        />

        <div v-else class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-6">
            <div 
                v-for="team in filteredTeams" 
                :key="team.id" 
                class="ui-list-card group relative overflow-hidden flex flex-col"
            >
                <!-- Top Status Bar (Gradient) -->
                <div 
                    class="h-1.5 w-full bg-gradient-to-r from-primary-400 to-primary-600"
                ></div>

                <div class="p-5 flex-1 flex flex-col">
                    <!-- Header -->
                    <div class="flex justify-between items-start mb-3">
                        <div class="flex-1 mr-2">
                             <div class="flex items-center gap-2 mb-1">
                                <h3 class="text-lg font-bold text-[var(--ui-text)] truncate" :title="team.name">{{ team.name }}</h3>
                             </div>
                             <div class="flex items-center gap-1.5 text-xs text-[var(--ui-text-soft)]">
                                <el-icon><Trophy /></el-icon>
                                <span class="truncate max-w-[200px]" :title="team.competitionTitle">{{ team.competitionTitle }}</span>
                             </div>
                        </div>
                        <StatusBadge :status="team.status" :label="t('team.status.' + team.status)" />
                    </div>

                    <!-- Slogan -->
                    <p class="text-sm text-[var(--ui-text-soft)] italic mb-4 line-clamp-2 min-h-[40px]">
                        {{ team.slogan || t('team.slogan') }}
                    </p>

                    <!-- Info Grid -->
                    <div class="grid grid-cols-2 gap-3 mb-4">
                        <!-- Advisor -->
                        <div 
                            class="bg-[var(--ui-surface-soft)] rounded-lg p-2 flex items-center gap-2 border border-[var(--ui-border)]"
                            :class="{'cursor-pointer hover:bg-[var(--ui-surface-strong)] transition-all group/advisor': !getAdvisor(team) && isTeamManageable(team)}"
                            @click="handleInviteAdvisor(team)"
                        >
                            <template v-if="getAdvisor(team)">
                                <el-avatar 
                                    :size="24" 
                                    :src="getAvatarUrl(getAdvisor(team)?.avatar)" 
                                />
                                <div class="overflow-hidden">
                                    <div class="text-xs font-medium text-[var(--ui-text-muted)] truncate">{{ getUserDisplayName(getAdvisor(team)) }}</div>
                                    <div class="text-[10px] text-[var(--ui-text-soft)]">{{ t('team.advisor') }}</div>
                                </div>
                            </template>
                            <template v-else>
                                <div class="w-6 h-6 rounded-full border border-dashed border-[var(--ui-border-strong)] flex items-center justify-center text-[var(--ui-text-soft)] group-hover/advisor:border-primary-400 group-hover/advisor:text-primary-500 transition-colors">
                                    <el-icon :size="12"><Plus /></el-icon>
                                </div>
                                <span class="text-xs text-[var(--ui-text-soft)] group-hover/advisor:text-primary-600 transition-colors">{{ t('team.inviteTeacher') }}</span>
                            </template>
                        </div>

                        <!-- Results/Status -->
                        <div class="bg-[var(--ui-surface-soft)] rounded-lg p-2 flex items-center gap-2 border border-[var(--ui-border)]">
                             <div v-if="team.score !== null || team.award" class="flex flex-col">
                                 <span v-if="team.award" class="text-xs font-bold text-orange-600 truncate">{{ team.award }}</span>
                                 <span v-else-if="team.score" class="text-xs font-bold text-primary-600">{{ t('team.score') }}: {{ team.score }}</span>
                                 <span class="text-[10px] text-[var(--ui-text-soft)]">{{ t('team.result') }}</span>
                             </div>
                             <div v-else class="flex flex-col">
                                 <span class="text-xs font-medium text-[var(--ui-text-muted)]">{{ getStudentMembers(team).length }} / {{ team.maxParticipants || 5 }}</span>
                                 <span class="text-[10px] text-[var(--ui-text-soft)]">{{ t('team.members') }}</span>
                             </div>
                        </div>
                    </div>

                    <!-- Members Avatars -->
                    <div class="mt-auto pt-4 border-t border-[var(--ui-border)] flex items-center justify-between">
                        <div class="flex -space-x-2 overflow-hidden">
                            <el-avatar 
                                v-for="member in getStudentMembers(team).slice(0, 5)" 
                                :key="member.uid"
                                :size="32" 
                                :src="getAvatarUrl(member.avatar)" 
                                class="border-2 border-white dark:border-neutral-800 ring-1 ring-[var(--ui-border)] cursor-pointer hover:z-10 transition-all"
                                :class="getRoleColorClass(member.roles)"
                                :title="getUserDisplayName(member)"
                                @click="openCard(member.uid)"
                            />
                            <div 
                                v-if="getStudentMembers(team).length < (team.maxParticipants || 5) && isTeamManageable(team)" 
                                class="w-8 h-8 rounded-full border-2 border-dashed border-[var(--ui-border-strong)] bg-[var(--ui-surface-strong)] flex items-center justify-center cursor-pointer hover:border-primary-500 hover:text-primary-500 text-[var(--ui-text-soft)] -ml-2 z-0 relative transition-colors"
                                @click="openInviteDialog(team.id, 'STUDENT')"
                                :title="t('team.inviteMember')"
                            >
                                <el-icon :size="12"><Plus /></el-icon>
                            </div>
                        </div>

                        <!-- Actions Dropdown or Buttons -->
                         <div class="flex items-center gap-2">
                            <el-button
                                v-if="isCaptain(team) && isTeamManageable(team)"
                                size="small"
                                class="team-member-action team-member-action--secondary"
                                @click.stop="openFriendInviteDialog(team.id)"
                            >
                                {{ t('team.inviteFriends') }}
                            </el-button>
                            <!-- Quick Chat Button -->
                            <el-button 
                                v-if="(isCaptain(team) || isAdvisorUser(team) || isStudentMember(team)) && isTeamManageable(team)"
                                circle 
                                size="small" 
                                type="primary" 
                                plain 
                                :icon="ChatDotRound"
                                @click.stop="team.chatGroupId ? handleGoToChat(team.chatGroupId) : handleCreateGroup(team)"
                                :title="team.chatGroupId ? t('chat.goToChat') : t('chat.createGroup')"
                            />
                            
                            <!-- More Actions -->
                            <el-dropdown trigger="click">
                                <el-button circle size="small" text>
                                    <el-icon><MoreFilled /></el-icon>
                                </el-button>
                                <template #dropdown>
                                    <el-dropdown-menu>
                                        <el-dropdown-item :icon="Edit" @click="handleManage(team)">{{ t('team.manageTeam') }}</el-dropdown-item>
                                        
                                        <el-dropdown-item 
                                            v-if="isCaptain(team) && team.status === 'GATHERING' && isRegistrationStarted(team)" 
                                            divided
                                            @click="handleSubmitRegistration(team)"
                                        >
                                            {{ t('team.submitRegistration') }}
                                        </el-dropdown-item>

                                        <el-dropdown-item 
                                            v-if="isStudentMember(team) && team.status !== 'ENDED' && team.status !== 'DISBANDED'"
                                            divided
                                            class="!text-red-500"
                                            @click="handleLeaveTeam(team)"
                                        >
                                            {{ t('team.leave') }}
                                        </el-dropdown-item>

                                        <el-dropdown-item 
                                            v-if="isCaptain(team) && isTeamManageable(team)"
                                            divided
                                            class="!text-red-500"
                                            @click="handleDissolveTeam(team)"
                                        >
                                            {{ t('team.dissolve') }}
                                        </el-dropdown-item>
                                    </el-dropdown-menu>
                                </template>
                            </el-dropdown>
                         </div>
                    </div>
                    
                    <!-- Recruitment Banner -->
                    <div v-if="team.isRecruiting" class="mt-3 bg-green-50 dark:bg-emerald-950/40 rounded px-2 py-1 text-xs text-green-700 dark:text-emerald-300 flex items-center justify-between">
                         <span class="flex items-center gap-1.5">
                             <span class="relative flex h-2 w-2">
                                <span class="animate-ping absolute inline-flex h-full w-full rounded-full bg-green-400 opacity-75"></span>
                                <span class="relative inline-flex rounded-full h-2 w-2 bg-green-500"></span>
                            </span>
                            {{ t('recruitment.recruiting') }}
                         </span>
                    </div>
                </div>
            </div>
        </div>

        <!-- Manage Dialog (Reuse existing for details/edit/applications) -->
        <el-dialog v-model="manageDialogVisible" data-testid="team-manage-dialog" :title="t('team.manageTeam')" width="600px">
            <div class="ui-dialog-stack">
            <FormPanel>
                <template #header>
                    <div class="ui-dialog-heading">
                        <div>
                            <h3 class="ui-dialog-title">{{ currentTeam?.name || t('team.manageTeam') }}</h3>
                            <p class="ui-dialog-description">{{ currentTeam?.slogan || t('team.members') }}</p>
                        </div>
                        <StatusBadge v-if="currentTeam?.status" :status="currentTeam.status" :label="t('team.status.' + currentTeam.status)" />
                    </div>
                </template>
            <el-tabs v-model="activeTab" class="ui-tabs">
                <el-tab-pane :label="t('team.members')" name="members">
                    <div class="space-y-4">
                        <div v-for="member in currentTeam?.members" :key="member.uid" class="flex flex-col sm:flex-row sm:justify-between sm:items-center gap-3 p-3 bg-[var(--ui-surface-soft)] border border-[var(--ui-border)] rounded-xl">
                            <div class="flex items-center gap-3 min-w-0">
                                <el-avatar :size="40" :src="getAvatarUrl(member.avatar)" :class="getRoleColorClass(member.roles)" class="shrink-0" />
                                <div class="min-w-0">
                                    <div class="font-medium text-[var(--ui-text)] flex flex-wrap items-center gap-2">
                                        <span class="truncate">{{ getUserDisplayName(member) }}</span>
                                        <el-tag v-if="member.role === 'CAPTAIN'" size="small" type="warning">{{ t('team.captain') }}</el-tag>
                                        <el-tag v-if="member.role === 'ADVISOR'" size="small" type="success">{{ t('team.advisor') }}</el-tag>
                                    </div>
                                    <div class="text-xs text-[var(--ui-text-soft)] truncate">{{ member.email }}</div>
                                </div>
                            </div>
                            <div class="flex items-center gap-2 flex-wrap sm:shrink-0" v-if="isTeamManageable(currentTeam)">
                                <!-- Only Captain can kick/transfer -->
                                <template v-if="isCaptain(currentTeam) && member.uid !== authStore.user?.uid">
                                    <el-button 
                                        v-if="member.role !== 'ADVISOR'"
                                        size="small" 
                                        class="team-member-action team-member-action--primary"
                                        @click="handleTransferCaptain(member)"
                                    >
                                        {{ t('team.transferCaptain') }}
                                    </el-button>
                                    <el-button 
                                        size="small" 
                                        type="danger" 
                                        link 
                                        @click="handleKick(member.uid)"
                                    >
                                        {{ t('team.kick') }}
                                    </el-button>
                                </template>
                            </div>
                        </div>
                    </div>
                    
                    <div class="mt-6 pt-4 border-t border-[var(--ui-border)]" v-if="isCaptain(currentTeam) && isTeamManageable(currentTeam)">
                         <h3 class="font-medium text-[var(--ui-text)] mb-3">{{ t('team.editInfo') }}</h3>
                         <el-form label-position="top">
                             <el-form-item :label="t('team.teamName')">
                                 <el-input v-model="currentTeam.name" />
                             </el-form-item>
                             <el-form-item :label="t('team.slogan')">
                                 <el-input v-model="currentTeam.slogan" type="textarea" :rows="2" />
                             </el-form-item>
                             <el-button type="primary" @click="handleUpdateTeam">{{ t('common.save') }}</el-button>
                         </el-form>
                    </div>
                </el-tab-pane>

                <el-tab-pane name="applications" v-if="isCaptain(currentTeam)">
                    <template #label>
                        <span class="team-applications-tab">
                            <span>{{ t('team.applications') }}</span>
                            <span v-if="pendingApplicationCount > 0" class="team-applications-tab__dot"></span>
                        </span>
                    </template>
                    <div v-if="applications.length === 0" class="py-8">
                        <EmptyState :title="t('common.noData')" :description="t('team.applications')" :icon="User" />
                    </div>
                    <div v-else class="space-y-3" ref="applicationListRef">
                        <div 
                            v-for="app in applications" 
                            :key="app.id" 
                            class="p-4 border border-[var(--ui-border)] rounded-xl flex flex-col sm:flex-row sm:justify-between sm:items-center gap-3 bg-[var(--ui-surface-soft)] hover:bg-[var(--ui-surface-strong)] hover:shadow-md transition-all duration-300"
                        >
                            <div class="flex items-center gap-3 flex-1 min-w-0">
                                <el-avatar 
                                    :size="44" 
                                    :src="getAvatarUrl(app.avatar)"
                                    class="cursor-pointer ring-2 ring-white dark:ring-neutral-800 shrink-0"
                                    @click="openCard(app.userUid)"
                                />
                                <div class="flex-1 min-w-0">
                                    <div class="flex flex-wrap items-center gap-2 mb-0.5">
                                        <span class="font-bold text-[var(--ui-text)] truncate cursor-pointer hover:text-primary-600 dark:hover:text-primary-400" @click="openCard(app.userUid)">
                                            {{ getUserDisplayName(app) }}
                                        </span>
                                        <div class="flex flex-wrap gap-1">
                                            <el-tag v-for="role in app.roles" :key="role" size="small" class="!scale-90" :class="getRoleColorClass([role])">
                                                {{ t('role.' + role.replace('ROLE_', '').toLowerCase()) }}
                                            </el-tag>
                                        </div>
                                    </div>
                                    <div class="text-xs text-[var(--ui-text-soft)] line-clamp-1" :title="app.message">
                                        {{ app.message || t('team.noMessage') }}
                                    </div>
                                    <div class="mt-1 flex flex-wrap items-center gap-x-3 gap-y-1 text-[10px] text-[var(--ui-text-faint)]">
                                        <span>
                                            {{ t('team.identity') }}: {{ formatApplicationRoles(app.roles) }}
                                        </span>
                                        <span>
                                            {{ t('team.createTime') }}: {{ app.createTime }}
                                        </span>
                                    </div>
                                </div>
                            </div>
                            <div class="flex items-center gap-2 sm:ml-4 shrink-0">
                                <template v-if="app.status === 'PENDING'">
                                    <el-button size="small" type="success" @click="handleApp(app.id, true)">{{ t('team.accept') }}</el-button>
                                    <el-button size="small" type="danger" plain @click="handleApp(app.id, false)">{{ t('team.reject') }}</el-button>
                                </template>
                                <el-tag v-else size="small" :type="getAppStatusType(app.status)" effect="light">
                                    {{ t(`team.appStatus.${app.status}`) }}
                                </el-tag>
                            </div>
                        </div>
                    </div>
                </el-tab-pane>

                <!-- Evaluation/Endorsement Tab -->
                <el-tab-pane :label="t('team.evaluation')" name="evaluation" v-if="currentTeam?.status === 'ENDED' || currentTeam?.award">
                    <div class="space-y-6 py-2">
                        <div class="bg-primary-50 dark:bg-primary-900/30 p-4 rounded-lg border border-primary-100 dark:border-primary-800/60 flex items-start gap-3">
                            <el-icon class="text-primary-600 dark:text-primary-400 mt-0.5"><InfoFilled /></el-icon>
                            <div class="text-xs text-primary-700 dark:text-primary-200 leading-relaxed">
                                <p class="font-bold mb-1">{{ t('team.endorsementTitle') }}</p>
                                <p>{{ t('team.endorsementDesc') }}</p>
                            </div>
                        </div>

                        <div v-for="member in currentTeam?.members.filter((m: any) => m.uid !== authStore.user?.uid)" :key="member.uid" class="border border-[var(--ui-border)] rounded-xl p-4 bg-[var(--ui-surface-soft)]">
                            <div class="flex items-center gap-3 mb-4">
                                <el-avatar :size="40" :src="getAvatarUrl(member.avatar)" :class="getRoleColorClass(member.roles)" />
                                <div>
                                    <div class="font-bold text-[var(--ui-text)]">{{ getUserDisplayName(member) }}</div>
                                    <div class="text-[10px] text-[var(--ui-text-soft)]">{{ member.email }}</div>
                                </div>
                            </div>
                            
                            <ActionTagList
                              :items="getMemberSkillTags(member)"
                              :empty-label="t('team.memberNoSkillTags')"
                              @select="handleEndorse(member.uid, $event)"
                            />
                        </div>
                    </div>
                </el-tab-pane>
            </el-tabs>
            </FormPanel>
            </div>
        </el-dialog>

        <!-- Invite Dialog -->
        <el-dialog v-model="inviteDialogVisible" :title="inviteRole === 'TEACHER' ? t('team.inviteTeacher') : t('team.inviteMember')" width="500px">
            <div class="ui-dialog-stack">
            <FormPanel>
                <template #header>
                    <div>
                        <h3 class="ui-dialog-title">{{ inviteRole === 'TEACHER' ? t('team.inviteTeacher') : t('team.inviteMember') }}</h3>
                        <p class="ui-dialog-description">{{ currentTeam?.name || t('team.manageTeam') }}</p>
                    </div>
                </template>
            <el-tabs v-model="inviteTab" class="ui-tabs">
                <el-tab-pane :label="t('team.searchUser')" name="search">
                    <div class="flex gap-2 mb-4">
                        <el-input v-model="searchQuery" :placeholder="t('team.searchPlaceholder')" @keyup.enter="handleSearch">
                            <template #prefix><el-icon><Search /></el-icon></template>
                        </el-input>
                        <el-button type="primary" :loading="inviteLoading" @click="handleSearch">{{ t('common.search') }}</el-button>
                    </div>
                    
                    <div class="max-h-60 overflow-y-auto space-y-2">
                        <div v-if="!searchResults.length && !inviteLoading" class="py-6">
                            <EmptyState :title="t('common.noData')" :description="t('team.searchUser')" :icon="Search" />
                        </div>
                        <div v-for="user in searchResults" :key="user.uid" class="flex justify-between items-center p-2 hover:bg-[var(--ui-surface-soft)] rounded-lg">
                            <div class="flex items-center gap-2">
                                <el-avatar :size="32" :src="getAvatarUrl(user.avatar)" />
                            </div>
                            <div class="flex-1 min-w-0">
                                <p class="text-sm font-bold text-[var(--ui-text)] truncate">{{ getUserDisplayName(user) }}</p>
                                <p class="text-[10px] text-[var(--ui-text-faint)]">UID: {{ getUserDisplayUid(user) }}</p>
                            </div>
                            <el-button 
                                v-if="!isMember(user.uid)" 
                                size="small" 
                                type="primary" 
                                plain 
                                @click="handleInviteUser(user.uid)"
                            >
                                {{ t('team.invite') }}
                            </el-button>
                            <span v-else class="text-xs text-neutral-400">{{ t('team.alreadyMember') }}</span>
                        </div>
                    </div>
                </el-tab-pane>
                
                <el-tab-pane v-if="inviteRole === 'TEACHER'" :label="t('team.recommendedAdvisors')" name="recommended">
                     <div v-if="inviteLoading" class="text-center py-4">{{ t('common.loading') }}</div>
                     <div v-else class="max-h-80 overflow-y-auto space-y-3">
                        <div v-if="!recommendedAdvisors.length" class="py-6">
                            <EmptyState :title="t('common.noData')" :description="t('team.recommendedAdvisors')" :icon="User" />
                        </div>
                        <div v-for="advisor in recommendedAdvisors" :key="advisor.userId" class="p-3 hover:bg-[var(--ui-surface-soft)] rounded-lg border border-[var(--ui-border)]">
                             <div class="flex items-start gap-3">
                                <el-avatar :size="40" :src="getAvatarUrl(advisor.user?.avatar)" />
                                <div class="min-w-0 flex-1">
                                    <div class="flex items-center gap-2">
                                        <span class="text-sm font-bold text-[var(--ui-text)] truncate">{{ advisor.realName || advisor.user?.nickname || advisor.userId }}</span>
                                        <span class="text-[10px] text-emerald-700 dark:text-emerald-300 bg-emerald-50 dark:bg-emerald-950/40 px-1.5 py-0.5 rounded-full font-semibold shrink-0">{{ t('team.advisor') }}</span>
                                    </div>
                                    <div class="text-xs text-[var(--ui-text-soft)] mt-0.5">
                                        {{ advisor.department?.name || '' }}
                                        <template v-if="advisor.major"> · {{ advisor.major }}</template>
                                    </div>
                                    <!-- 匹配标签 -->
                                    <div v-if="getUserDisplayTagLabels(advisor).length" class="flex flex-wrap gap-1 mt-2">
                                        <span
                                            v-for="(tag, i) in getUserDisplayTagLabels(advisor).slice(0, 4)"
                                            :key="i"
                                            class="text-[10px] px-1.5 py-0.5 rounded border bg-amber-50 text-amber-700 border-amber-200 dark:bg-amber-950/30 dark:text-amber-300 dark:border-amber-800 font-semibold"
                                        >{{ tag }}</span>
                                    </div>
                                </div>
                            </div>
                            <div class="flex gap-2 mt-3 pt-3 border-t border-[var(--ui-border)]">
                                <el-button size="small" plain class="flex-1" @click="startChatWithAdvisor(advisor)">
                                    <el-icon :size="14" class="mr-1"><ChatDotRound /></el-icon>
                                    {{ t('common.chat') || '沟通' }}
                                </el-button>
                                <el-button size="small" type="primary" class="flex-1" @click="handleInviteUser(advisor.userId)">
                                    {{ t('team.invite') }}
                                </el-button>
                            </div>
                        </div>
                     </div>
                </el-tab-pane>

                <el-tab-pane :label="t('team.myFriends')" name="friends">
                    <div v-if="inviteLoading" class="text-center py-4">{{ t('common.loading') }}</div>
                    <div v-else class="max-h-60 overflow-y-auto space-y-2">
                         <div v-if="!sortedFriendsList.length" class="py-6">
                            <EmptyState :title="t('common.noData')" :description="t('team.myFriends')" :icon="User" />
                         </div>
                         <div v-for="friend in sortedFriendsList" :key="friend.uid" class="flex justify-between items-center p-2 hover:bg-[var(--ui-surface-soft)] rounded-lg">
                            <div class="flex items-center gap-3">
                                <el-avatar :size="32" :src="getAvatarUrl(friend.avatar)" />
                                <div class="flex-1 min-w-0">
                                    <p class="text-sm font-bold text-[var(--ui-text)] truncate">{{ getUserDisplayName(friend) }}</p>
                                    <p class="text-[10px] text-[var(--ui-text-faint)]">UID: {{ getUserDisplayUid(friend) }}</p>
                                </div>
                            </div>
                            <el-button 
                                size="small" 
                                type="primary" 
                                plain 
                                :disabled="isMember(friend.uid)"
                                @click="handleInviteUser(friend.uid)"
                            >
                                {{ t('team.invite') }}
                            </el-button>
                        </div>
                    </div>
                </el-tab-pane>
            </el-tabs>
            </FormPanel>
            </div>
        </el-dialog>

        <UserCardDialog 
            v-model="cardVisible" 
            :userId="selectedUserId" 
        />
    </PageShell>
</template>

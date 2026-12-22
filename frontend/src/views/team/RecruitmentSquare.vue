<script setup lang="ts">
import { ref, reactive, onMounted, computed } from 'vue'
import { getRecruitments, createRecruitment, applyToTeam, getMyRecruitments, stopRecruitment, stopRecruitmentById, inviteUser, type Recruitment } from '@/api/team'
import { getMyTeams } from '@/api/team'
import { getCompetitions, getActiveCompetitions } from '@/api/competition'
import { getRecommendedTeammates } from '@/api/recommendation'
import { getTagBootstrap, type DomainWithCapabilities, type TagLite } from '@/api/tags'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, User, Search, Filter, List, Message, InfoFilled, MagicStick } from '@element-plus/icons-vue'
import UserCardDialog from '@/components/UserCardDialog.vue'
import { useAuthStore } from '@/stores/auth'
import { useI18n } from 'vue-i18n'
import { formatTag } from '@/utils/tagUtils'
import { getMatchPercent } from '@/utils/match'
import { getUserDisplayTagLabels, getVerifiedTagNameSet } from '@/utils/tagProfile'
import { getRoleColorClass, getAvatarUrl, getUserDisplayName } from '@/utils/user'
import PageShell from '@/components/ui/PageShell.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import LoadingSkeleton from '@/components/ui/LoadingSkeleton.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import FormPanel from '@/components/ui/FormPanel.vue'
import VerifiedTagList from '@/components/ui/VerifiedTagList.vue'
import CapabilityDomainPicker from '@/components/ui/CapabilityDomainPicker.vue'

const authStore = useAuthStore()
const { t, locale } = useI18n()
const recruitments = ref<Recruitment[]>([])
const loading = ref(false)
const showDialog = ref(false)
const myTeams = ref<any[]>([])
const allMyTeams = ref<any[]>([])
const competitions = ref<any[]>([])
const selectedCompetitionId = ref<number | undefined>(undefined)
const selectedCapabilityId = ref<number | undefined>(undefined)
const capabilityOptions = ref<TagLite[]>([])
const capabilityDomainMappings = ref<DomainWithCapabilities[]>([])

const myRecruitmentsDialogVisible = ref(false)
const myRecruitments = ref<Recruitment[]>([])
const myRecruitmentsLoading = ref(false)
const recommendedTeammates = ref<Record<number, any[]>>({})
const recLoading = ref<Record<number, boolean>>({})

const cardVisible = ref(false)
const selectedUserId = ref<string | null>(null)

const openCard = (uid: string) => {
    selectedUserId.value = uid
    cardVisible.value = true
}

const fetchRecommendations = async (recruitmentId: number) => {
    if (recommendedTeammates.value[recruitmentId]) return
    recLoading.value[recruitmentId] = true
    try {
        const res = await getRecommendedTeammates(recruitmentId)
        recommendedTeammates.value[recruitmentId] = res
    } catch (error) {
        console.error('Failed to fetch recommendations:', error)
    } finally {
        recLoading.value[recruitmentId] = false
    }
}

const handleInviteFromRec = async (teamId: number, uid: string) => {
    try {
        await inviteUser(teamId, uid)
        ElMessage.success(t('team.inviteSuccess'))
    } catch (error: any) {
        ElMessage.error(error.message || t('common.status.failed'))
    }
}

const applyDialogVisible = ref(false)
const applyForm = reactive({
    teamId: null as number | null,
    message: ''
})

const form = reactive({
    teamId: null,
    requirementDesc: '',
    requiredCapabilityIds: [] as number[]
})

const suggestedCapabilities = computed(() => capabilityOptions.value.slice(0, 8))
const capabilityNameMap = computed(() => new Map(capabilityOptions.value.map(tag => [tag.id, tag.name])))
const selectedTag = computed(() => {
    if (!selectedCapabilityId.value) return undefined
    return capabilityNameMap.value.get(selectedCapabilityId.value)
})

const userCapabilityNames = computed(() => {
    const selected = authStore.user?.tagProfile?.selectedCapabilities?.map((tag: TagLite) => tag.name) || []
    if (selected.length > 0) {
        return selected
    }
    return authStore.user?.skillTags || []
})

const hasVerifiedProfile = (user: any) => getVerifiedTagNameSet(user).size > 0

// Calculate matching tags for a recruitment
const getMatchCount = (requiredTags: string[]) => {
    if (!userCapabilityNames.value.length || !requiredTags) return 0
    return requiredTags.filter(tag => userCapabilityNames.value.includes(tag)).length
}

const fetchCompetitions = async () => {
    try {
        const res: any = await getActiveCompetitions()
        competitions.value = res
    } catch (error) {
        console.error('Error fetching competitions:', error)
    }
}

const fetchRecruitments = async () => {
    loading.value = true
    try {
        const res = await getRecruitments(selectedCompetitionId.value, selectedTag.value)
        recruitments.value = res.filter(item => item.status === 1)
    } catch (error) {
        console.error(error)
    } finally {
        loading.value = false
    }
}

const fetchMyTeams = async () => {
    try {
        const res = await getMyTeams()
        allMyTeams.value = res
        // Filter teams where user is CAPTAIN
        myTeams.value = res.filter((t: any) => t.captainUid === authStore.user?.uid)
    } catch (error) {
        console.error(error)
    }
}

const isMemberOf = (teamId: number) => {
    return allMyTeams.value.some((t: any) => t.id === teamId)
}

const getJoinedTeamForCompetition = (competitionId: number | undefined) => {
    if (!competitionId || !authStore.user) return undefined
    
    // 教师不受此限制
    const isTeacher = authStore.user.roles?.includes('ROLE_TEACHER')
    if (isTeacher) return undefined

    return allMyTeams.value.find((t: any) => {
        if (t.competitionId !== competitionId) return false
        // 查找当前用户在队伍中的角色
        const myMemberInfo = t.members?.find((m: any) => m.uid === authStore.user?.uid)
        // 如果是指导老师，不计入限制
        return myMemberInfo?.role !== 'ADVISOR'
    })
}

const isCaptainOf = (teamId: number) => {
    return allMyTeams.value.find((t: any) => t.id === teamId)?.captainUid === authStore.user?.uid
}

const openMyRecruitments = async () => {
    myRecruitmentsDialogVisible.value = true
    myRecruitmentsLoading.value = true
    try {
        const res = await getMyRecruitments()
        myRecruitments.value = res
    } catch (error) {
        console.error(error)
    } finally {
        myRecruitmentsLoading.value = false
    }
}

const handleStopRecruitment = async (teamId: number, recruitmentId?: number) => {
    try {
         await ElMessageBox.confirm(
            t('recruitment.stopConfirm'), 
            t('common.confirm'), 
            { type: 'warning' }
        )
        if (recruitmentId) {
            await stopRecruitmentById(recruitmentId)
        } else {
            await stopRecruitment(teamId)
        }
        ElMessage.success(t('common.status.success'))
        
        // Refresh
        fetchRecruitments()
        const res = await getMyRecruitments()
        myRecruitments.value = res
    } catch (error) {
        // cancelled
    }
}

const handlePost = async () => {
    if (!form.teamId || !form.requirementDesc) {
        ElMessage.warning(t('recruitment.fillRequired'))
        return
    }
    try {
        await createRecruitment({
            teamId: form.teamId,
            requirementDesc: form.requirementDesc,
            requiredCapabilityIds: form.requiredCapabilityIds
        })
        ElMessage.success(t('recruitment.posted'))
        showDialog.value = false
        form.requiredCapabilityIds = []
        fetchRecruitments()
    } catch (error: any) {
        ElMessage.error(error.message || t('common.status.failed'))
    }
}

const openApplyDialog = (teamId: number) => {
    applyForm.teamId = teamId
    applyForm.message = ''
    applyDialogVisible.value = true
}

const handleApply = async () => {
    if (!applyForm.teamId) return
    if (!applyForm.message.trim()) {
        ElMessage.warning(t('team.applyMessageRequired'))
        return
    }
    try {
        await applyToTeam(applyForm.teamId, applyForm.message)
        ElMessage.success(t('team.applied'))
        applyDialogVisible.value = false
    } catch (error: any) {
        ElMessage.error(error.message || t('common.status.failed'))
    }
}

onMounted(() => {
    fetchRecruitments()
    fetchMyTeams()
    fetchCompetitions()
    getTagBootstrap().then(res => {
        capabilityOptions.value = res.capabilities || []
        capabilityDomainMappings.value = res.domainMappings || []
    }).catch(error => {
        console.error('Failed to fetch tag bootstrap:', error)
    })
})
</script>

<template>
    <PageShell
        :title="t('recruitment.title')"
        :subtitle="t('recruitment.headerSubtitle')"
        max-width="1320px"
    >
        <template #eyebrow>{{ t('nav.recruitments') }}</template>
        <div class="mb-8 flex flex-col gap-4 xl:flex-row xl:items-center xl:justify-between">
            <div class="grid w-full max-w-[360px] grid-cols-1 sm:grid-cols-2 gap-3">
                <el-select 
                    v-model="selectedCompetitionId" 
                    :placeholder="t('competition.filterBy')" 
                    clearable 
                    @change="fetchRecruitments"
                    class="w-full min-w-0"
                >
                    <template #prefix>
                        <el-icon><Filter /></el-icon>
                    </template>
                    <el-option 
                        v-for="comp in competitions" 
                        :key="comp.id" 
                        :label="comp.title" 
                        :value="comp.id" 
                    />
                </el-select>

                <CapabilityDomainPicker
                    v-model="selectedCapabilityId"
                    :domain-mappings="capabilityDomainMappings"
                    :placeholder="t('recruitment.filterByTag')"
                    :multiple="false"
                    @update:model-value="fetchRecruitments"
                    class="w-full min-w-0"
                />

            </div>
            <div class="flex w-full flex-col gap-3 sm:w-auto sm:flex-row sm:items-center sm:justify-end">
                <el-button class="sm:!px-5" @click="openMyRecruitments" :icon="List">
                    {{ t('recruitment.myRecruitments') }}
                </el-button>
                <el-button type="primary" :icon="Plus" @click="showDialog = true" class="sm:!px-5 !bg-primary-600 !border-primary-600">
                    {{ t('recruitment.post') }}
                </el-button>
            </div>
        </div>

        <LoadingSkeleton v-if="loading" :rows="2" :columns="3" card-height="220px" />

        <EmptyState
            v-else-if="recruitments.length === 0"
            :title="t('recruitment.noData')"
            :description="t('recruitment.filterByTag')"
            :icon="Search"
        />

        <div v-else class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-6">
            <div 
                v-for="item in recruitments" 
                :key="item.id"
                class="ui-list-card group overflow-hidden flex flex-col"
            >
                <!-- Top Status Bar (Gradient) -->
                <div class="h-1.5 w-full bg-gradient-to-r from-primary-400 to-primary-600"></div>

                <div class="p-5 flex-1 flex flex-col">
                    <!-- Header -->
                    <div class="flex justify-between items-start mb-4">
                        <div class="flex-1 mr-2 min-w-0">
                            <h3 class="text-lg font-bold text-[var(--ui-text)] truncate leading-tight" :title="item.teamName">{{ item.teamName }}</h3>
                            <div class="flex items-center gap-2 mt-1">
                                <el-avatar 
                                    :size="24" 
                                    :src="getAvatarUrl(item.captainUid === authStore.user?.uid ? authStore.user?.avatar : item.captainAvatar)"
                                    class="!text-[10px] border border-[var(--ui-border)]"
                                    :class="item.captainUid === authStore.user?.uid ? getRoleColorClass(authStore.user?.roles || []) : getRoleColorClass(item.captainRoles || [])"
                                />
                                <span 
                                    class="text-xs text-[var(--ui-text-soft)] hover:text-primary-600 dark:hover:text-primary-400 cursor-pointer transition-colors font-medium"
                                    @click="item.captainUid && openCard(item.captainUid)"
                                >
                                    {{ item.captainName }}
                                </span>
                            </div>
                        </div>
                        <div class="flex flex-col items-end gap-1">
                            <StatusBadge :label="item.status === 1 ? t('recruitment.recruiting') : t('common.stopped')" :tone="item.status === 1 ? 'success' : 'neutral'" />
                            <el-tag 
                                v-if="getMatchCount(item.requiredTags) > 0" 
                                size="small" 
                                type="warning" 
                                effect="plain" 
                                class="!rounded-full !text-[10px] !px-2 !h-5"
                            >
                                {{ t('recruitment.matched') }}: {{ getMatchCount(item.requiredTags) }}
                            </el-tag>
                        </div>
                    </div>

                    <!-- Requirements -->
                    <div class="mb-4">
                        <p class="text-xs font-bold text-[var(--ui-text-soft)] uppercase tracking-wider mb-1.5">{{ t('recruitment.requirements') }}</p>
                        <div class="bg-[var(--ui-surface-soft)] rounded-lg p-3 text-sm text-[var(--ui-text-muted)] border border-[var(--ui-border)] line-clamp-3 min-h-[60px]">
                            {{ item.requirementDesc }}
                        </div>
                    </div>
                    
                    <!-- Tags -->
                    <div class="flex flex-wrap gap-2 mb-4">
                        <span 
                            v-for="tag in (item.requiredTags || [])" 
                            :key="tag"
                            class="px-2 py-0.5 bg-[var(--ui-surface-strong)] text-[var(--ui-text-muted)] text-xs rounded border border-[var(--ui-border)]"
                        >
                            #{{ formatTag(tag, locale) }}
                        </span>
                    </div>

                    <!-- Action Button -->
                    <div class="mt-auto pt-4 border-t border-[var(--ui-border)]">
                        <template v-if="item.status === 1 && !item.registrationClosed">
                            <el-button 
                                v-if="!getJoinedTeamForCompetition(item.competitionId)"
                                class="w-full !rounded-lg" 
                                type="primary" 
                                plain
                                @click="openApplyDialog(item.teamId)"
                            >
                                {{ t('recruitment.join') }}
                            </el-button>
                            <el-button 
                                v-else
                                class="w-full !rounded-lg" 
                                type="primary" 
                                disabled
                            >
                                {{ getJoinedTeamForCompetition(item.competitionId)?.id === item.teamId ? t('team.alreadyInTeam') : t('recruitment.alreadyInOtherTeam') }}
                            </el-button>
                        </template>
                        <div v-else class="text-center py-1">
                            <el-tag type="info" effect="plain" class="!rounded-full">
                                {{ item.status !== 1 ? t('common.stopped') : t('competition.status.PREPARING') }}
                            </el-tag>
                        </div>
                    </div>
                </div>
            </div>
        </div>

        <!-- Post Dialog -->
        <el-dialog v-model="showDialog" :title="t('recruitment.dialogTitle')" width="500px">
            <div class="ui-dialog-stack">
                <FormPanel>
                    <template #header>
                        <div class="ui-dialog-heading">
                            <div>
                                <h3 class="ui-dialog-title">{{ t('recruitment.dialogTitle') }}</h3>
                                <p class="ui-dialog-description">{{ t('recruitment.post') }}</p>
                            </div>
                            <StatusBadge :label="String(myTeams.length)" tone="primary" :dot="false" variant="outline" />
                        </div>
                    </template>
                    <el-form label-position="top">
                        <el-form-item :label="t('recruitment.teamLabel')">
                            <el-select v-model="form.teamId" :placeholder="t('recruitment.selectTeam')" class="w-full">
                                <el-option 
                                    v-for="team in myTeams" 
                                    :key="team.id" 
                                    :label="team.name" 
                                    :value="team.id" 
                                />
                            </el-select>
                            <div v-if="myTeams.length === 0" class="text-xs text-orange-500 mt-1">
                                {{ t('recruitment.notCaptain') }}
                            </div>
                        </el-form-item>
                        
                        <el-form-item :label="t('recruitment.descLabel')">
                            <el-input 
                                v-model="form.requirementDesc" 
                                type="textarea" 
                                :rows="4" 
                                :placeholder="t('recruitment.descPlaceholder')" 
                            />
                        </el-form-item>

                        <el-form-item :label="t('recruitment.tagsLabel')">
                            <div class="w-full space-y-2">
                                <CapabilityDomainPicker
                                    v-model="form.requiredCapabilityIds"
                                    :domain-mappings="capabilityDomainMappings"
                                    :max-collapse-tags="2"
                                    :placeholder="t('recruitment.tagsPlaceholder')"
                                />
                                
                                <div class="flex flex-wrap gap-1 items-center text-xs">
                                    <span class="text-[var(--ui-text-soft)] mr-1">{{ t('profile.recommendedTags') }}:</span>
                                    <el-tag
                                        v-for="tag in suggestedCapabilities"
                                        :key="tag.id"
                                        size="small"
                                        class="cursor-pointer hover:!bg-primary-50 transition-colors !border-none !bg-transparent !text-primary-600 hover:underline"
                                        @click="form.requiredCapabilityIds.includes(tag.id) || form.requiredCapabilityIds.push(tag.id)"
                                    >
                                        #{{ tag.name }}
                                    </el-tag>
                                </div>
                            </div>
                        </el-form-item>
                    </el-form>
                </FormPanel>
            </div>
            <template #footer>
                <span class="ui-dialog-actions ui-dialog-actions--end">
                    <el-button @click="showDialog = false">{{ t('common.cancel') }}</el-button>
                    <el-button type="primary" @click="handlePost">{{ t('recruitment.post') }}</el-button>
                </span>
            </template>
        </el-dialog>

        <!-- Apply Dialog -->
        <el-dialog v-model="applyDialogVisible" :title="t('team.applyTitle')" width="500px">
            <div class="ui-dialog-stack">
                <FormPanel>
                    <template #header>
                        <div>
                            <h3 class="ui-dialog-title">{{ t('team.applyTitle') }}</h3>
                            <p class="ui-dialog-description">{{ t('team.applicationMessage') }}</p>
                        </div>
                    </template>
                    <el-form label-position="top">
                        <el-form-item :label="t('team.applicationMessage')">
                            <el-input 
                                v-model="applyForm.message" 
                                type="textarea" 
                                :rows="4" 
                                :placeholder="t('team.applyMessagePlaceholder')" 
                            />
                        </el-form-item>
                    </el-form>
                </FormPanel>
            </div>
            <template #footer>
                <span class="ui-dialog-actions ui-dialog-actions--end">
                    <el-button @click="applyDialogVisible = false">{{ t('common.cancel') }}</el-button>
                    <el-button type="primary" @click="handleApply">{{ t('common.submit') }}</el-button>
                </span>
            </template>
        </el-dialog>

        <!-- My Recruitments Dialog -->
        <el-dialog v-model="myRecruitmentsDialogVisible" :title="t('recruitment.myRecruitments')" width="900px">
            <div class="ui-panel">
                <div class="ui-panel__body !p-0">
            <div class="ui-table-scroll">
            <el-table :data="myRecruitments" v-loading="myRecruitmentsLoading" @expand-change="(row: any) => fetchRecommendations(row.id)">
                <template #empty>
                    <div class="py-10">
                        <EmptyState :title="t('common.noData')" :description="t('recruitment.myRecruitments')" :icon="List" />
                    </div>
                </template>
                <el-table-column type="expand">
                    <template #default="{ row }">
                        <div class="recruitment-recommend-panel p-4 m-2">
                            <div class="recruitment-recommend-panel__header mb-4">
                                <div class="flex items-center gap-2 min-w-0">
                                    <el-icon class="text-orange-500"><MagicStick /></el-icon>
                                    <span class="text-sm font-bold text-[var(--ui-text)]">{{ t('recruitment.recommendedTeammates') }}</span>
                                </div>
                                <span class="recruitment-recommend-panel__summary">{{ t('recruitment.recommendDesc') }}</span>
                            </div>

                            <div v-if="recLoading[row.id]" class="flex justify-center py-4">
                                <el-icon class="animate-spin text-primary-500" :size="24"><MagicStick /></el-icon>
                            </div>
                            
                            <div v-else-if="!recommendedTeammates[row.id] || recommendedTeammates[row.id].length === 0" class="py-4">
                                <EmptyState :title="t('common.noData')" :description="t('recruitment.noRecommendations')" :icon="MagicStick" />
                            </div>

                            <div v-else class="grid grid-cols-1 md:grid-cols-2 gap-3">
                                <div 
                                    v-for="rec in recommendedTeammates[row.id]" 
                                    :key="rec.user.uid"
                                    class="recruitment-rec-card"
                                >
                                    <div class="recruitment-rec-card__top">
                                        <div class="recruitment-rec-card__identity" @click="openCard(rec.user.uid)">
                                            <el-avatar 
                                                :size="32" 
                                                :src="getAvatarUrl(rec.user.uid === authStore.user?.uid ? authStore.user?.avatar : rec.user.avatar)" 
                                                class="!text-[10px]"
                                                :class="getRoleColorClass(rec.user.roles || [])"
                                            />
                                            <div class="overflow-hidden">
                                                <div class="flex items-center gap-1">
                                                    <div class="text-sm font-bold text-[var(--ui-text)] truncate">{{ getUserDisplayName(rec.user) }}</div>
                                                    <el-tooltip v-if="hasVerifiedProfile(rec.user)" :content="t('profile.verifiedSkill')">
                                                        <el-icon class="text-orange-500" :size="14"><Medal /></el-icon>
                                                    </el-tooltip>
                                                </div>
                                                <VerifiedTagList
                                                  class="mt-1"
                                                  :items="getUserDisplayTagLabels(rec.user)"
                                                  :verified-names="getVerifiedTagNameSet(rec.user)"
                                                  :limit="2"
                                                  compact
                                                />
                                            </div>
                                        </div>
                                        
                                        <div class="recruitment-rec-card__actions">
                                            <div class="recruitment-rec-card__score">
                                                {{ t('recruitment.matchScore') }}: {{ getMatchPercent(rec.matchScore) }}%
                                            </div>
                                            <el-button 
                                                type="primary" 
                                                size="small" 
                                                class="recruitment-rec-card__invite"
                                                :icon="Message"
                                                @click="handleInviteFromRec(row.teamId, rec.user.uid)"
                                            >
                                                {{ t('team.invite') }}
                                            </el-button>
                                        </div>
                                    </div>

                                    <!-- Match Reasons -->
                                    <div v-if="rec.matchReasons && rec.matchReasons.length > 0" class="mt-1 pt-2 border-t border-dashed border-[var(--ui-border)]">
                                        <div class="text-[10px] text-[var(--ui-text-soft)] mb-1 flex items-center gap-1">
                                            <el-icon :size="10"><InfoFilled /></el-icon>
                                            {{ t('recruitment.matchReason') }}
                                        </div>
                                        <div class="flex flex-wrap gap-1">
                                            <div 
                                                v-for="(reason, index) in rec.matchReasons" 
                                                :key="index"
                                                class="text-[10px] px-1.5 py-0.5 rounded border"
                                                :class="reason.startsWith('✨') ? 'bg-orange-50 text-orange-700 border-orange-200 dark:bg-orange-950/40 dark:text-orange-300 dark:border-orange-800/60 font-bold' : 'bg-[var(--ui-surface-soft)] text-[var(--ui-text-soft)] border-[var(--ui-border)]'"
                                            >
                                                {{ reason }}
                                            </div>
                                        </div>
                                    </div>
                                </div>
                            </div>

                        </div>
                    </template>
                </el-table-column>
                <el-table-column prop="teamName" :label="t('team.name')" width="180" />
                <el-table-column prop="requirementDesc" :label="t('recruitment.requirements')" show-overflow-tooltip />
                <el-table-column prop="status" :label="t('common.statusLabel')" width="128">
                    <template #default="{ row }">
                        <StatusBadge :label="row.status === 1 ? t('recruitment.recruiting') : t('common.stopped')" :tone="row.status === 1 ? 'success' : 'neutral'" />
                    </template>
                </el-table-column>
                <el-table-column :label="t('common.actions')" width="120">
                    <template #default="{ row }">
                        <el-button 
                            v-if="row.status === 1 && isCaptainOf(row.teamId)" 
                            type="danger" 
                            size="small" 
                            class="recruitment-stop-button"
                            @click="handleStopRecruitment(row.teamId, row.id)"
                        >
                            {{ t('recruitment.stop') }}
                        </el-button>
                    </template>
                </el-table-column>
            </el-table>
            </div>
                </div>
            </div>
        </el-dialog>

        <!-- User Card Dialog -->
        <UserCardDialog
            v-model="cardVisible"
            :user-id="selectedUserId"
        />
    </PageShell>
</template>

<style scoped>
.recruitment-recommend-panel {
  background: linear-gradient(180deg, color-mix(in srgb, var(--ui-primary) 6%, var(--ui-mix-base)), var(--ui-surface-soft));
  border: 1px solid var(--ui-border);
  border-radius: var(--radius-primary, 1rem);
}

.recruitment-recommend-panel__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 0.75rem;
  flex-wrap: wrap;
}

.recruitment-recommend-panel__summary {
  color: var(--ui-text-soft);
  font-size: 0.75rem;
  line-height: 1.4;
}

.recruitment-rec-card {
  background: var(--ui-surface-strong);
  border: 1px solid var(--ui-border);
  border-radius: var(--radius-primary, 1rem);
  padding: 0.875rem;
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
  transition: box-shadow 0.2s ease, transform 0.2s ease;
}

.recruitment-rec-card:hover {
  box-shadow: var(--shadow-subtle);
  transform: translateY(-1px);
}

.recruitment-rec-card__top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 0.75rem;
}

.recruitment-rec-card__identity {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  min-width: 0;
  cursor: pointer;
  flex: 1;
}

.recruitment-rec-card__actions {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 0.5rem;
  flex-shrink: 0;
}

.recruitment-rec-card__score {
  font-size: 0.75rem;
  font-weight: 700;
  color: var(--badge-warning-text);
  background: var(--badge-warning-bg);
  padding: 0.25rem 0.625rem;
  border-radius: 999px;
  border: 1px solid var(--badge-warning-border);
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

:deep(.recruitment-rec-card__invite.el-button) {
  border-radius: 999px;
  padding-inline: 0.8rem;
  border-color: color-mix(in srgb, var(--ui-primary) 26%, var(--ui-border));
  background: color-mix(in srgb, var(--ui-primary) 12%, var(--ui-mix-base));
  color: var(--ui-primary-strong);
}

:deep(.recruitment-rec-card__invite.el-button:hover) {
  border-color: color-mix(in srgb, var(--ui-primary) 42%, var(--ui-border));
  background: color-mix(in srgb, var(--ui-primary) 18%, var(--ui-mix-base));
  color: var(--ui-primary-strong);
}

:deep(.recruitment-stop-button.el-button) {
  border-radius: 999px;
  padding-inline: 0.75rem;
}

@media (max-width: 767px) {
  .recruitment-rec-card__top {
    flex-direction: column;
  }

  .recruitment-rec-card__actions {
    width: 100%;
    align-items: stretch;
  }

  :deep(.recruitment-rec-card__invite.el-button) {
    width: 100%;
  }
}
</style>

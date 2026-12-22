<script setup lang="ts">
import { ref, computed, reactive, onMounted, onUnmounted, nextTick, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { 
    getChatHistory, sendMessage, recallMessage, markAsRead, getChatContacts, 
    toggleTop, toggleMute, clearChatHistory, toggleBlacklist,
    getGroupChatHistory, createGroupFromTeam, createGroup, getGroupMembers, updateGroupInfo,
    inviteToGroup, kickFromGroup, quitGroup, dissolveGroup, updateGroupReminders
} from '@/api/chat'
import { getMyTeams, searchUsersToInvite } from '@/api/team'
import { aiChat } from '@/api/ai-assistant'
import { 
    Setting, Promotion, Picture, Folder, Close, 
    Star, StarFilled, Bell, BellFilled, Delete, ArrowRight, CircleCheck, School, Medal, CircleCloseFilled, User,
    Plus, UserFilled, ChatDotSquare, Edit, Camera, RefreshRight, Search, DocumentCopy, Back, RefreshLeft, ArrowUp, ArrowDown
} from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'
import { getAvatarColorClass, getAvatarUrl, getUserDisplayName, getUserDisplayUid, normalizeUserIdentity } from '@/utils/user'
import { getUserCard, getPublicProfile, uploadFile } from '@/api/user'
import { ElMessage, ElMessageBox, ClickOutside as vClickOutside } from 'element-plus'
import UserCardDialog from '@/components/UserCardDialog.vue'
import AiResponseCard from '@/components/AiResponseCard.vue'
import { useAiAssistant, SYSTEM_ASSISTANT_UID } from '@/composables/useAiAssistant'
import FormPanel from '@/components/ui/FormPanel.vue'
import EmptyState from '@/components/ui/EmptyState.vue'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const {
    currentMode,
    modeLabels,
    buildChatRequest,
    getQuickQuestions,
    fetchSuggestedQuestions,
    isModeAvailable,
    getStatusMeta
} = useAiAssistant()

const EMPTY_SESSIONS_KEY = 'chat_empty_sessions'
const mobileShowSidebar = ref(true)

const getEmptySessions = () => {
    // 空会话只存当前用户自己的草稿联系人，避免多账号共用同一份本地状态。
    const allSessions = JSON.parse(sessionStorage.getItem(EMPTY_SESSIONS_KEY) || '{}')
    return allSessions[authStore.user?.uid || ''] || []
}

const saveEmptySessions = (sessions: any[]) => {
    const allSessions = JSON.parse(sessionStorage.getItem(EMPTY_SESSIONS_KEY) || '{}')
    allSessions[authStore.user?.uid || ''] = sessions
    sessionStorage.setItem(EMPTY_SESSIONS_KEY, JSON.stringify(allSessions))
}

const sortContacts = (contacts: any[]) => {
    return contacts.sort((a, b) => {
        // 1. 置顶优先
        const aTop = !!a.isTop
        const bTop = !!b.isTop
        if (aTop !== bTop) return bTop ? 1 : -1
        
        // 2. 最近消息时间优先
        const aTime = a.lastMessageTime ? new Date(a.lastMessageTime).getTime() : 0
        const bTime = b.lastMessageTime ? new Date(b.lastMessageTime).getTime() : 0
        if (aTime !== bTime) return bTime - aTime
        
        // 3. 最后用昵称兜底，保证列表排序稳定
        return getUserDisplayName(a).localeCompare(getUserDisplayName(b))
    })
}

const friends = ref<any[]>([])
const myTeams = ref<any[]>([])
const activeFriendId = ref<string | null>(null)
const activeType = ref<'USER' | 'GROUP'>('USER')
const messages = ref<any[]>([])
const inputContent = ref('')
const messageInput = ref<any>(null)
const messageContainer = ref<HTMLElement | null>(null)
const sending = ref(false)


const activeFriend = ref<any>(null)
const showRightPanel = ref(false)
const detailedUserInfo = ref<any>(null)
const groupMembers = ref<any[]>([])
const isEditingGroupName = ref(false)
const editedGroupName = ref('')
const showCreateGroupDialog = ref(false)
const createGroupTab = ref('team')
const createGroupForm = reactive({
    name: '',
    selectedContacts: [] as string[]
})

const showUserCard = ref(false)
const selectedUserId = ref<string | null>(null)

const openCard = (userId: string) => {
    selectedUserId.value = userId
    showUserCard.value = true
}

const onlineMemberCount = computed(() => {
    if (activeType.value !== 'GROUP' || !groupMembers.value) return 0
    return groupMembers.value.filter(m => getOnlineStatus(m.lastLoginTime).isOnline).length
})

// Filter friends list for manual group creation (only USER type)
const friendsForGroup = computed(() => {
    return friends.value.filter(f => f.type === 'USER')
})

const isTeamGroup = computed(() => {
    return activeType.value === 'GROUP' && activeFriend.value?.teamId
})

const isAssistantSession = computed(() => {
    return activeType.value === 'USER' && activeFriendId.value === SYSTEM_ASSISTANT_UID
})

const assistantPresetQuestions = computed(() => getQuickQuestions('CONSULT', route).slice(0, 3))
const assistantRoles = computed(() => authStore.user?.roles || [])
const hasStructuredAssistantCard = (msg: any) => {
    const payload = msg?.aiPayload
    if (!payload || payload.actionOnly) {
        return false
    }
    return Boolean(
        payload.mode ||
        payload.skillAnalysis ||
        payload.teamSuggestion ||
        payload.references?.length ||
        payload.suggestions?.length
    )
}
const getAssistantNoticeTitle = (msg: any) => {
    return msg?.aiPayload?.actionOnly ? (msg.aiPayload.warning || '') : ''
}
const getAssistantNoticeContent = (msg: any) => {
    return msg?.aiPayload?.reply || msg?.content || ''
}
const getAssistantAction = (msg: any) => {
    const payload = msg?.aiPayload
    if (!payload?.actionPath) {
        return null
    }
    return {
        label: payload.actionLabel || t('common.viewDetail'),
        path: payload.actionPath,
        query: payload.actionQuery || undefined
    }
}
const handleAssistantAction = (msg: any) => {
    const action = getAssistantAction(msg)
    if (!action) {
        return
    }
    router.push({
        path: action.path,
        query: action.query
    })
}
const lastAssistantResponse = computed(() => {
    for (let index = messages.value.length - 1; index >= 0; index -= 1) {
        const message = messages.value[index]
        if (message?.aiPayload && !message.aiPayload.actionOnly) {
            return message.aiPayload
        }
    }
    return null
})
const assistantStatus = computed(() => getStatusMeta(lastAssistantResponse.value))
const assistantStatusClass = computed(() => {
    if (assistantStatus.value.tone === 'emerald') {
        return 'border-emerald-200 bg-emerald-50/80 text-emerald-700'
    }
    if (assistantStatus.value.tone === 'amber') {
        return 'border-amber-200 bg-amber-50/90 text-amber-700'
    }
    return 'border-slate-200 bg-slate-100 text-slate-700'
})



const assistantModeMenuOpen = ref(false)
const reminders = reactive({
    value: ''
})

const isEditingReminders = ref(false)

const initReminders = () => {
    isEditingReminders.value = false
    if (activeFriend.value) {
        // 当前 UI 将四类提醒视为同一份配置，因此以前端统一字段作为展示真值。
        reminders.value = activeFriend.value.regStartReminders || '24,3,1'
    }
}

watch(() => activeFriend.value?.uid, (newUid, oldUid) => {
    if (newUid !== oldUid) {
        
        if (activeFriend.value && activeType.value === 'GROUP' && activeFriend.value.teamId) {
            initReminders()
        } else {
            isEditingReminders.value = false
        }
    }
})

const handleUpdateReminders = async () => {
    if (!activeFriendId.value) return
    try {
        console.log('Updating reminders for group:', activeFriendId.value, 'with value:', reminders.value)
        await updateGroupReminders(Number(activeFriendId.value), {
            regStart: reminders.value,
            regEnd: reminders.value,
            compStart: reminders.value,
            compEnd: reminders.value
        })
        // Update local data
        activeFriend.value.regStartReminders = reminders.value
        activeFriend.value.regEndReminders = reminders.value
        activeFriend.value.compStartReminders = reminders.value
        activeFriend.value.compEndReminders = reminders.value
        ElMessage.success(t('chat.group.reminderUpdated'))
        isEditingReminders.value = false
    } catch (e: any) {
         console.error('Update reminders failed:', e)
         ElMessage.error(e.response?.data?.message || e.message || t('common.status.failed'))
    }
}

const handleManualCreateGroup = async () => {
    if (!createGroupForm.name.trim()) {
        ElMessage.warning(t('chat.group.placeholder'))
        return
    }
    if (createGroupForm.selectedContacts.length < 2) {
        ElMessage.warning(t('chat.group.minMembers'))
        return
    }
    try {
        await createGroup(createGroupForm.name, createGroupForm.selectedContacts)
        ElMessage.success(t('chat.group.createSuccess'))
        showCreateGroupDialog.value = false
        createGroupForm.name = ''
        createGroupForm.selectedContacts = []
        fetchContacts()
    } catch (e: any) {
        ElMessage.error(e.response?.data?.message || t('common.status.failed'))
    }
}

const fetchMyTeams = async () => {
    try {
        const res = await getMyTeams()
        myTeams.value = (res as any).data || res
    } catch (e) {
        console.error('Failed to fetch teams:', e)
    }
}

const handleCreateGroup = async (team: any) => {
    try {
        await createGroupFromTeam(team.id)
        ElMessage.success(t('chat.group.createSuccess'))
        showCreateGroupDialog.value = false
        fetchContacts()
    } catch (e: any) {
        ElMessage.error(e.response?.data?.message || t('common.status.failed'))
    }
}

const openCreateGroupDialog = () => {
    showCreateGroupDialog.value = true
    createGroupTab.value = 'team'
    fetchMyTeams()
}

const handleToggleTop = async (val: boolean) => {
    if (!activeFriendId.value) return
    const currentId = activeFriendId.value
    const currentType = activeType.value
    try {
        await toggleTop(currentId, currentType)
        ElMessage.success(val ? t('chat.top') : t('chat.untop'))
        
        if (activeFriend.value && activeFriend.value.uid === currentId) {
            activeFriend.value.isTop = val
        }
        const friend = friends.value.find(f => f.uid === currentId && (f.type || 'USER') === currentType)
        if (friend) {
            friend.isTop = val
            sortContacts(friends.value)
        }
        
        setTimeout(() => {
            fetchContacts()
        }, 2000)
    } catch (e) {
        ElMessage.error(t('common.status.failed'))
        if (activeFriend.value && activeFriend.value.uid === currentId) {
            activeFriend.value.isTop = !val
        }
    }
}

const handleToggleMute = async (val: boolean) => {
    if (!activeFriendId.value) return
    const currentId = activeFriendId.value
    const currentType = activeType.value
    try {
        await toggleMute(currentId, currentType)
        ElMessage.success(val ? t('chat.mute') : t('chat.unmute'))
        
        if (activeFriend.value && activeFriend.value.uid === currentId) {
            activeFriend.value.isMuted = val
        }
        const friend = friends.value.find(f => f.uid === currentId && (f.type || 'USER') === currentType)
        if (friend) friend.isMuted = val

        setTimeout(() => {
            fetchContacts()
        }, 2000)
    } catch (e) {
        ElMessage.error(t('common.status.failed'))
        if (activeFriend.value && activeFriend.value.uid === currentId) {
            activeFriend.value.isMuted = !val
        }
    }
}

const handleToggleBlacklist = async (val: boolean) => {
    if (!activeFriendId.value || activeType.value !== 'USER') return
    const currentId = activeFriendId.value
    try {
        await toggleBlacklist(currentId)
        ElMessage.success(val ? t('chat.blacklist') : t('chat.unblacklist'))
        
        if (activeFriend.value && activeFriend.value.uid === currentId) {
            activeFriend.value.isBlocked = val
        }
        const friend = friends.value.find(f => f.uid === currentId && (f.type || 'USER') === 'USER')
        if (friend) friend.isBlocked = val

        setTimeout(() => {
            fetchContacts()
        }, 2000)
    } catch (e) {
        ElMessage.error(t('common.status.failed'))
        if (activeFriend.value && activeFriend.value.uid === currentId) {
            activeFriend.value.isBlocked = !val
        }
    }
}

const groupNameInput = ref<any>(null)
const groupAvatarInput = ref<HTMLInputElement | null>(null)
const uploadingAvatar = ref(false)

const triggerGroupAvatarUpload = () => {
    groupAvatarInput.value?.click()
}

const handleGroupAvatarChange = async (event: Event) => {
    const target = event.target as HTMLInputElement
    const file = target.files?.[0]
    if (!file) return

    // 头像文件先在前端做轻量校验，减少不必要的上传请求。
    const isJPGorPNG = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'].includes(file.type)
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

    uploadingAvatar.value = true
    try {
        const response: any = await uploadFile(formData)
        const avatarUrl = typeof response === 'string' ? response : (response.data || response)
        
        await updateGroupInfo(Number(activeFriendId.value!), { avatar: avatarUrl })
        
        activeFriend.value.avatar = avatarUrl
        ElMessage.success(t('chat.group.updateSuccess'))
        fetchContacts()
    } catch (e: any) {
        console.error(e)
        ElMessage.error(e.response?.data?.message || t('common.status.failed'))
    } finally {
        uploadingAvatar.value = false
        target.value = ''
    }
}


const startEditGroupName = () => {
    editedGroupName.value = getUserDisplayName(activeFriend.value)
    isEditingGroupName.value = true
    nextTick(() => {
        groupNameInput.value?.focus()
    })
}

const saveGroupName = async () => {
    if (!editedGroupName.value.trim() || editedGroupName.value === getUserDisplayName(activeFriend.value)) {
        isEditingGroupName.value = false
        return
    }
    try {
        await updateGroupInfo(Number(activeFriendId.value!), { name: editedGroupName.value })
        activeFriend.value.name = editedGroupName.value
        activeFriend.value.nickname = editedGroupName.value
        isEditingGroupName.value = false
        ElMessage.success(t('chat.group.updateSuccess'))
        fetchContacts()
    } catch (e) {
        ElMessage.error(t('common.status.failed'))
    }
}

const handleClearHistory = () => {
    if (!activeFriendId.value) return
    const msg = activeType.value === 'USER' ? t('chat.clearConfirm') : t('chat.clearGroupConfirm')
    ElMessageBox.confirm(msg, t('common.confirm'), {
        confirmButtonText: t('common.confirm'),
        cancelButtonText: t('common.cancel'),
        type: 'warning'
    }).then(async () => {
        try {
            await clearChatHistory(activeFriendId.value!, activeType.value)
            messages.value = []
            ElMessage.success(t('chat.clearSuccess'))
            await fetchContacts() // Refresh to update last message in contact list
            
            // 清空后不主动移除当前会话，避免用户刚删完历史就被强制跳回联系人空态。
        } catch (e: any) {
            ElMessage.error(e.response?.data?.message || t('common.status.failed'))
        }
    }).catch(() => {})
}

const toggleRightPanel = () => {
    showRightPanel.value = !showRightPanel.value
    if (showRightPanel.value && activeFriendId.value) {
        fetchDetailedUserInfo()
    }
}

const toggleButtonRef = ref()

const onClickOutside = (e: Event) => {
    // Ignore clicks on the toggle button itself to avoid conflict with its click handler
    const target = e.target as HTMLElement
    const wrapper = document.getElementById('chat-settings-toggle-btn')
    
    if (wrapper && (wrapper === target || wrapper.contains(target))) {
        return
    }
    showRightPanel.value = false
}

const fetchDetailedUserInfo = async () => {
    if (!activeFriendId.value) return
    try {
        if (activeType.value === 'USER') {
            const res = await getPublicProfile(activeFriendId.value)
            detailedUserInfo.value = (res as any).data || res
        } else {
            const res = await getGroupMembers(Number(activeFriendId.value))
            groupMembers.value = (res as any).data || res
        }
    } catch (e) {
        console.error('Failed to fetch detailed info:', e)
    }
}

const formatTime = (timeStr: string) => {
    if (!timeStr) return ''
    const date = new Date(timeStr)
    const now = new Date()
    
    // If date is invalid
    if (isNaN(date.getTime())) return ''

    if (date.toDateString() === now.toDateString()) {
        return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
    }
    if (date.getFullYear() === now.getFullYear()) {
        return date.toLocaleDateString([], { month: '2-digit', day: '2-digit' })
    }
    return date.toLocaleDateString()
}

const getOnlineStatus = (lastLoginTime: string | null) => {
    if (!lastLoginTime) return { text: t('chat.onlineStatus.offline'), isOnline: false }
    
    const lastLogin = new Date(lastLoginTime)
    const now = new Date()
    const diff = now.getTime() - lastLogin.getTime()
    
    // Consider online within 5 minutes
    if (diff < 5 * 60 * 1000) {
        return { text: t('chat.onlineStatus.online'), isOnline: true }
    }
    
    // Calculate how long ago was online
    if (diff < 60 * 60 * 1000) {
        return { text: t('chat.onlineStatus.minutesAgo', { n: Math.floor(diff / (60 * 1000)) }), isOnline: false }
    }
    if (diff < 24 * 60 * 60 * 1000) {
        return { text: t('chat.onlineStatus.hoursAgo', { n: Math.floor(diff / (60 * 60 * 1000)) }), isOnline: false }
    }
    if (diff < 30 * 24 * 60 * 60 * 1000) {
        return { text: t('chat.onlineStatus.daysAgo', { n: Math.floor(diff / (24 * 60 * 60 * 1000)) }), isOnline: false }
    }
    return { text: t('chat.onlineStatus.longTimeAgo'), isOnline: false }
}

// Message grouping logic
const groupedMessages = computed(() => {
    const groups: { date: string, messages: any[] }[] = []
    messages.value.forEach(msg => {
        // 聊天记录按自然日分组，兼容实时插入和历史加载后的统一渲染。
        const date = new Date(msg.createTime).toLocaleDateString()
        let group = groups.find(g => g.date === date)
        if (!group) {
            group = { date, messages: [] }
            groups.push(group)
        }
        group.messages.push(msg)
    })
    return groups
})

const formatGroupDate = (dateStr: string) => {
    const date = new Date(dateStr)
    const now = new Date()
    if (date.toDateString() === now.toDateString()) return t('chat.date.today')
    const yesterday = new Date(now)
    yesterday.setDate(now.getDate() - 1)
    if (date.toDateString() === yesterday.toDateString()) return t('chat.date.yesterday')
    return dateStr
}

// Context Menu
const contextMenu = reactive({
    show: false,
    x: 0,
    y: 0,
    message: null as any
})

const handleContextMenu = (e: MouseEvent, msg: any) => {
    e.preventDefault()
    contextMenu.show = true
    contextMenu.x = e.clientX
    contextMenu.y = e.clientY
    contextMenu.message = msg
}

const closeContextMenu = () => {
    contextMenu.show = false
}

const copyMessage = (text: string) => {
    navigator.clipboard.writeText(text)
    ElMessage.success(t('common.success'))
    closeContextMenu()
}

const recallMsg = async (msg: any) => {
    try {
        await recallMessage(msg.id)
        msg.isRecalled = true
        msg.content = t('chat.recalled')
        ElMessage.success(t('chat.recalled'))
    } catch (e: any) {
        ElMessage.error(e.response?.data?.message || t('common.status.failed'))
    }
    closeContextMenu()
}

// Reply logic
const replyingTo = ref<any>(null)

const setReply = (msg: any) => {
    replyingTo.value = msg
    nextTick(() => {
        messageInput.value?.focus()
    })
    closeContextMenu()
}

const cancelReply = () => {
    replyingTo.value = null
}

const scrollToMessage = (msgId: number) => {
    const el = document.querySelector(`[data-message-id="${msgId}"]`)
    if (el) {
        el.scrollIntoView({ behavior: 'smooth', block: 'center' })
        // Add a temporary highlight effect
        el.classList.add('bg-primary-100')
        setTimeout(() => {
            el.classList.remove('bg-primary-100')
        }, 2000)
    }
}

const fetchContacts = async (forceSelectId?: string) => {
    try {
        const res = await getChatContacts()
        console.log('Fetched contacts:', res)
        
        // 先缓存当前选中项，避免联系人列表刷新时把右侧会话上下文冲掉。
        const currentActiveId = activeFriendId.value
        const currentActiveType = activeType.value
        const currentActiveFriend = activeFriend.value
        
        friends.value = res.map((item: any) => normalizeUserIdentity(item))

        // 后端只返回已有消息的联系人，本地空会话需要额外合并回来。
        const emptySessions = getEmptySessions()
        const mergedFriends = [...friends.value]
        
        emptySessions.forEach((session: any) => {
            if (!mergedFriends.find(f => f.uid === session.uid && (f.type || 'USER') === (session.type || 'USER'))) {
                // 本地会话可能只有最小字段，缺头像时顺手做一次自愈刷新。
                if ((!session.avatar || session.avatar === '') && (session.type || 'USER') === 'USER') {
                    getUserCard(session.uid).then((res: any) => {
                        const userData = res.data || res
                        if (userData) {
                            // 直接原地更新对象，避免替换引用后丢失当前列表响应式状态。
                            session.avatar = userData.avatar
                            const normalizedUser = normalizeUserIdentity(userData) as any
                            session.nickname = normalizedUser.nickname
                            session.name = normalizedUser.name
                            if (userData.roles) session.roles = userData.roles
                            
                            // 本地缓存同步更新，保证下次刷新还能拿到修复后的数据。
                            saveEmptySessions(emptySessions)
                        }
                    }).catch(err => console.error('Failed to auto-refresh session info:', err))
                }
                mergedFriends.unshift(session)
            }
        })
        
        friends.value = sortContacts(mergedFriends)
        
        if (currentActiveId && !friends.value.find(f => f.uid === currentActiveId && (f.type || 'USER') === currentActiveType)) {
            if (currentActiveFriend) {
                friends.value.unshift(currentActiveFriend)
            }
        }
        
        // 联系人对象会被重建，这里把 activeFriend 指针切回新列表中的那一份。
        if (activeFriendId.value) {
            const current = friends.value.find(f => f.uid === activeFriendId.value && (f.type || 'USER') === activeType.value)
            if (current) {
                activeFriend.value = current
            }
        }

        const targetId = forceSelectId || (route.query.targetId as string) || null
        const targetType = (route.query.type as string) || 'USER'

        if (targetId) {
            console.log('Found targetId in query:', targetId)
            let friend = friends.value.find(f => f.uid === targetId && (f.type || 'USER') === targetType)
            
            if (!friend && targetType === 'USER') {
                console.log('Target friend not in contacts, fetching user card...')
                // 个人资料页跳转聊天时，对方可能还没有历史消息，需要临时补一个联系人项。
                try {
                    const res = await getUserCard(targetId)
                    const userData = (res as any).data || res
                    console.log('Fetched user card:', userData)
                    if (userData && userData.uid) {
                        friend = normalizeUserIdentity({
                            id: userData.uid,
                            uid: userData.uid,
                            name: userData.name,
                            nickname: userData.nickname,
                            avatar: userData.avatar,
                            roles: userData.roles,
                            email: userData.email,
                            lastMessage: '',
                            unreadCount: 0,
                            type: 'USER'
                        }) as any
                        
                        // 写入空会话缓存后，即使刷新页面也能保留这个入口。
                        const updatedEmptySessions = getEmptySessions()
                        if (!updatedEmptySessions.find((s: any) => s.uid === friend.uid)) {
                            updatedEmptySessions.push(friend)
                            saveEmptySessions(updatedEmptySessions)
                        }
                        
                        friends.value.unshift(friend)
                        console.log('Added temporary friend to list:', friend)
                    } else {
                        console.error('Invalid user card data received:', userData)
                    }
                } catch (e) {
                    console.error('Failed to fetch target user info:', e)
                }
            } else if (friend) {
                // 一旦后端已经返回该会话，说明它不再是“纯本地空会话”，应移出本地缓存。
                const backendFriend = res.find((f: any) => f.uid === friend.uid && (f.type || 'USER') === (friend.type || 'USER'))
                if (backendFriend) {
                    const updatedEmptySessions = getEmptySessions()
                    const filteredSessions = updatedEmptySessions.filter((s: any) => s.uid !== friend.uid)
                    if (filteredSessions.length !== updatedEmptySessions.length) {
                        saveEmptySessions(filteredSessions)
                    }
                }
            }
            if (friend && (!activeFriendId.value || activeFriendId.value !== friend.uid || forceSelectId)) {
                console.log('Auto-selecting friend:', friend.uid)
                await selectFriend(friend)
            } else if (friend) {
                console.log('Friend already active:', friend.uid)
            } else {
                console.warn('Could not find or create friend for targetId:', targetId)
            }
        }
    } catch (e) {
        console.error(e)
    }
}

const selectFriend = async (friend: any) => {
    activeFriendId.value = friend.uid
    activeFriend.value = friend
    activeType.value = friend.type || 'USER'
    
    // 处理完深链跳转后立刻清掉 query，避免刷新或二次进入时重复触发自动选中。
    if (route.query.targetId === friend.uid) {
        const query = { ...route.query }
        delete query.targetId
        delete query.type
        router.replace({ query })
    }

    await fetchMessages()
    await markRead()
    if (showRightPanel.value && activeType.value === 'USER') {
        fetchDetailedUserInfo()
    }
    if (activeType.value === 'GROUP') {
        fetchDetailedUserInfo()
    }
    // Update local unread count
    const f = friends.value.find(item => item.uid === friend.uid && (item.type || 'USER') === activeType.value)
    if (f) f.unreadCount = 0
}

const fetchMessages = async () => {
    if (!activeFriendId.value) return
    try {
        let res: any[]
        if (activeType.value === 'GROUP') {
            res = await getGroupChatHistory(Number(activeFriendId.value))
        } else {
            res = await getChatHistory(activeFriendId.value)
        }
        
        const oldLength = messages.value.length
        messages.value = res
        // 只在消息变多时自动滚到底，避免查看旧消息时被列表刷新强制拉回底部。
        if (res.length > oldLength) {
            scrollToBottom()
        }
    } catch (e) {
        console.error(e)
    }
}

const markRead = async () => {
    if (!activeFriendId.value) return
    try {
        await markAsRead(activeFriendId.value, activeType.value)
        // 侧边栏未读数和全局角标分别依赖联系人列表与外层事件，两边都要同步。
        fetchContacts()
        window.dispatchEvent(new CustomEvent('chat-read'))
    } catch (e) {
        console.error(e)
    }
}


const fillAssistantPrompt = (prompt: string) => {
    if (!prompt.trim() || !isAssistantSession.value) {
        return
    }
    inputContent.value = prompt
    nextTick(() => {
        messageInput.value?.focus()
    })
}

const sendAssistantMessage = async (prompt: string) => {
    if (!prompt.trim() || !activeFriendId.value || sending.value || !isAssistantSession.value) {
        return
    }

    try {
        sending.value = true
        // 助手模式的上下文由 buildChatRequest 统一拼装，这里只负责提交和刷新会话。
        await aiChat(buildChatRequest(prompt, 'CONSULT', route))
        inputContent.value = ''
        replyingTo.value = null
        await fetchMessages()
        await fetchContacts()
        await markRead()
        nextTick(() => {
            scrollToBottom()
        })
    } catch (e: any) {
        console.error(e)
        ElMessage.error(e.response?.data?.message || e.message || t('chat.sendFailed'))
    } finally {
        sending.value = false
    }
}

const handleSend = async () => {
    if (!inputContent.value.trim() || !activeFriendId.value || sending.value) return
    
    try {
        if (isAssistantSession.value) {
            await sendAssistantMessage(inputContent.value)
            return
        }

        sending.value = true
        const replyToId = replyingTo.value?.id

        const payload: any = {
            content: inputContent.value,
            replyToId
        }
        
        if (activeType.value === 'GROUP') {
            payload.groupId = activeFriendId.value
        } else {
            payload.receiverId = activeFriendId.value
        }
        
        const res = await sendMessage(payload)
        
        // 发送成功后，原来的“空会话”就变成真实会话，可以立即从本地缓存剔除。
        if (activeType.value === 'USER') {
            const updatedEmptySessions = getEmptySessions()
            const filteredSessions = updatedEmptySessions.filter((s: any) => s.uid !== activeFriendId.value)
            if (filteredSessions.length !== updatedEmptySessions.length) {
                saveEmptySessions(filteredSessions)
            }
        }

        // 后端实时广播可能稍后才到，这里先补齐一份本地消息，保证发送手感即时。
        const newMsg = {
            ...(res.data || res),
            sender: {
                uid: authStore.user?.uid,
                name: getUserDisplayName(authStore.user),
                nickname: getUserDisplayName(authStore.user),
                avatar: authStore.user?.avatar,
                roles: authStore.user?.roles
            },
            replyTo: replyingTo.value ? { ...replyingTo.value } : null
        }
        messages.value.push(newMsg)
        inputContent.value = ''
        replyingTo.value = null
        nextTick(() => {
            scrollToBottom()
        })
        fetchContacts() // Update last message in sidebar
    } catch (e) {
        console.error(e)
        if (!isAssistantSession.value) {
            ElMessage.error(t('chat.sendFailed'))
        }
    } finally {
        if (!isAssistantSession.value) {
            sending.value = false
        }
    }
}

const scrollToBottom = () => {
    nextTick(() => {
        if (messageContainer.value) {
            messageContainer.value.scrollTop = messageContainer.value.scrollHeight
        }
    })
}

const showInviteDialog = ref(false)
const inviteTab = ref('friends')
const searchQuery = ref('')
const searchResults = ref<any[]>([])
const inviteLoading = ref(false)

// Filter friends who are not in the group
const sortedFriendsToInvite = computed(() => {
    const userFriends = friends.value.filter(f => f.type === 'USER')
    if (!groupMembers.value || groupMembers.value.length === 0) return userFriends
    
    const memberUids = groupMembers.value.map(m => m.uid)
    const inGroup = []
    const notInGroup = []
    
    for (const friend of userFriends) {
        if (memberUids.includes(friend.uid)) {
            inGroup.push(friend)
        } else {
            notInGroup.push(friend)
        }
    }
    
    // 未入群联系人排前面，减少重复邀请时的视觉干扰。
    return [...notInGroup, ...inGroup]
})

const isGroupMember = (userId: string) => {
    if (!groupMembers.value) return false
    return groupMembers.value.some(m => m.uid === userId)
}

const openInviteDialog = () => {
    inviteTab.value = 'friends'
    searchQuery.value = ''
    searchResults.value = []
    showInviteDialog.value = true
}

const handleSearch = async () => {
    if (!searchQuery.value) return
    inviteLoading.value = true
    try {
        const res = await searchUsersToInvite(searchQuery.value)
        searchResults.value = res
    } catch (e) {
        console.error(e)
    } finally {
        inviteLoading.value = false
    }
}

const handleInviteSingle = async (user: any) => {
    try {
        await inviteToGroup(Number(activeFriendId.value!), [user.uid])
        ElMessage.success(t('common.status.success'))
        // Refresh member list
        await fetchDetailedUserInfo()
    } catch (e: any) {
        ElMessage.error(e.response?.data?.message || t('common.status.failed'))
    }
}

const handleKick = async (member: any) => {
    try {
        await ElMessageBox.confirm(t('chat.group.kickConfirm', { name: getUserDisplayName(member) }), t('common.confirm'), {
            type: 'warning'
        })
        await kickFromGroup(Number(activeFriendId.value!), member.uid)
        ElMessage.success(t('common.status.success'))
        fetchDetailedUserInfo()
    } catch (e: any) {
        if (e !== 'cancel') {
             ElMessage.error(e.response?.data?.message || t('common.status.failed'))
        }
    }
}

const handleQuitGroup = async () => {
    try {
        await ElMessageBox.confirm(t('chat.group.quitConfirm'), t('common.confirm'), {
            type: 'warning'
        })
        await quitGroup(Number(activeFriendId.value!))
        ElMessage.success(t('common.status.success'))
        // Reset active friend and reload
        activeFriendId.value = null
        activeFriend.value = null
        showRightPanel.value = false
        fetchContacts()
    } catch (e: any) {
        if (e !== 'cancel') {
             ElMessage.error(e.response?.data?.message || t('common.status.failed'))
        }
    }
}

const handleDissolveGroup = async () => {
    try {
        await ElMessageBox.confirm(t('chat.group.dissolveConfirm'), t('common.confirm'), {
            type: 'warning',
            confirmButtonClass: 'el-button--danger'
        })
        await dissolveGroup(Number(activeFriendId.value!))
        ElMessage.success(t('common.status.success'))
        // Reset active friend and reload
        activeFriendId.value = null
        activeFriend.value = null
        showRightPanel.value = false
        fetchContacts()
    } catch (e: any) {
        if (e !== 'cancel') {
             ElMessage.error(e.response?.data?.message || t('common.status.failed'))
        }
    }
}

const handleNewChatMessage = (event: any) => {
    const msg = event.detail
    const isGroup = !!msg.groupId
    const targetId = isGroup ? String(msg.groupId) : String(msg.sender.uid)
    const targetType = isGroup ? 'GROUP' : 'USER'

    console.log('Received real-time message:', msg)

    // 实时消息优先修正侧边栏摘要；当前会话命中时再追加到正文区。
    const friendIndex = friends.value.findIndex(f => String(f.uid) === targetId && (f.type || 'USER') === targetType)
    if (friendIndex !== -1) {
        const friend = friends.value[friendIndex]
        friend.lastMessage = msg.content
        friend.lastMessageTime = msg.createTime
        
        // 当前未打开该会话时只累计未读，不打断用户正在看的对话。
        if (activeFriendId.value !== targetId || activeType.value !== targetType) {
            friend.unreadCount = (friend.unreadCount || 0) + 1
            // 非置顶会话收到新消息后上浮，模拟常见 IM 的会话更新行为。
            if (!friend.isTop) {
                friends.value.splice(friendIndex, 1)
                friends.value.unshift(friend)
            }
        } else {
            // 当前正在聊天时直接补到消息流，并做一次去重防止回声。
            if (!messages.value.some(m => m.id === msg.id)) {
                messages.value.push(msg)
                nextTick(() => {
                    scrollToBottom()
                })
                markRead()
            }
        }
    } else {
        // Not in current list, might be a new contact, refresh whole list
        fetchContacts()
    }
}

onMounted(() => {
    console.log('ChatView mounted, query:', route.query)
    // 初次进入先拉联系人，再根据 query 决定是否自动打开某个会话。
    fetchContacts()
    if (showRightPanel.value && activeFriendId.value) {
        fetchDetailedUserInfo()
    }
    
    window.addEventListener('new-chat-message', handleNewChatMessage as EventListener)
    fetchSuggestedQuestions(route)
})


onUnmounted(() => {
    window.removeEventListener('new-chat-message', handleNewChatMessage as EventListener)
})

watch(() => route.query.targetId, (newId) => {
    if (newId) {
        const id = String(newId)
        const friend = friends.value.find(f => f.uid === id)
        if (friend) {
            if (activeFriendId.value !== id) {
                selectFriend(friend)
            }
        } else {
            // Not in current list, fetch contacts to load the new target
            fetchContacts(id)
        }
    }
})
</script>

<template>
    <div
        class="flex h-[calc(100dvh-148px)] md:h-[calc(100vh-100px)] w-full overflow-hidden rounded-[20px] md:rounded-[24px]"
        style="background: var(--ui-surface); border: 1px solid var(--ui-border); box-shadow: var(--ui-shadow-md);"
    >
        <!-- Sidebar -->
        <div
            class="flex-col w-full md:w-[280px] lg:w-[304px] xl:w-[320px] shrink-0"
            :class="!mobileShowSidebar && activeFriendId ? 'hidden md:flex' : 'flex'"
            style="border-right: 1px solid var(--ui-border); background: linear-gradient(180deg, var(--ui-surface-strong) 0%, var(--ui-surface-soft) 100%);"
        >
            <div class="px-4 py-3.5" style="border-bottom: 1px solid var(--ui-border);">
                <div class="mb-3 flex items-center justify-between">
                    <h2 class="text-lg font-bold text-[var(--ui-text)]">{{ t('chat.contacts') }}</h2>
                    <el-button 
                        v-if="authStore.user?.roles?.some(r => ['ROLE_ADMIN', 'ROLE_STUDENT', 'ROLE_TEACHER', 'ROLE_DEPT_ADMIN'].includes(r))"
                        circle 
                        plain 
                        :icon="Plus" 
                        size="small"
                        :title="t('chat.group.create')"
                        @click="openCreateGroupDialog"
                    />
                </div>
                <el-input 
                    :placeholder="t('chat.searchPlaceholder')" 
                    prefix-icon="Search"
                    clearable
                    class="chat-search-input w-full"
                />
            </div>
            <div class="flex-1 overflow-y-auto px-2 py-2 custom-scrollbar">
                <div 
                    v-for="friend in friends" 
                    :key="friend.uid"
                    class="relative my-1 flex cursor-pointer items-center gap-3 rounded-2xl border border-transparent px-3 py-3 transition-all duration-200 hover:-translate-y-[1px] hover:bg-[var(--ui-surface-strong)] hover:shadow-[0_10px_24px_rgba(15,23,42,0.06)]"
                    :class="[
                        activeFriendId === friend.uid ? 'border-primary-100 dark:border-primary-800/60 bg-primary-50/80 dark:bg-primary-900/35 shadow-[0_12px_28px_rgba(99,102,241,0.12)]' : (friend.isTop ? 'bg-[var(--ui-surface-soft)]' : '')
                    ]"
                    @click="selectFriend(friend); mobileShowSidebar = false"
                >
                    <div v-if="friend.isTop" class="absolute top-0 right-0 w-0 h-0 border-t-[12px] border-t-primary-200 dark:border-t-primary-700 border-l-[12px] border-l-transparent"></div>
                    <div class="relative flex-shrink-0">
                        <el-avatar 
                            :size="44" 
                            :src="getAvatarUrl(friend.avatar)" 
                            class="border border-[var(--ui-border)] shadow-sm"
                            :class="[
                                getAvatarColorClass(friend.type || 'USER', friend.roles),
                                'shadow-sm border-2 border-white dark:border-neutral-800'
                            ]"
                        >
                        </el-avatar>
                        <!-- Online Status Dot in List (Only for Users) -->
                        <span 
                            v-if="friend.type !== 'GROUP' && getOnlineStatus(friend.lastLoginTime).isOnline"
                            class="absolute bottom-0 right-0 w-3 h-3 bg-green-500 border-2 border-white dark:border-neutral-800 rounded-full shadow-sm"
                        ></span>
                    </div>
                    <div class="overflow-hidden flex-1 min-w-0">
                        <div class="mb-1 flex items-baseline justify-between gap-2">
                            <div class="flex items-center gap-1 truncate text-[15px] font-semibold text-[var(--ui-text)]">
                                {{ getUserDisplayName(friend) }}
                                <el-icon v-if="friend.isMuted" class="text-[var(--ui-text-faint)] text-xs"><BellFilled /></el-icon>
                            </div>
                            <div v-if="friend.lastMessageTime" class="ml-2 flex-shrink-0 text-[11px] font-medium text-[var(--ui-text-faint)]">{{ formatTime(friend.lastMessageTime) }}</div>
                        </div>
                        <div class="flex justify-between items-center">
                            <div class="truncate pr-2 text-[13px] text-[var(--ui-text-soft)]">{{ friend.lastMessage || t('chat.noMessage') }}</div>
                            <el-badge v-if="friend.unreadCount > 0" :value="friend.unreadCount" :max="99" />
                        </div>
                    </div>
                </div>
                <div v-if="friends.length === 0" class="flex h-36 flex-col items-center justify-center text-[var(--ui-text-faint)]">
                    <el-icon :size="40" class="mb-2 opacity-60"><User /></el-icon>
                    <span class="text-sm">{{ t('chat.noContacts') }}</span>
                </div>
            </div>
        </div>

        <!-- Main Chat Area -->
        <div
            class="relative flex-1 flex-col min-w-0 overflow-hidden"
            :class="mobileShowSidebar || !activeFriendId ? 'hidden md:flex' : 'flex'"
            style="background: var(--ui-surface-soft);"
        >
            <!-- Header -->
            <div v-if="activeFriend" class="z-40 flex items-center justify-between gap-2 px-3 sm:px-5 py-3.5 backdrop-blur-sm" style="border-bottom: 1px solid var(--ui-border); background: color-mix(in srgb, var(--ui-surface-strong) 90%, transparent); box-shadow: 0 8px 24px rgba(15,23,42,0.04);">
                <div class="flex items-center gap-2.5 sm:gap-3.5 min-w-0">
                        <el-button
                            circle
                            text
                            :icon="Back"
                            class="md:!hidden shrink-0"
                            :aria-label="t('common.back')"
                            @click="mobileShowSidebar = true"
                        />
                        <el-avatar 
                            :size="40" 
                            :src="getAvatarUrl(activeFriend.avatar)" 
                            class="border border-[var(--ui-border)] shadow-sm transition-opacity shrink-0"
                            :class="getAvatarColorClass(activeType, activeFriend.roles)"
                        >
                        </el-avatar>
                    <div class="min-w-0">
                        <div class="flex flex-wrap items-center gap-2">
                            <div class="text-[16px] sm:text-[17px] font-semibold text-[var(--ui-text)] truncate">{{ getUserDisplayName(activeFriend) }}</div>
                            <template v-if="isAssistantSession">
                                <span class="rounded-full border px-2.5 py-1 text-[11px] font-medium" :class="assistantStatusClass">
                                    {{ assistantStatus.label }}
                                </span>
                            </template>
                        </div>
                        <div v-if="!isAssistantSession" class="mt-0.5 flex items-center gap-1.5">
                        <template v-if="activeType === 'GROUP'">
                            <span class="w-2 h-2 rounded-full" :class="onlineMemberCount > 0 ? 'bg-green-500 shadow-[0_0_8px_rgba(34,197,94,0.6)]' : 'bg-neutral-300'"></span>
                            <span class="text-xs text-neutral-500">{{ t('chat.group.onlineCount', { n: onlineMemberCount }) }}</span>
                        </template>
                        <template v-else>
                            <span class="w-2 h-2 rounded-full" :class="getOnlineStatus(activeFriend.lastLoginTime).isOnline ? 'bg-green-500 shadow-[0_0_8px_rgba(34,197,94,0.6)]' : 'bg-neutral-300'"></span>
                            <span class="text-xs text-neutral-500">{{ getOnlineStatus(activeFriend.lastLoginTime).text }}</span>
                        </template>
                    </div>
                    </div>
                </div>
                <div>
                    <div id="chat-settings-toggle-btn" ref="toggleButtonRef" class="inline-block relative">
                        <el-button 
                            circle 
                            plain 
                            :icon="Setting" 
                            class="text-neutral-500 hover:text-primary-600 transition-all hover:scale-110" 
                            :class="{'!text-primary-600 !bg-primary-50': showRightPanel}"
                            :title="activeType === 'GROUP' ? t('chat.group.settings') : t('chat.userSettings')" 
                            @click="toggleRightPanel"
                        />
                    </div>
                </div>
            </div>
            
            <div v-if="!activeFriendId" class="flex flex-1 flex-col items-center justify-center bg-[var(--ui-surface-soft)] text-[var(--ui-text-soft)]">
                <div class="mb-4 flex h-20 w-20 items-center justify-center rounded-full bg-[var(--ui-surface-strong)] border border-[var(--ui-border)] shadow-sm">
                    <el-icon :size="40" class="text-[var(--ui-text-faint)]"><Promotion /></el-icon>
                </div>
                <div class="text-lg font-medium text-[var(--ui-text-soft)]">{{ t('chat.selectContact') }}</div>
            </div>

            <template v-else>
                <!-- Messages -->
                <div 
                    ref="messageContainer"
                    class="flex-1 overflow-y-auto px-3 sm:px-4 py-4 scroll-smooth"
                >
                    <div class="mx-auto flex w-full max-w-[960px] flex-col gap-4">
                        <div v-for="group in groupedMessages" :key="group.date" class="space-y-4">
                            <!-- Date Separator -->
                            <div class="flex justify-center">
                                <span class="rounded-full border border-[var(--ui-border)] bg-[var(--ui-surface-strong)] px-3 py-1 text-[11px] font-medium tracking-wider text-[var(--ui-text-soft)] shadow-sm">
                                    {{ formatGroupDate(group.date) }}
                                </span>
                            </div>

                            <div 
                                v-for="msg in group.messages" 
                                :key="msg.id"
                                class="flex flex-col"
                                :class="msg.sender.uid === authStore.user?.uid ? 'items-end' : 'items-start'"
                            >
                                <!-- Recall Message -->
                                <div v-if="msg.isRecalled" class="my-1 flex w-full justify-center">
                                    <span class="rounded-full bg-[var(--ui-surface-strong)] border border-[var(--ui-border)] px-3 py-1 text-[11px] text-[var(--ui-text-soft)] shadow-sm">
                                        {{ msg.sender.uid === authStore.user?.uid ? t('common.you') : getUserDisplayName(msg.sender) }} {{ t('chat.recalled') }}
                                    </span>
                                </div>

                                <!-- System Assistant Message (Structured) -->
                                <div v-if="msg.sender.uid === SYSTEM_ASSISTANT_UID" class="my-2 flex w-full justify-center px-1">
                                    <div class="w-full max-w-[780px]">
                                        <AiResponseCard v-if="hasStructuredAssistantCard(msg) && msg.aiPayload" :response="msg.aiPayload" />
                                        <div v-else class="rounded-[22px] border border-amber-200/80 dark:border-amber-800/50 bg-amber-50/90 dark:bg-amber-950/35 p-4 shadow-[0_10px_30px_rgba(251,191,36,0.12)]">
                                            <div class="flex items-center gap-2 text-xs font-bold text-amber-700 dark:text-amber-300">
                                                <el-icon><Bell /></el-icon>
                                                {{ getUserDisplayName(msg.sender) || t('chat.systemAssistant') }}
                                            </div>
                                            <div v-if="getAssistantNoticeTitle(msg)" class="mt-2 text-sm font-semibold text-slate-800 dark:text-neutral-100">
                                                {{ getAssistantNoticeTitle(msg) }}
                                            </div>
                                            <div class="mt-2 whitespace-pre-wrap text-sm leading-relaxed text-slate-700 dark:text-neutral-300">
                                                {{ getAssistantNoticeContent(msg) }}
                                            </div>
                                            <div class="mt-3 flex items-center justify-between gap-3">
                                                <div class="text-[10px] text-slate-400 dark:text-neutral-400">
                                                    {{ formatTime(msg.createTime) }}
                                                </div>
                                                <el-button
                                                    v-if="getAssistantAction(msg)"
                                                    type="primary"
                                                    size="small"
                                                    round
                                                    class="!font-semibold"
                                                    @click="handleAssistantAction(msg)"
                                                >
                                                    {{ getAssistantAction(msg)?.label }}
                                                    <el-icon class="ml-1"><ArrowRight /></el-icon>
                                                </el-button>
                                            </div>
                                        </div>
                                    </div>
                                </div>

                                <!-- Regular Message -->
                                <div v-else class="flex max-w-[88%] sm:max-w-[78%] gap-2.5 lg:max-w-[74%]" :class="msg.sender.uid === authStore.user?.uid ? 'flex-row-reverse' : 'flex-row'">
                                    <el-avatar 
                                        :size="34" 
                                        :src="getAvatarUrl(msg.sender.avatar)"
                                        class="cursor-pointer flex-shrink-0 border border-[var(--ui-border)] shadow-sm transition-opacity"
                                        :class="getAvatarColorClass('USER', msg.sender.roles)"
                                        @click.stop="openCard(msg.sender.uid)"
                                    />
                                    
                                    <div class="flex flex-col gap-1 min-w-0" :class="msg.sender.uid === authStore.user?.uid ? 'items-end' : 'items-start'">
                                        <div class="mb-0.5 flex items-center gap-2">
                                            <span class="text-[11px] font-medium text-[var(--ui-text-soft)]">{{ getUserDisplayName(msg.sender) }}</span>
                                            <span class="text-[10px] text-[var(--ui-text-faint)]">{{ formatTime(msg.createTime) }}</span>
                                        </div>
                                        
                                        <!-- Reply Content -->
                                        <div 
                                            v-if="msg.replyTo" 
                                            class="mb-1 max-w-full sm:max-w-md cursor-pointer truncate rounded-xl border border-[var(--ui-border)] bg-[var(--ui-surface-strong)] px-3 py-2 text-xs text-[var(--ui-text-soft)] transition-colors hover:bg-[var(--ui-surface-soft)]"
                                            @click="scrollToMessage(msg.replyTo.id)"
                                        >
                                            <span class="mr-1 font-medium">{{ getUserDisplayName(msg.replyTo.sender) }}:</span>
                                            {{ msg.replyTo.content }}
                                        </div>

                                        <div 
                                            :data-message-id="msg.id"
                                            class="group relative max-w-full cursor-default select-text break-words rounded-[20px] px-4 py-2.5 text-[14px] leading-relaxed shadow-[0_8px_24px_rgba(15,23,42,0.05)] transition-colors duration-500"
                                            :class="msg.sender.uid === authStore.user?.uid 
                                                ? 'rounded-tr-none bg-gradient-to-br from-primary-500 to-primary-600 text-white shadow-[0_12px_28px_rgba(99,102,241,0.22)]' 
                                                : 'rounded-tl-none border border-[var(--ui-border)] bg-[var(--ui-surface-strong)] text-[var(--ui-text)]'"
                                            @contextmenu="handleContextMenu($event, msg)"
                                        >
                                            {{ msg.content }}
                                            
                                            <!-- Read Status for sender -->
                                            <div v-if="msg.sender.uid === authStore.user?.uid" class="absolute bottom-1 -left-11 flex items-center gap-1 opacity-0 transition-opacity group-hover:opacity-100">
                                                <span class="text-[10px]" :class="msg.read ? 'font-medium text-primary-500' : 'text-neutral-400'">
                                                    {{ msg.read ? t('chat.read') : t('chat.unread') }}
                                                </span>
                                                <el-icon v-if="msg.read" :size="10" class="text-primary-500"><CircleCheck /></el-icon>
                                            </div>
                                        </div>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- Input Area -->
                <div class="px-4 py-3 backdrop-blur-sm" style="border-top: 1px solid var(--ui-border); background: color-mix(in srgb, var(--ui-surface-strong) 86%, transparent);">
                    <div v-if="isAssistantSession" class="assistant-composer mx-auto w-full max-w-[960px]">
                        <div class="assistant-toolbar">
                            <div class="assistant-toolbar__prompts">
                                <button
                                    v-for="(action, index) in assistantPresetQuestions"
                                    :key="action.label"
                                    type="button"
                                    class="assistant-toolbar__prompt"
                                    @click="fillAssistantPrompt(action.prompt)"
                                >
                                    {{ action.label }}
                                </button>
                            </div>
                            <span class="assistant-toolbar__status" :class="assistantStatusClass">
                                {{ assistantStatus.label }}
                            </span>
                        </div>

                        <div class="assistant-composer__input">
                            <div class="flex items-end gap-2.5">
                                <el-input
                                    ref="messageInput"
                                    v-model="inputContent"
                                    type="textarea"
                                    :rows="2"
                                    :placeholder="t('aiAssistant.placeholders.CONSULT')"
                                    resize="none"
                                    class="chat-input flex-1"
                                    @keydown.enter.prevent="handleSend"
                                />
                                <el-button 
                                    type="primary" 
                                    class="!h-11 !rounded-2xl px-5 shadow-md shadow-primary-200 bg-primary-500 border-primary-500 hover:bg-primary-600 hover:border-primary-600 transition-all hover:scale-105"
                                    :disabled="!inputContent.trim() || sending"
                                    @click="handleSend"
                                >
                                    <el-icon class="mr-1.5"><Promotion /></el-icon>
                                    {{ sending ? t('common.loading') : t('chat.send') }}
                                </el-button>
                            </div>
                        </div>
                    </div>

                    <div v-else class="mx-auto w-full max-w-[960px] rounded-[24px] p-3" style="border: 1px solid var(--ui-border); background: color-mix(in srgb, var(--ui-surface-strong) 94%, transparent); box-shadow: var(--ui-shadow-sm);">
                        <!-- Reply Preview -->
                        <div v-if="replyingTo" class="mb-3 flex items-center justify-between rounded-2xl border border-primary-100 dark:border-primary-800/60 bg-primary-50/60 dark:bg-primary-900/30 px-3 py-2.5">
                            <div class="flex flex-col truncate text-xs">
                                <span class="mb-0.5 font-bold text-primary-600 dark:text-primary-300">{{ t('chat.replying', { name: getUserDisplayName(replyingTo.sender) }) }}</span>
                                <span class="truncate text-[var(--ui-text-soft)]">{{ replyingTo.content }}</span>
                            </div>
                            <el-button link :icon="Close" @click="cancelReply" class="!p-1"></el-button>
                        </div>

                        <!-- Toolbar -->
                        <div class="mb-2 flex items-center gap-3 px-1">
                            <el-tooltip :content="t('chat.image')" placement="top">
                                <el-button link :icon="Picture" class="!text-neutral-500 hover:!text-primary-500"></el-button>
                            </el-tooltip>
                            <el-tooltip :content="t('chat.file')" placement="top">
                                <el-button link :icon="Folder" class="!text-neutral-500 hover:!text-primary-500"></el-button>
                            </el-tooltip>
                        </div>

                        <div class="flex items-end gap-2.5">
                            <el-input
                                ref="messageInput"
                                v-model="inputContent"
                                type="textarea"
                                :rows="2"
                                :placeholder="t('chat.inputPlaceholder')"
                                resize="none"
                                class="chat-input flex-1"
                                @keydown.enter.prevent="handleSend"
                            />
                            <el-button 
                                type="primary" 
                                class="!h-11 !rounded-2xl px-5 shadow-md shadow-primary-200 bg-primary-500 border-primary-500 hover:bg-primary-600 hover:border-primary-600 transition-all hover:scale-105"
                                :disabled="!inputContent.trim() || sending"
                                @click="handleSend"
                            >
                                <el-icon class="mr-1.5"><Promotion /></el-icon>
                                {{ sending ? t('common.loading') : t('chat.send') }}
                            </el-button>
                        </div>
                    </div>
                </div>

                <!-- Right Profile Panel -->
                <transition name="el-zoom-in-right">
                    <div v-if="showRightPanel && activeFriend" v-click-outside="onClickOutside" class="absolute right-0 top-0 bottom-0 w-full max-w-[320px] backdrop-blur-xl flex flex-col z-50" style="border-left: 1px solid var(--ui-border); background: var(--ui-overlay); box-shadow: -10px 0 30px rgba(0,0,0,0.08);">
                        <!-- Drawer Header -->
                        <div class="px-4 py-3 flex items-center justify-between border-b border-[var(--ui-border)] bg-transparent">
                            <span class="text-sm font-bold text-[var(--ui-text)]">{{ activeType === 'GROUP' ? t('chat.group.settings') : t('chat.userSettings') }}</span>
                            <el-button link :icon="Close" @click="toggleRightPanel" class="!text-neutral-400 hover:!text-neutral-600" />
                        </div>

                        <!-- User/Group Card Header -->
                        <div class="p-6 flex flex-col items-center border-b border-[var(--ui-border)] bg-gradient-to-b from-primary-50/20 dark:from-primary-900/20 to-transparent relative">
                            <div class="relative group">
                                <el-avatar 
                                     :size="80" 
                                     :src="getAvatarUrl(activeFriend.avatar)" 
                                     class="mb-3 border-4 border-white shadow-md transition-transform"
                                     :class="getAvatarColorClass(activeType, activeFriend.roles)"
                                 >
                                 </el-avatar>
                                <!-- Upload Overlay for Group Owner -->
                                <div 
                                    v-if="activeType === 'GROUP' && activeFriend.creatorId === authStore.user?.uid"
                                    class="absolute inset-0 bg-black/40 rounded-full flex items-center justify-center opacity-0 group-hover:opacity-100 transition-opacity cursor-pointer mb-3"
                                    @click="triggerGroupAvatarUpload"
                                    :title="t('chat.group.changeAvatar')"
                                >
                                    <el-icon class="text-white" :size="24" :class="{'is-loading': uploadingAvatar}">
                                        <RefreshRight v-if="uploadingAvatar" />
                                        <Camera v-else />
                                    </el-icon>
                                </div>
                                <input type="file" ref="groupAvatarInput" class="hidden" accept="image/*" @change="handleGroupAvatarChange" />
                            </div>
                            
                            <div v-if="isEditingGroupName && activeType === 'GROUP'" class="flex items-center gap-2 mb-1 w-full px-4">
                                <el-input 
                                    ref="groupNameInput"
                                    v-model="editedGroupName" 
                                    size="small" 
                                    @keyup.enter="saveGroupName"
                                    @blur="saveGroupName"
                                />
                            </div>
                            <h3 v-else class="text-lg font-bold text-neutral-800 mb-1 flex items-center gap-2">
                                {{ getUserDisplayName(activeFriend) }}
                                <el-icon 
                                    v-if="activeType === 'GROUP' && activeFriend.creatorId === authStore.user?.uid" 
                                    class="text-neutral-400 cursor-pointer hover:text-primary-500 text-sm"
                                    @click="startEditGroupName"
                                >
                                    <Edit />
                                </el-icon>
                            </h3>
                            
                            <template v-if="activeType === 'USER'">
                                <div v-if="detailedUserInfo" class="flex flex-col items-center gap-1 mb-3 text-center">
                                    <span class="text-xs text-neutral-500 flex items-center gap-1">
                                        <el-icon><School /></el-icon> {{ detailedUserInfo.college || t('chat.unknownCollege') }}
                                    </span>
                                    <span class="text-xs text-neutral-500 flex items-center gap-1">
                                        <el-icon><Medal /></el-icon> 
                                        <template v-if="activeFriend.roles.includes('ROLE_TEACHER')">
                                             {{ detailedUserInfo.title || t('chat.unknownTitle') }}
                                         </template>
                                         <template v-else-if="activeFriend.roles.includes('ROLE_STUDENT')">
                                             {{ detailedUserInfo.major || t('chat.unknownMajorOnly') }}
                                         </template>
                                         <template v-else>
                                             {{ detailedUserInfo.major || detailedUserInfo.title || t('chat.unknownMajor') }}
                                         </template>
                                    </span>
                                </div>

                                <div class="flex flex-wrap justify-center gap-2">
                                    <el-tag 
                                        v-for="role in activeFriend.roles" 
                                        :key="role"
                                        size="small"
                                        effect="plain"
                                        round
                                        :type="role === 'ROLE_ADMIN' ? 'danger' : role === 'ROLE_TEACHER' ? 'warning' : role === 'ROLE_STUDENT' ? 'success' : 'info'"
                                    >
                                        {{ t('chat.roles.' + role) }}
                                    </el-tag>
                                </div>

                                <!-- View Profile Button -->
                                <div class="mt-4 w-full px-6">
                                    <el-button 
                                        type="primary" 
                                        class="w-full !rounded-xl !h-10 shadow-sm"
                                        plain
                                        :icon="User"
                                        @click="router.push(`/user/profile/${activeFriend.uid}`)"
                                    >
                                        {{ t('chat.viewProfile') }}
                                    </el-button>
                                </div>
                            </template>
                            <template v-else>
                                <div class="text-xs text-neutral-400 mt-1">{{ t('chat.group.groupId', { id: activeFriend.uid }) }}</div>
                            </template>
                        </div>

                        <div class="flex-1 overflow-y-auto p-4 custom-scrollbar space-y-6">
                            <!-- Group Members (Only for GROUP) -->
                            <section v-if="activeType === 'GROUP'">
                                <h4 class="text-[11px] font-bold text-neutral-400 uppercase tracking-widest mb-3 flex items-center justify-between px-2">
                                    <span>{{ t('chat.group.members') }} ({{ groupMembers.length }})</span>
                                    <el-icon v-if="!isTeamGroup" class="cursor-pointer hover:text-primary-500" @click="openInviteDialog"><Plus /></el-icon>
                                </h4>
                                <div class="grid grid-cols-4 gap-2 px-1">
                                    <div 
                                        v-for="member in groupMembers" 
                                        :key="member.uid"
                                        class="flex flex-col items-center gap-1 group cursor-pointer relative"
                                    >
                                        <!-- Kick Button (Owner only, not self) -->
                                        <div 
                                            v-if="activeFriend.creatorId === authStore.user?.uid && member.uid !== authStore.user?.uid && !isTeamGroup"
                                            class="absolute -top-1 -right-1 w-4 h-4 bg-red-500 rounded-full flex items-center justify-center text-white opacity-0 group-hover:opacity-100 transition-opacity z-10 hover:bg-red-600 shadow-sm"
                                            @click.stop="handleKick(member)"
                                            :title="t('chat.group.kick')"
                                        >
                                            <el-icon :size="10"><Close /></el-icon>
                                        </div>

                                        <el-avatar 
                                            :size="40" 
                                            :src="getAvatarUrl(member.avatar)"
                                            class="border border-neutral-100 shadow-sm group-hover:shadow-md transition-all !text-xs"
                                            :class="getAvatarColorClass('USER', member.roles)"
                                            @click.stop="openCard(member.uid)"
                                        />
                                        <span class="text-[10px] text-neutral-500 truncate w-full text-center">{{ getUserDisplayName(member) }}</span>
                                    </div>
                                    <!-- Invite more -->
                                    <div v-if="!isTeamGroup" class="flex flex-col items-center gap-1 group cursor-pointer" @click="openInviteDialog">
                                        <div class="w-10 h-10 rounded-full border-2 border-dashed border-neutral-200 flex items-center justify-center text-neutral-300 group-hover:border-primary-300 group-hover:text-primary-400 transition-all">
                                            <el-icon :size="20"><Plus /></el-icon>
                                        </div>
                                        <span class="text-[10px] text-neutral-400">{{ t('chat.group.invite') }}</span>
                                    </div>
                                </div>
                            </section>

                            <!-- Competition Reminders (Only for Team Groups) -->
                            <section v-if="isTeamGroup">
                                <h4 class="text-[11px] font-bold text-neutral-400 uppercase tracking-widest mb-3 flex items-center justify-between px-2">
                                    <span>{{ t('chat.group.reminders') }}</span>
                                    <el-button 
                                        v-if="activeFriend.creatorId === authStore.user?.uid" 
                                        :type="isEditingReminders ? 'primary' : 'danger'" 
                                        link 
                                        size="small" 
                                        @click="isEditingReminders ? handleUpdateReminders() : (isEditingReminders = true)"
                                    >{{ isEditingReminders ? t('common.save') : t('common.edit') }}</el-button>
                                </h4>
                                <div class="bg-white/40 rounded-2xl p-3 border border-neutral-100/50 backdrop-blur-md space-y-3">
                                    <div class="text-[10px] text-neutral-400 px-1 whitespace-pre-line">
                                        {{ t('chat.group.remindersHint') }}
                                    </div>
                                    
                                    <div class="space-y-1">
                                        <label class="text-xs text-neutral-500 pl-1">{{ t('chat.group.remindersAdvance') }}</label>
                                        <el-input 
                                            v-model="reminders.value" 
                                            size="small" 
                                            :disabled="!isEditingReminders"
                                            :placeholder="t('chat.group.remindersAdvancePlaceholder')"
                                        />
                                    </div>
                                </div>
                            </section>

                            <!-- Chat Settings -->
                            <section>
                                <h4 class="text-[11px] font-bold text-neutral-400 uppercase tracking-widest mb-3 flex items-center gap-2 px-2">
                                    {{ t('chat.sessionSettings') }}
                                </h4>
                                <div class="bg-white/40 rounded-2xl overflow-hidden border border-neutral-100/50 backdrop-blur-md">
                                <!-- Pin Chat -->
                                <div class="flex items-center justify-between p-3.5 hover:bg-white/60 transition-colors border-b border-neutral-100/30">
                                    <div class="flex items-center gap-3">
                                        <div class="w-8 h-8 rounded-lg bg-orange-50 flex items-center justify-center">
                                            <el-icon class="text-orange-500"><StarFilled v-if="activeFriend.isTop" /><Star v-else /></el-icon>
                                        </div>
                                        <span class="text-sm text-neutral-700">{{ t('chat.topChat') }}</span>
                                    </div>
                                    <el-switch 
                                        v-model="activeFriend.isTop" 
                                        @change="handleToggleTop"
                                        inline-prompt
                                        :active-text="t('common.on')"
                                        :inactive-text="t('common.off')"
                                    />
                                </div>
                                <!-- Mute Notifications -->
                                <div class="flex items-center justify-between p-3.5 hover:bg-white/60 transition-colors border-b border-neutral-100/30">
                                    <div class="flex items-center gap-3">
                                        <div class="w-8 h-8 rounded-lg bg-purple-50 flex items-center justify-center">
                                            <el-icon class="text-purple-500"><BellFilled v-if="activeFriend.isMuted" /><Bell v-else /></el-icon>
                                        </div>
                                        <span class="text-sm text-neutral-700">{{ t('chat.mute') }}</span>
                                    </div>
                                    <el-switch 
                                        v-model="activeFriend.isMuted" 
                                        @change="handleToggleMute"
                                        inline-prompt
                                        :active-text="t('common.on')"
                                        :inactive-text="t('common.off')"
                                    />
                                </div>
                                <!-- Clear History -->
                                <div class="flex items-center justify-between p-3.5 hover:bg-white/60 transition-colors border-b border-neutral-100/30 group cursor-pointer" @click="handleClearHistory">
                                    <div class="flex items-center gap-3">
                                        <div class="w-8 h-8 rounded-lg bg-red-50 flex items-center justify-center group-hover:bg-red-100 transition-colors">
                                            <el-icon class="text-red-500"><Delete /></el-icon>
                                        </div>
                                        <span class="text-sm text-neutral-700 group-hover:text-red-600 transition-colors">{{ activeType === 'GROUP' ? t('chat.clearGroupHistory') : t('chat.clearHistory') }}</span>
                                    </div>
                                    <el-icon class="text-neutral-300 group-hover:text-red-400"><ArrowRight /></el-icon>
                                </div>
                                <!-- Quit/Dissolve Group (Only for GROUP) -->
                                <div v-if="activeType === 'GROUP' && !isTeamGroup" class="flex items-center justify-between p-3.5 hover:bg-white/60 transition-colors border-b border-neutral-100/30 group cursor-pointer" @click="activeFriend.creatorId === authStore.user?.uid ? handleDissolveGroup() : handleQuitGroup()">
                                    <div class="flex items-center gap-3">
                                        <div class="w-8 h-8 rounded-lg bg-red-50 flex items-center justify-center group-hover:bg-red-100 transition-colors">
                                            <el-icon class="text-red-500"><CircleCloseFilled /></el-icon>
                                        </div>
                                        <span class="text-sm text-neutral-700 group-hover:text-red-600 transition-colors">
                                            {{ activeFriend.creatorId === authStore.user?.uid ? t('chat.group.dissolve') : t('chat.group.quit') }}
                                        </span>
                                    </div>
                                    <el-icon class="text-neutral-300 group-hover:text-red-400"><ArrowRight /></el-icon>
                                </div>
                                <!-- Block User (Only for USER) -->
                                <div v-if="activeType === 'USER'" class="flex items-center justify-between p-3.5 hover:bg-white/60 transition-colors">
                                    <div class="flex items-center gap-3">
                                        <div class="w-8 h-8 rounded-lg bg-neutral-100 flex items-center justify-center">
                                            <el-icon class="text-neutral-500"><CircleCloseFilled v-if="activeFriend.isBlocked" /><User v-else /></el-icon>
                                        </div>
                                        <span class="text-sm text-neutral-700">{{ t('chat.blacklist') }}</span>
                                    </div>
                                    <el-switch 
                                        v-model="activeFriend.isBlocked" 
                                        @change="handleToggleBlacklist"
                                        inline-prompt
                                        :active-text="t('common.on')"
                                        :inactive-text="t('common.off')"
                                        active-color="#ff4949"
                                    />
                                </div>
                                </div>
                            </section>
                        </div>
                    </div>
                </transition>
            </template>
        </div>
    </div>

    <!-- Invite Friend Dialog -->
    <el-dialog
        v-model="showInviteDialog"
        :title="t('team.inviteMember')" 
        width="500px"
        append-to-body
        destroy-on-close
        class="rounded-2xl"
    >
        <div class="ui-dialog-stack">
        <FormPanel>
            <template #header>
                <div>
                    <h3 class="ui-dialog-title">{{ t('team.inviteMember') }}</h3>
                    <p class="ui-dialog-description">{{ activeFriend?.name || activeFriend?.nickname || t('chat.invite') }}</p>
                </div>
            </template>
        <el-tabs v-model="inviteTab" class="w-full">
            <el-tab-pane :label="t('team.friends')" name="friends">
                <div v-if="sortedFriendsToInvite.length === 0" class="py-8">
                    <EmptyState :title="t('common.noData')" :description="t('team.noFriends')" :icon="User" />
                </div>
                <div v-else class="max-h-96 overflow-y-auto custom-scrollbar space-y-2">
                    <div 
                        v-for="friend in sortedFriendsToInvite" 
                        :key="friend.uid"
                        class="chat-dialog-row"
                    >
                        <div class="flex items-center gap-3">
                            <el-avatar 
                                :size="32" 
                                :src="getAvatarUrl(friend.avatar)" 
                                class="flex-shrink-0" 
                                :class="getAvatarColorClass('USER', friend.roles)"
                            />
                            <div>
                                <div class="text-sm font-medium text-[var(--ui-text-muted)]">{{ getUserDisplayName(friend) }}</div>
                                <div class="text-xs text-[var(--ui-text-soft)]">{{ getUserDisplayUid(friend) }}</div>
                            </div>
                        </div>
                        <el-button 
                            size="small" 
                            :type="isGroupMember(friend.uid) ? 'info' : 'primary'" 
                            :plain="!isGroupMember(friend.uid)"
                            :disabled="isGroupMember(friend.uid)"
                            @click="handleInviteSingle(friend)"
                        >
                            {{ isGroupMember(friend.uid) ? t('chat.alreadyInGroup') : t('chat.invite') }}
                        </el-button>
                    </div>
                </div>
            </el-tab-pane>
            <el-tab-pane :label="t('team.search')" name="search">
                <div class="flex gap-2 mb-4">
                    <el-input 
                        v-model="searchQuery" 
                        :placeholder="t('team.searchPlaceholder')" 
                        @keyup.enter="handleSearch"
                        clearable
                    >
                        <template #prefix>
                            <el-icon><Search /></el-icon>
                        </template>
                    </el-input>
                    <el-button type="primary" :loading="inviteLoading" @click="handleSearch">{{ t('team.search') }}</el-button>
                </div>
                
                <div v-if="inviteLoading" class="text-center py-8">
                    {{ t('common.loading') }}
                </div>
                <div v-else-if="searchResults.length === 0 && searchQuery" class="py-8">
                    <EmptyState :title="t('common.noData')" :description="searchQuery" :icon="Search" />
                </div>
                <div v-else class="max-h-96 overflow-y-auto custom-scrollbar space-y-2">
                    <div 
                        v-for="user in searchResults" 
                        :key="user.uid"
                        class="chat-dialog-row"
                    >
                        <div class="flex items-center gap-3">
                            <el-avatar 
                                :size="32" 
                                :src="getAvatarUrl(user.avatar)" 
                                class="flex-shrink-0" 
                                :class="getAvatarColorClass('USER', user.roles)"
                            />
                            <div>
                                <div class="text-sm font-medium text-[var(--ui-text-muted)]">{{ getUserDisplayName(user) }}</div>
                                <div class="text-xs text-[var(--ui-text-soft)]">{{ getUserDisplayUid(user) }}</div>
                            </div>
                        </div>
                        <el-button 
                            size="small" 
                            :type="isGroupMember(user.uid) ? 'info' : 'primary'" 
                            :plain="!isGroupMember(user.uid)"
                            :disabled="isGroupMember(user.uid)"
                            @click="handleInviteSingle(user)"
                        >
                            {{ isGroupMember(user.uid) ? t('chat.alreadyInGroup') : t('chat.invite') }}
                        </el-button>
                    </div>
                </div>
            </el-tab-pane>
        </el-tabs>
        </FormPanel>
        </div>
    </el-dialog>

    <!-- Create Group Dialog -->
    <el-dialog
        v-model="showCreateGroupDialog"
        :title="t('chat.group.create')"
        width="500px"
        append-to-body
        destroy-on-close
        class="rounded-2xl"
    >
        <div class="ui-dialog-stack">
        <FormPanel>
            <template #header>
                <div>
                    <h3 class="ui-dialog-title">{{ t('chat.group.create') }}</h3>
                    <p class="ui-dialog-description">{{ t('chat.group.placeholder') }}</p>
                </div>
            </template>
        <el-tabs v-model="createGroupTab" class="w-full">
            <el-tab-pane :label="t('chat.group.fromTeam')" name="team">
                <div class="space-y-4 mt-2">
                    <p class="text-sm text-[var(--ui-text-soft)]">{{ t('chat.group.fromTeamDesc') }}</p>
                    <div v-if="myTeams.length === 0" class="py-8">
                        <EmptyState :title="t('common.noData')" :description="t('chat.group.noTeam')" :icon="UserFilled" />
                    </div>
                    <div v-else class="max-h-96 overflow-y-auto space-y-2 pr-2 custom-scrollbar">
                        <div 
                            v-for="team in myTeams.filter(t => t.captainId === authStore.user?.uid)" 
                            :key="team.id"
                            class="chat-dialog-card"
                        >
                            <div class="flex items-center gap-3">
                                <div class="w-10 h-10 rounded-lg bg-primary-50 flex items-center justify-center text-primary-500">
                                    <el-icon :size="20"><UserFilled /></el-icon>
                                </div>
                                <div>
                                    <div class="font-bold text-[var(--ui-text)]">{{ team.name }}</div>
                                    <div class="text-xs text-[var(--ui-text-soft)]">{{ t('chat.group.memberCount', { n: team.members?.length || 0 }) }}</div>
                                </div>
                            </div>
                            <el-button 
                                type="primary" 
                                size="small" 
                                plain
                                :disabled="(team.members?.length || 0) < 3"
                                @click="handleCreateGroup(team)"
                            >
                                {{ t('chat.createGroup') }}
                            </el-button>
                        </div>
                    </div>
                </div>
            </el-tab-pane>
            <el-tab-pane :label="t('chat.group.manualCreate')" name="manual">
                <div class="space-y-4 mt-2">
                    <div>
                        <div class="text-sm font-medium text-[var(--ui-text-muted)] mb-2">{{ t('chat.group.name') }}</div>
                        <el-input v-model="createGroupForm.name" :placeholder="t('chat.group.placeholder')" maxlength="20" show-word-limit />
                    </div>
                    
                    <div>
                        <div class="text-sm font-medium text-[var(--ui-text-muted)] mb-2">{{ t('chat.group.members') }} ({{ t('chat.group.minMembers') }})</div>
                        <div v-if="friendsForGroup.length === 0" class="py-8 rounded-lg bg-[var(--ui-surface-soft)]">
                            <EmptyState :title="t('common.noData')" :description="t('team.noFriends')" :icon="User" />
                        </div>
                        <div v-else class="max-h-60 overflow-y-auto custom-scrollbar border border-[var(--ui-border)] rounded-lg p-2 bg-[var(--ui-surface-soft)]">
                            <el-checkbox-group v-model="createGroupForm.selectedContacts">
                                <div 
                                    v-for="friend in friendsForGroup" 
                                    :key="friend.uid"
                                    class="chat-dialog-row"
                                >
                                    <el-checkbox :label="friend.uid" class="!mr-0">
                                        <span class="hidden">Check</span>
                                    </el-checkbox>
                                    <el-avatar 
                                        :size="32" 
                                        :src="getAvatarUrl(friend.avatar)" 
                                        class="flex-shrink-0" 
                                        :class="getAvatarColorClass('USER', friend.roles)"
                                    />
                                    <span class="text-sm text-[var(--ui-text-muted)] truncate">{{ getUserDisplayName(friend) }}</span>
                                </div>
                            </el-checkbox-group>
                        </div>
                        <div class="text-xs text-[var(--ui-text-soft)] mt-1 text-right">
                            {{ t('chat.group.selectedCount', { n: createGroupForm.selectedContacts.length }) }}
                        </div>
                    </div>
                    
                    <div class="flex justify-end pt-2">
                        <el-button @click="showCreateGroupDialog = false">{{ t('common.cancel') }}</el-button>
                        <el-button 
                            type="primary" 
                            :disabled="!createGroupForm.name.trim() || createGroupForm.selectedContacts.length < 2"
                            @click="handleManualCreateGroup"
                        >
                            {{ t('chat.group.create') }}
                        </el-button>
                    </div>
                </div>
            </el-tab-pane>
        </el-tabs>
        </FormPanel>
        </div>
    </el-dialog>

    <!-- Right Click Context Menu -->
    <div 
        v-if="contextMenu.show" 
        class="chat-context-menu"
        :style="{ left: contextMenu.x + 'px', top: contextMenu.y + 'px' }"
        v-click-outside="closeContextMenu"
    >
        <div class="chat-context-menu__item" @click="copyMessage(contextMenu.message.content)">
            <el-icon><DocumentCopy /></el-icon> {{ t('chat.copy') }}
        </div>
        <div class="chat-context-menu__item" @click="setReply(contextMenu.message)">
            <el-icon><Back /></el-icon> {{ t('chat.reply') }}
        </div>
        <div 
            v-if="contextMenu.message.sender.uid === authStore.user?.uid" 
            class="chat-context-menu__item chat-context-menu__item--danger"
            @click="recallMsg(contextMenu.message)"
        >
            <el-icon><RefreshLeft /></el-icon> {{ t('chat.recall') }}
        </div>
    </div>

    <UserCardDialog
        v-model="showUserCard"
        :user-id="selectedUserId"
    />
</template>

<style scoped>
.chat-search-input :deep(.el-input__wrapper) {
    border-radius: 16px;
    background: var(--ui-surface-soft);
    box-shadow: 0 0 0 1px var(--ui-border);
    transition: box-shadow 0.2s ease, background-color 0.2s ease;
}

.chat-search-input :deep(.el-input__wrapper.is-focus) {
    background: var(--ui-surface-strong);
    box-shadow: 0 0 0 1px var(--ui-primary), 0 0 0 4px rgb(var(--ui-primary-rgb) / 0.14);
}

.chat-input :deep(.el-textarea__inner) {
    min-height: 76px !important;
    border-radius: 18px;
    padding: 12px 14px;
    background-color: var(--ui-surface-soft);
    border: 1px solid var(--ui-border);
    color: var(--ui-text);
    box-shadow: none;
    transition: background-color 0.2s ease, border-color 0.2s ease, box-shadow 0.2s ease;
}

.chat-input :deep(.el-textarea__inner:focus) {
    background-color: var(--ui-surface-strong);
    border-color: var(--ui-primary);
    box-shadow: 0 0 0 4px rgb(var(--ui-primary-rgb) / 0.14);
}

.assistant-composer {
    position: relative;
    border: 1px solid color-mix(in srgb, var(--ui-primary) 14%, var(--ui-border));
    border-radius: 28px;
    background:
        radial-gradient(circle at top left, rgb(var(--ui-primary-rgb) / 0.1) 0%, transparent 34%),
        color-mix(in srgb, var(--ui-surface-strong) 96%, transparent);
    box-shadow: var(--ui-shadow-md);
    overflow: visible;
}

.assistant-toolbar {
    position: relative;
    z-index: 4;
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 10px 12px;
    padding: 12px 16px;
    border-bottom: 1px solid color-mix(in srgb, var(--ui-primary) 12%, var(--ui-border));
    overflow: visible;
    scrollbar-width: none;
}

.assistant-toolbar::-webkit-scrollbar {
    display: none;
}

.assistant-toolbar__mode,
.assistant-toolbar__prompt,
.assistant-toolbar__mode-option {
    flex: 0 0 auto;
    transition: border-color 180ms ease, transform 180ms ease, box-shadow 180ms ease;
}

.assistant-toolbar__mode:hover,
.assistant-toolbar__prompt:hover,
.assistant-toolbar__mode-option:hover {
    transform: translateY(-1px);
    border-color: color-mix(in srgb, var(--ui-primary) 26%, var(--ui-border));
    box-shadow: var(--ui-shadow-sm);
}

.assistant-toolbar__mode-picker {
    position: relative;
    flex: 0 0 auto;
}

.assistant-toolbar__mode {
    display: inline-flex;
    align-items: center;
    gap: 12px;
    border: 1px solid var(--ui-border);
    border-radius: 18px;
    padding: 10px 12px 10px 14px;
    background: color-mix(in srgb, var(--ui-primary) 10%, var(--ui-mix-base));
    position: relative;
    z-index: 2;
}

.assistant-toolbar__mode-label {
    color: var(--ui-primary-strong);
    font-size: 0.9rem;
    font-weight: 700;
    white-space: nowrap;
}

.assistant-toolbar__mode-arrows {
    display: inline-flex;
    flex-direction: column;
    align-items: center;
    gap: 1px;
    color: var(--ui-text-soft);
}

.assistant-toolbar__mode--open {
    box-shadow: 0 12px 24px rgba(15, 23, 42, 0.1);
}

.assistant-toolbar__mode-options {
    position: absolute;
    inset: 0;
    left: 0;
    z-index: 20;
    display: block;
    min-width: 100%;
}

.assistant-toolbar__mode-option {
    position: absolute;
    left: 0;
    width: 100%;
    display: flex;
    min-height: 42px;
    align-items: center;
    justify-content: center;
    border: 1px solid color-mix(in srgb, var(--ui-primary) 14%, var(--ui-border));
    border-radius: 14px;
    background: var(--ui-surface-strong);
    color: var(--ui-text-muted);
    font-size: 0.86rem;
    font-weight: 600;
    white-space: nowrap;
    box-shadow: 0 14px 28px rgba(15, 23, 42, 0.1);
}

.assistant-toolbar__mode-option--top {
    top: -50px;
}

.assistant-toolbar__mode-option--bottom {
    top: 50px;
}

.assistant-toolbar__mode-option--disabled,
.assistant-toolbar__mode-option--disabled:hover {
    color: var(--ui-text-soft);
    opacity: 0.48;
    transform: none;
    box-shadow: none;
    border-color: transparent;
    cursor: not-allowed;
}

.assistant-toolbar__prompts {
    display: inline-flex;
    flex: 1 1 260px;
    align-items: center;
    gap: 6px;
    min-width: 0;
    overflow-x: auto;
    padding: 6px;
    border: 1px solid var(--ui-border);
    border-radius: 20px;
    background: color-mix(in srgb, var(--ui-surface-strong) 95%, transparent);
    scrollbar-width: none;
}

.assistant-toolbar__prompts::-webkit-scrollbar {
    display: none;
}

.assistant-toolbar__prompt {
    flex: 1 1 0;
    min-width: 0;
    border: 1px solid transparent;
    border-radius: 14px;
    padding: 10px 14px;
    background: transparent;
    color: var(--ui-text-muted);
    font-size: 0.86rem;
    font-weight: 600;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}

.assistant-toolbar__prompt:hover {
    background: color-mix(in srgb, var(--ui-primary) 8%, var(--ui-mix-base));
}

.assistant-toolbar__status {
    flex: 0 0 auto;
    border-radius: 999px;
    border-width: 1px;
    padding: 8px 12px;
    font-size: 0.76rem;
    font-weight: 600;
    white-space: nowrap;
}

.assistant-composer__input {
    padding: 18px 20px 20px;
}

.custom-scrollbar::-webkit-scrollbar {
    width: 6px;
}

.custom-scrollbar::-webkit-scrollbar-thumb {
    background: rgba(148, 163, 184, 0.38);
    border-radius: 3px;
}

.custom-scrollbar::-webkit-scrollbar-track {
    background: transparent;
}

.chat-dialog-row {
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 12px;
    padding: 8px;
    border-radius: 12px;
    transition: background-color 0.2s ease, border-color 0.2s ease;
}

.chat-dialog-row:hover {
    background: var(--ui-surface-soft);
}

.chat-dialog-card {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    padding: 16px;
    border-radius: 16px;
    border: 1px solid var(--ui-border);
    background: var(--ui-surface-soft);
    transition: background-color 0.2s ease, border-color 0.2s ease, transform 0.2s ease;
}

.chat-dialog-card:hover {
    background: var(--ui-surface-strong);
    border-color: var(--ui-border-strong);
    transform: translateY(-1px);
}

.chat-context-menu {
    position: fixed;
    z-index: 9999;
    min-width: 140px;
    padding: 6px;
    border-radius: 16px;
    border: 1px solid var(--ui-border);
    background: color-mix(in srgb, var(--ui-surface-strong) 96%, transparent);
    box-shadow: var(--ui-shadow-md);
    backdrop-filter: blur(18px);
}

.chat-context-menu__item {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 9px 10px;
    border-radius: 10px;
    cursor: pointer;
    color: var(--ui-text-muted);
    font-size: 13px;
    transition: background-color 0.2s ease, color 0.2s ease;
}

.chat-context-menu__item:hover {
    background: var(--ui-surface-soft);
    color: var(--ui-text);
}

.chat-context-menu__item--danger {
    margin-top: 4px;
    border-top: 1px solid var(--ui-border);
    border-top-left-radius: 0;
    border-top-right-radius: 0;
    color: #dc2626;
}

.chat-context-menu__item--danger:hover {
    background: rgba(239, 68, 68, 0.08);
    color: #b91c1c;
}

/* Message highlight effect */
.bg-primary-100 {
    background-color: var(--ui-primary-soft);
    transform: scale(1.02);
}

@media (max-width: 960px) {
    .assistant-toolbar__status {
        margin-left: 0;
    }
}

@media (max-width: 640px) {
    .assistant-composer__input,
    .assistant-toolbar {
        padding: 16px;
    }
}
</style>

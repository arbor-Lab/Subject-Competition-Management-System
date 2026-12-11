<template>
  <PageShell :title="t('friend.pageTitle')" :subtitle="t('friend.pageSubtitle')" max-width="1180px">
    <template #eyebrow>{{ t('common.scms') }}</template>
    <el-tabs v-model="activeTab" class="ui-tabs rounded-[24px] border border-[var(--ui-border)] bg-[var(--ui-surface)] p-6 shadow-[var(--ui-shadow-sm)] backdrop-blur-md">
      <!-- 好友列表 -->
      <el-tab-pane :label="t('friend.listTab')" name="list">
        <div class="mb-6 flex flex-col sm:flex-row gap-4">
          <el-input
            v-model="searchQuery"
            :placeholder="t('friend.searchMyFriends')"
            prefix-icon="Search"
            clearable
            class="sm:max-w-xs"
          />
        </div>

        <div v-if="loading" class="flex justify-center py-12 h-32" v-loading="true">
        </div>

        <EmptyState
          v-else-if="filteredFriends.length === 0"
          :title="searchQuery ? t('friend.noMatchedFriends') : t('friend.noFriends')"
          :description="t('friend.noFriendsDesc')"
          :icon="User"
        >
          <template #action>
            <el-button v-if="!searchQuery" type="primary" class="mt-2" @click="activeTab = 'search'">
              {{ t('friend.findFriends') }}
            </el-button>
          </template>
        </EmptyState>

        <div v-else class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          <div
            v-for="friend in filteredFriends"
            :key="friend.uid"
            class="ui-list-card flex items-center p-4 group"
          >
            <el-avatar
              :size="56"
              :src="getAvatarUrl(friend.avatar)"
              class="mr-4 border-2 border-primary-50"
              :class="getRoleColorClass(friend.roles?.[0])"
            shape="circle"
            />
            <div class="flex-grow min-w-0">
              <h3 class="truncate font-semibold text-[var(--ui-text)]">{{ getUserDisplayName(friend) }}</h3>
              <p class="truncate text-xs text-[var(--ui-text-soft)]">{{ friend.email }}</p>
              <div class="mt-1 flex gap-1">
                <el-tag
                  v-for="role in friend.roles"
                  :key="role"
                  size="small"
                  :type="getRoleTagType(role)"
                  effect="light"
                  class="!rounded-full"
                >
                  {{ getRoleName(role) }}
                </el-tag>
              </div>
            </div>
            <div class="flex flex-col gap-2 opacity-0 group-hover:opacity-100 transition-opacity">
              <el-button size="small" type="primary" plain @click="viewProfile(friend.uid)">{{ t('common.view') }}</el-button>
              <el-button size="small" type="primary" @click="startChat(friend.uid)">{{ t('friend.chat') }}</el-button>
            </div>
          </div>
        </div>
      </el-tab-pane>

      <!-- 好友申请 -->
      <el-tab-pane name="requests">
        <template #label>
          <div class="flex items-center">
            <span>{{ t('friend.requestsTab') }}</span>
            <el-badge v-if="pendingRequests.length > 0" :value="pendingRequests.length" class="ml-2" />
          </div>
        </template>

        <div v-if="loadingRequests" class="flex justify-center py-12 h-32" v-loading="true">
        </div>

        <EmptyState
          v-else-if="pendingRequests.length === 0"
          :title="t('friend.noPendingRequests')"
          :description="t('friend.noPendingRequestsDesc')"
          :icon="Notification"
        />

        <div v-else class="space-y-4">
          <div
            v-for="request in pendingRequests"
            :key="request.id"
            class="ui-list-card flex items-center justify-between p-4"
          >
            <div class="flex items-center">
              <el-avatar
                :size="48"
                :src="getAvatarUrl(request.requester.avatar)"
                class="mr-4"
                :class="getRoleColorClass(request.requester.roles?.[0])"
              shape="circle"
              />
              <div>
                <h3 class="font-semibold text-[var(--ui-text)]">{{ getUserDisplayName(request.requester) }}</h3>
                <p v-if="request.message" class="my-1 rounded-lg border border-[var(--ui-border)] bg-[var(--ui-surface-soft)] px-2 py-1 text-sm text-[var(--ui-text-muted)]">
                  {{ request.message }}
                </p>
                <p class="text-xs text-[var(--ui-text-soft)]">
                  {{ t('friend.requestTime') }}: {{ formatDate(request.createTime) }}
                </p>
              </div>
            </div>
            <div class="flex gap-2">
              <el-button type="success" size="small" @click="handleRequest(request.id, true)">{{ t('friend.accept') }}</el-button>
              <el-button type="danger" size="small" plain @click="handleRequest(request.id, false)">{{ t('friend.reject') }}</el-button>
            </div>
          </div>
        </div>
      </el-tab-pane>

      <!-- 寻找好友 -->
      <el-tab-pane :label="t('friend.searchTab')" name="search">
        <div class="mb-8 flex gap-4">
          <el-input
            v-model="userSearchQuery"
            :placeholder="t('friend.searchUsersPlaceholder')"
            prefix-icon="Search"
            clearable
            @clear="resetSearchState"
            @keyup.enter="searchUsers"
          >
            <template #append>
              <el-button @click="searchUsers">{{ t('common.search') }}</el-button>
            </template>
          </el-input>
        </div>

        <div v-if="searching || loadingRecommendations" class="flex justify-center py-12 h-32" v-loading="true">
        </div>

        <EmptyState
          v-else-if="showRecommendations && recommendedFriends.length === 0"
          :title="t('friend.noRecommendations')"
          :description="t('friend.recommendationDesc')"
          :icon="User"
        />

        <EmptyState
          v-else-if="searchResults.length === 0 && !showRecommendations"
          :title="hasSearched ? t('friend.noUsersFound') : t('friend.startSearch')"
          :description="t('friend.searchUsersDesc')"
          :icon="Search"
        />

        <div v-else-if="showRecommendations" class="space-y-4">
          <div class="flex items-center justify-between gap-4">
            <div>
              <h3 class="text-base font-semibold text-[var(--ui-text)]">{{ t('friend.recommendations') }}</h3>
              <p class="mt-1 text-sm text-[var(--ui-text-soft)]">{{ t('friend.recommendationDesc') }}</p>
            </div>
            <el-button text type="primary" @click="fetchRecommendations">{{ t('common.refresh') }}</el-button>
          </div>

          <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            <div
              v-for="user in recommendedFriends"
              :key="user.uid"
              class="ui-list-card flex items-start p-4"
            >
              <el-avatar
                :size="56"
                :src="getAvatarUrl(user.avatar)"
                class="mr-4 border-2 border-primary-50"
                :class="getRoleColorClass(user.roles?.[0])"
              shape="circle"
              />
              <div class="min-w-0 flex-grow">
                <div class="flex items-start justify-between gap-3">
                  <div class="min-w-0">
                    <h3 class="truncate font-semibold text-[var(--ui-text)]">{{ getUserDisplayName(user) }}</h3>
                    <p class="truncate text-xs text-[var(--ui-text-soft)]">{{ user.email }}</p>
                  </div>
                  <span class="rounded-full bg-primary-50 px-2 py-1 text-[11px] font-semibold text-primary-700">
                    {{ t('friend.matchScore', { score: Math.round(user.matchScore || 0) }) }}
                  </span>
                </div>
                <div class="mt-1">
                  <el-tag size="small" :type="getRoleTagType(user.roles?.[0])" effect="light" class="!rounded-full">
                    {{ getRoleName(user.roles?.[0]) }}
                  </el-tag>
                </div>
                <p v-if="user.matchReason" class="mt-3 text-xs leading-5 text-[var(--ui-text-soft)] line-clamp-3">
                  {{ user.matchReason }}
                </p>
                <div class="mt-4 flex items-center gap-2">
                  <el-button size="small" type="primary" plain @click="viewProfile(user.uid)">{{ t('common.view') }}</el-button>
                  <el-button
                    v-if="user.uid !== currentUserUid"
                    size="small"
                    :type="getFriendBtnType(user)"
                    :disabled="isBtnDisabled(user)"
                    @click="onFriendAction(user)"
                  >
                    {{ getFriendBtnText(user) }}
                  </el-button>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div v-else class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          <div
            v-for="user in searchResults"
            :key="user.uid"
            class="ui-list-card flex items-center p-4"
          >
            <el-avatar
              :size="56"
              :src="getAvatarUrl(user.avatar)"
              class="mr-4 border-2 border-primary-50"
              :class="getRoleColorClass(user.roles?.[0])"
            shape="circle"
            />
            <div class="flex-grow min-w-0">
              <h3 class="truncate font-semibold text-[var(--ui-text)]">{{ getUserDisplayName(user) }}</h3>
              <p class="truncate text-xs text-[var(--ui-text-soft)]">{{ user.email }}</p>
              <div class="mt-1">
                 <el-tag size="small" :type="getRoleTagType(user.roles?.[0])" effect="light" class="!rounded-full">
                  {{ getRoleName(user.roles?.[0]) }}
                </el-tag>
              </div>
            </div>
            <div>
              <el-button 
                v-if="user.uid !== currentUserUid"
                size="small" 
                :type="getFriendBtnType(user)"
                :disabled="isBtnDisabled(user)"
                @click="onFriendAction(user)"
              >
                {{ getFriendBtnText(user) }}
              </el-button>
            </div>
          </div>
        </div>
      </el-tab-pane>
    </el-tabs>
  </PageShell>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { 
  User, 
  Notification, 
  Search 
} from '@element-plus/icons-vue'
import { 
  getFriends, 
  getPendingRequests, 
  respondToRequest,
  sendFriendRequest,
  getRecommendedFriends
} from '@/api/friend'
import { searchUsersToInvite as searchUsersApi } from '@/api/team'
import { useAuthStore } from '@/stores/auth'
import { getAvatarUrl, getUserDisplayName } from '@/utils/user'
import dayjs from 'dayjs'
import PageShell from '@/components/ui/PageShell.vue'
import EmptyState from '@/components/ui/EmptyState.vue'

const router = useRouter()
const authStore = useAuthStore()
const { t } = useI18n()
const currentUserUid = computed(() => authStore.user?.uid)

const activeTab = ref('list')
const loading = ref(false)
const friends = ref([])
const searchQuery = ref('')

const loadingRequests = ref(false)
const pendingRequests = ref([])

const searching = ref(false)
const hasSearched = ref(false)
const userSearchQuery = ref('')
const searchResults = ref([])
const loadingRecommendations = ref(false)
const recommendedFriends = ref([])

const showRecommendations = computed(() => !hasSearched.value && !userSearchQuery.value.trim())

// 获取好友列表
const fetchFriends = async () => {
  loading.value = true
  try {
    const res = await getFriends()
    friends.value = res
  } catch (error) {
    ElMessage.error(t('friend.fetchFriendsFailed'))
  } finally {
    loading.value = false
  }
}

// 获取待处理申请
const fetchRequests = async () => {
  loadingRequests.value = true
  try {
    const res = await getPendingRequests()
    pendingRequests.value = res
  } catch (error) {
    ElMessage.error(t('friend.fetchRequestsFailed'))
  } finally {
    loadingRequests.value = false
  }
}

// 搜索用户
const searchUsers = async () => {
  if (!userSearchQuery.value.trim()) {
    resetSearchState()
    return
  }
  searching.value = true
  hasSearched.value = true
  try {
    const res = await searchUsersApi(userSearchQuery.value)
    searchResults.value = res
  } catch (error) {
    ElMessage.error(t('friend.searchFailed'))
  } finally {
    searching.value = false
  }
}

const fetchRecommendations = async () => {
  loadingRecommendations.value = true
  try {
    const res = await getRecommendedFriends()
    recommendedFriends.value = res || []
  } catch (error) {
    ElMessage.error(t('friend.fetchRecommendationsFailed'))
  } finally {
    loadingRecommendations.value = false
  }
}

const resetSearchState = () => {
  hasSearched.value = false
  searchResults.value = []
  userSearchQuery.value = ''
}

// 处理好友请求
const handleRequest = async (requestId, accept) => {
  try {
    await respondToRequest(requestId, accept)
    ElMessage.success(accept ? t('friend.requestAccepted') : t('friend.requestRejected'))
    fetchRequests()
    if (accept) fetchFriends()
  } catch (error) {
    ElMessage.error(t('common.status.failed'))
  }
}

// 发送申请
const onFriendAction = async (user) => {
  if (user.friendshipStatus === 'NONE' || !user.friendshipStatus) {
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
      
      await sendFriendRequest(user.uid, message)
      ElMessage.success(t('friend.requestSent'))
      user.friendshipStatus = 'SENT'
    } catch (error) {
      if (error === 'cancel') return
      ElMessage.error(error.response?.data?.message || t('friend.sendFailed'))
    }
  } else if (user.friendshipStatus === 'ACCEPTED') {
    startChat(user.uid)
  }
}

// 过滤好友列表
const filteredFriends = computed(() => {
  if (!searchQuery.value) return friends.value
  const q = searchQuery.value.toLowerCase()
  return friends.value.filter(f => 
    (getUserDisplayName(f) && getUserDisplayName(f).toLowerCase().includes(q)) || 
    f.uid.toLowerCase().includes(q) ||
    (f.email && f.email.toLowerCase().includes(q))
  )
})

// 辅助方法
const getRoleColorClass = (role) => {
  const map = {
    'ROLE_STUDENT': 'border-blue-500',
    'ROLE_TEACHER': 'border-indigo-500',
    'ROLE_ADMIN': 'border-purple-500',
    'ROLE_EXPERT': 'border-emerald-500'
  }
  return map[role] || 'border-slate-400'
}
const getRoleTagType = (role) => {
  const map = {
    'ROLE_STUDENT': 'primary',
    'ROLE_TEACHER': 'info',
    'ROLE_ADMIN': 'danger',
    'ROLE_EXPERT': 'success'
  }
  return map[role] || 'info'
}
const getRoleName = (role) => {
  return t(`roles.${role.replace('ROLE_', '').toLowerCase()}`) || role
}
const formatDate = (date) => dayjs(date).format('YYYY-MM-DD HH:mm')

const viewProfile = (uid) => {
  router.push(`/user/profile/${uid}`)
}

const startChat = (uid) => {
  router.push({ name: 'chat', query: { targetId: uid } })
}

const getFriendBtnText = (user) => {
  if (user.friendshipStatus === 'ACCEPTED') return t('friend.chat')
  if (user.friendshipStatus === 'SENT' || user.friendshipStatus === 'PENDING') return t('friend.pending')
  return t('friend.add')
}

const getFriendBtnType = (user) => {
  if (user.friendshipStatus === 'ACCEPTED') return 'primary'
  if (user.friendshipStatus === 'SENT' || user.friendshipStatus === 'PENDING') return 'info'
  return 'success'
}

const isBtnDisabled = (user) => {
  return user.friendshipStatus === 'SENT' || user.friendshipStatus === 'PENDING'
}

onMounted(() => {
  fetchFriends()
  fetchRequests()
  fetchRecommendations()
})
</script>

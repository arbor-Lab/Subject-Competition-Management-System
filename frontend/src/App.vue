<script setup lang="ts">
import { RouterView, useRouter, useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notification'
import { computed, ref, onMounted, onErrorCaptured, watch, onUnmounted } from 'vue'
import { useI18n } from 'vue-i18n'
import en from 'element-plus/dist/locale/en.mjs'
import zhCn from 'element-plus/dist/locale/zh-cn.mjs'
import { 
  ArrowDown, 
  Bell, 
  Trophy, 
  Suitcase, 
  DataAnalysis, 
  User, 
  Search,
  Menu,
  Expand,
  Fold,
  Connection,
  Avatar,
  Document,
  ScaleToOriginal,
  CircleCheck,
  MagicStick,
  Message,
  Setting,
  Delete as DeleteIcon,
  Sunny,
  Moon,
  Close,
  MoreFilled,
  Plus
} from '@element-plus/icons-vue'
import { getNotifications, markAsRead, markAllAsRead, deleteNotification, deleteNotifications, type Notification } from '@/api/notification'
import { getChatUnreadCount } from '@/api/chat'
import { ElDrawer, ElMessage } from 'element-plus'
import 'element-plus/es/components/drawer/style/css'
import { getRoleColorClass, getAvatarUrl, getUserDisplayName } from '@/utils/user'
import AiAssistantPanel from '@/components/AiAssistantPanel.vue'
import { usePageHeader } from '@/composables/usePageHeader'
import { useAiAssistantFloating } from '@/composables/useAiAssistantFloating'
import { getWorkById } from '@/api/work'

console.log('App.vue initializing...')

const authStore = useAuthStore()
const notificationStore = useNotificationStore()
const router = useRouter()
const route = useRoute()
const { t, locale } = useI18n()
const { pageHeader } = usePageHeader()
const { aiAssistantFloatingEnabled, setAiAssistantFloatingEnabled } = useAiAssistantFloating()
const SIDEBAR_COLLAPSED_KEY = 'scms.sidebar.collapsed'
const elementPlusLocale = computed(() => locale.value === 'zh' ? zhCn : en)

// Theme toggle
const isDarkMode = ref(false)
onMounted(() => {
  if (localStorage.theme === 'dark' || (!('theme' in localStorage) && window.matchMedia('(prefers-color-scheme: dark)').matches)) {
    isDarkMode.value = true
    document.documentElement.classList.add('dark')
  } else {
    isDarkMode.value = false
    document.documentElement.classList.remove('dark')
  }
})

const toggleTheme = () => {
  isDarkMode.value = !isDarkMode.value
  if (isDarkMode.value) {
    document.documentElement.classList.add('dark')
    localStorage.theme = 'dark'
  } else {
    document.documentElement.classList.remove('dark')
    localStorage.theme = 'light'
  }
}

// Notification Logic
const activeTab = ref('ALL')
const notifications = ref<Notification[]>([])
const chatUnreadCount = ref(0)
const notificationPollTimer = ref<number | null>(null)
const unreadCount = computed(() => notifications.value.filter(n => !n.read).length)
const teamApplicationUnreadCount = computed(() =>
    notifications.value.filter(n => !n.read && n.type === 'TEAM_APPLICATION').length
)
const filteredNotifications = computed(() => {
    if (activeTab.value === 'ALL') return notifications.value
    if (activeTab.value === 'UNREAD') return notifications.value.filter(n => !n.read)
    if (activeTab.value === 'SYSTEM') return notifications.value.filter(n => n.type === 'SYSTEM')
    if (activeTab.value === 'TEAM') return notifications.value.filter(n => n.type === 'TEAM' || n.type === 'TEAM_APPLICATION' || n.type === 'TEAM_INVITATION')
    if (activeTab.value === 'COMPETITION') return notifications.value.filter(n => typeof n.type === 'string' && n.type.startsWith('COMPETITION'))
    if (activeTab.value === 'MESSAGE') return notifications.value.filter(n => {
        if (typeof n.type !== 'string') return false
        return n.type.includes('MESSAGE') || n.type.includes('CHAT')
    })
    return notifications.value
})

// Use a ref to track login state that updates reactively
const isLoggedIn = computed(() => {
    return !!authStore.user
})

const showAiAssistantPanel = computed(() => {
    return isLoggedIn.value && route.path !== '/chat' && aiAssistantFloatingEnabled.value
})

watch(
  () => authStore.user?.preferences?.showAiAssistantFloating,
  (value) => {
    if (typeof value === 'boolean') {
      setAiAssistantFloatingEnabled(value)
    }
  },
  { immediate: true }
)

const stopNotificationPolling = () => {
    if (notificationPollTimer.value !== null) {
        window.clearInterval(notificationPollTimer.value)
        notificationPollTimer.value = null
    }
}

const startNotificationPolling = () => {
    stopNotificationPolling()
    if (!isLoggedIn.value) return
    notificationPollTimer.value = window.setInterval(fetchNotifications, 60000)
}

// Watch for login state changes
watch(isLoggedIn, (newVal) => {
    console.log('App.vue: isLoggedIn changed to', newVal, authStore.user)
    if (newVal) {
        fetchNotifications()
        notificationStore.connect()
        startNotificationPolling()
    } else {
        notificationStore.disconnect()
        stopNotificationPolling()
    }
})

const handleNewNotification = (event: any) => {
    const newNotif = event.detail
    // Avoid duplicates
    if (!notifications.value.some(n => n.id === newNotif.id)) {
        notifications.value.unshift(newNotif)
    }
}

const handleNewChatMessage = (event: any) => {
    // If we receive a message, increment global count
    // The only exception is if we are on /chat AND the message is from the currently active contact
    // (which ChatView will handle by marking as read immediately).
    // However, since App.vue doesn't know who is active in ChatView, 
    // we can listen for a 'chat-read' event or just re-fetch the count.
    // For performance, we'll just increment here, and rely on 'chat-read' event 
    // from ChatView to sync the exact count when messages are read.
    chatUnreadCount.value++
}

const handleNotificationEventClick = (event: any) => {
    handleNotificationClick(event.detail)
}

onMounted(async () => {
    if (isLoggedIn.value) {
        // Sync profile on mount if logged in
        try {
            await authStore.fetchProfile()
        } catch (error) {
            console.error('Failed to sync profile:', error)
        }
        fetchNotifications()
        fetchChatUnreadCount()
        notificationStore.connect()
        startNotificationPolling()
    }
    window.addEventListener('new-notification', handleNewNotification)
    window.addEventListener('notification-click', handleNotificationEventClick)
    window.addEventListener('new-chat-message', handleNewChatMessage)
    window.addEventListener('chat-read', fetchChatUnreadCount)
})

onUnmounted(() => {
    notificationStore.disconnect()
    stopNotificationPolling()
    window.removeEventListener('new-notification', handleNewNotification)
    window.removeEventListener('notification-click', handleNotificationEventClick)
    window.removeEventListener('new-chat-message', handleNewChatMessage)
    window.removeEventListener('chat-read', fetchChatUnreadCount)
})

const readSidebarCollapsed = () => {
  if (typeof window === 'undefined') return false
  return window.localStorage.getItem(SIDEBAR_COLLAPSED_KEY) === 'true'
}

const isSidebarCollapsed = ref(readSidebarCollapsed())

const navigationItems = computed(() => [
  { name: t('nav.competitions'), path: '/', icon: Trophy, roles: [] },
  { name: t('nav.recruitments'), path: '/recruitments', icon: Suitcase, roles: [] },
  { name: t('nav.teamManage'), path: '/team/manage', icon: Connection, roles: [] },
  { name: t('nav.chat'), path: '/chat', icon: Message, roles: [] },
  { name: t('nav.friends'), path: '/user/friends', icon: Avatar, roles: ['ROLE_STUDENT', 'ROLE_TEACHER', 'ROLE_EXPERT'] },
  { name: t('nav.dashboard'), path: '/dashboard', icon: DataAnalysis, roles: ['ROLE_ADMIN', 'ROLE_DEPT_ADMIN'] },
  { name: t('nav.userManagement'), path: '/admin/users', icon: User, roles: ['ROLE_ADMIN', 'ROLE_DEPT_ADMIN'] },
  { name: t('nav.appealManagement'), path: '/admin/appeals', icon: Document, roles: ['ROLE_ADMIN', 'ROLE_DEPT_ADMIN'] },
  { name: t('nav.arbitrationManagement'), path: '/teacher/arbitration', icon: ScaleToOriginal, roles: ['ROLE_TEACHER', 'ROLE_EXPERT'] },
  { name: t('nav.expertReviewCenter'), path: '/expert/review', icon: CircleCheck, roles: ['ROLE_TEACHER', 'ROLE_EXPERT'] },
  { name: t('nav.expertTagManagement'), path: '/admin/expert-tags', icon: Menu, roles: ['ROLE_ADMIN'] },
  { name: t('nav.profile'), path: '/profile', icon: User, roles: ['ROLE_STUDENT', 'ROLE_TEACHER', 'ROLE_DEPT_ADMIN', 'ROLE_EXPERT'] },
])

const filteredNavItems = computed(() => {
  return navigationItems.value.filter(item => {
    if (item.roles.length === 0) return true
    return authStore.user?.roles?.some((role: string) => item.roles.includes(role))
  })
})

// Global header search
const globalSearchQuery = ref('')

watch(
  () => [route.path, route.query.q],
  ([path, q]) => {
    if (path === '/') {
      globalSearchQuery.value = typeof q === 'string' ? q : ''
    }
  },
  { immediate: true }
)

const handleGlobalSearch = () => {
  const trimmed = globalSearchQuery.value.trim()
  router.push({
    path: '/',
    query: trimmed ? { q: trimmed } : {}
  })
}

const clearGlobalSearch = () => {
  globalSearchQuery.value = ''
  if (route.path === '/' && route.query.q) {
    router.push({ path: '/', query: {} })
  }
}

// Mobile bottom navigation + full role drawer
const mobileDrawerVisible = ref(false)

const hasOverflowNav = computed(() => filteredNavItems.value.length > 5)

const mobileBottomNavItems = computed(() =>
  hasOverflowNav.value ? filteredNavItems.value.slice(0, 4) : filteredNavItems.value
)

const isDrawerRouteActive = computed(() => {
  if (!hasOverflowNav.value) return false
  const visiblePaths = new Set(mobileBottomNavItems.value.map(item => item.path))
  return filteredNavItems.value.some(item => !visiblePaths.has(item.path) && item.path === route.path)
})

const navigateFromMobileDrawer = (path: string) => {
  mobileDrawerVisible.value = false
  if (route.path !== path) {
    router.push(path)
  }
}

watch(
  () => route.fullPath,
  () => {
    mobileDrawerVisible.value = false
  }
)

const hasProfileAccess = computed(() => {
    const roles = authStore.user?.roles || []
    return roles.includes('ROLE_STUDENT') || roles.includes('ROLE_TEACHER') || roles.includes('ROLE_EXPERT')
})

const canCreateCompetition = computed(() => {
    const roles = authStore.user?.roles || []
    return roles.includes('ROLE_ADMIN') || roles.includes('ROLE_DEPT_ADMIN')
})

const roleColorClass = computed(() => {
  return getRoleColorClass(authStore.user?.roles)
})

const currentRouteName = computed(() => {
    const matched = navigationItems.value.find(item => item.path === route.path)
    if (matched) return matched.name
    
    if (route.meta && route.meta.title) {
        return t(route.meta.title as string)
    }
    
    return route.name || t('common.scms')
})

const currentPageTitle = computed(() => pageHeader.title || String(currentRouteName.value))

watch(currentPageTitle, (newName) => {
    document.title = `${String(newName)} - ${t('common.scms')}`
}, { immediate: true })

const fetchNotifications = async () => {
    // Don't fetch if on login page
    if (route.path === '/login') {
        return
    }

    // Double check token existence before making API call
    const storedUser = sessionStorage.getItem('user')
    const token = storedUser ? JSON.parse(storedUser).token : null
    if (!token) {
        console.warn('App.vue: Skipping fetchNotifications because no token found')
        return
    }

    try {
        const res = await getNotifications()
        notifications.value = res
    } catch (error) {
        console.error('Failed to fetch notifications', error)
    }
}

const fetchChatUnreadCount = async () => {
    if (route.path === '/login') return
    try {
        const count = await getChatUnreadCount()
        chatUnreadCount.value = count
    } catch (error) {
        console.error('Failed to fetch chat unread count', error)
    }
}

const handleNotificationClick = async (n: Notification) => {
    // 1. Mark as read
    if (!n.read) {
        try {
            await markAsRead(n.id)
            n.read = true
        } catch (error) {
            console.error('Failed to mark as read', error)
        }
    }

    // 2. Jump logic
    if (n.type === 'TEAM_APPLICATION' && n.targetId) {
        router.push({ path: '/team/manage', query: { teamId: n.targetId } })
    } else if (n.type === 'TEAM' && n.targetId) {
        router.push({ path: '/team/manage', query: { teamId: n.targetId } })
    } else if (n.type === 'TEAM_INVITATION') {
        router.push('/team/invitations')
    } else if (n.type === 'COMPETITION_START' && n.targetId) {
        router.push(`/competition/${n.targetId}`)
    } else if (n.type === 'APPEAL_REMIND' && n.targetId) {
        try {
            const work: any = await getWorkById(n.targetId)
            if (work?.competitionId) {
                router.push({
                    path: `/competition/${work.competitionId}`,
                    query: { openAppealWorkId: String(n.targetId) }
                })
            }
        } catch (error) {
            console.error('Failed to resolve appeal reminder target', error)
            router.push('/admin/appeals')
        }
    } else if (n.type === 'REVIEW' || n.type === 'APPEAL') {
        router.push('/scores')
    } else if (n.type === 'SYSTEM') {
        // System notifications usually don't have a specific target, maybe show a detail modal
        // For now, stay on the same page or go to message center
    }
}

const handleDeleteNotification = async (n: Notification, e: Event) => {
    e.stopPropagation() // Prevent triggering click (mark read/jump)
    try {
        await deleteNotification(n.id)
        notifications.value = notifications.value.filter(item => item.id !== n.id)
        ElMessage.success(t('common.status.success'))
    } catch (error) {
        ElMessage.error(t('common.status.failed'))
    }
}

const handleMarkAllRead = async () => {
    try {
        await markAllAsRead()
        notifications.value.forEach(n => n.read = true)
        ElMessage.success(t('common.markAllRead'))
    } catch (error) {
        console.error(error)
    }
}

const handleLogout = () => {
  stopNotificationPolling()
  authStore.logout()
  router.push('/login')
}

const toggleSidebar = () => {
    isSidebarCollapsed.value = !isSidebarCollapsed.value
}

watch(isSidebarCollapsed, (value) => {
  if (typeof window === 'undefined') return
  window.localStorage.setItem(SIDEBAR_COLLAPSED_KEY, String(value))
})

const toggleLanguage = () => {
  locale.value = locale.value === 'zh' ? 'en' : 'zh'
  localStorage.setItem('locale', locale.value)
}

const navTestId = (path: string) => {
  const normalized = path === '/' ? 'home' : path.split('/').join('-').replace(/^-+/, '')
  return `nav-${normalized}`
}

// Update document title based on route meta and current locale
watch(
  [() => route.meta.title, locale],
  ([newTitleKey]) => {
    if (newTitleKey) {
      document.title = `${t(String(newTitleKey))} - ${t('common.scms')}`
    } else {
      document.title = t('common.scms')
    }
  },
  { immediate: true }
)

onErrorCaptured((err, instance, info) => {
    console.error('App.vue ErrorCaptured:', err, info)
    return false
})
</script>

<template>
  <el-config-provider :locale="elementPlusLocale">
  <!-- Use v-if/else on the top-level div based on route meta to handle login page layout differently -->
  <div v-if="route.path === '/login'" class="login-shell">
      <div class="login-shell__backdrop">
        <div class="login-shell__image"></div>
        <div class="login-shell__orb login-shell__orb--primary"></div>
        <div class="login-shell__orb login-shell__orb--secondary"></div>
        <div class="login-shell__orb login-shell__orb--accent"></div>
        <div class="login-shell__grid"></div>
      </div>
      <div class="login-shell__content">
        <RouterView />
      </div>
  </div>

  <div v-else class="flex h-screen overflow-hidden bg-neutral-100 dark:bg-neutral-900 font-sans text-neutral-900 dark:text-neutral-100" data-testid="app-shell">
    <!-- Sidebar (Desktop) -->
    <aside
        class="bg-primary-600 dark:bg-primary-900 flex flex-col transition-all duration-300 ease-in-out z-20 shadow-card hidden md:flex"
        :class="isSidebarCollapsed ? 'w-[84px]' : 'w-[272px]'"
    >
        <!-- Logo Area -->
        <div class="relative h-20 border-b border-primary-500/30">
            <img
                src="/scms-icon.svg"
                alt="SCMS"
                class="absolute left-[18px] top-1/2 -translate-y-1/2 w-12 h-12 rounded-2xl select-none"
            />
            <div class="h-full flex items-center min-w-0 ml-[78px] pr-4 overflow-hidden">
                <span
                    class="font-bold text-lg text-white transition-all duration-300 overflow-hidden whitespace-nowrap"
                    :class="isSidebarCollapsed ? 'max-w-0 opacity-0' : 'max-w-[10rem] opacity-100'"
                >
                    {{ t('common.scms') }}
                </span>
            </div>
        </div>

        <!-- Navigation -->
        <nav class="flex-1 py-4 overflow-y-auto overflow-x-hidden sidebar-nav flex flex-col">
            <router-link
                v-for="item in filteredNavItems"
                :key="item.path"
                :to="item.path"
                :data-testid="navTestId(item.path)"
                class="relative flex items-center h-12 transition-colors duration-300 group mb-1 w-full"
                :class="[
                    route.path === item.path ? 'text-primary-600' : 'text-white/70 hover:text-white'
                ]"
            >
                <div
                    class="absolute left-[18px] top-0 h-12 rounded-2xl transition-all duration-300"
                    :class="[
                        isSidebarCollapsed ? 'w-12' : 'w-[calc(100%-30px)]',
                        route.path === item.path ? 'bg-white shadow-glow' : 'bg-transparent group-hover:bg-white/10'
                    ]"
                />
                <div
                    class="absolute left-[18px] top-0 z-10 flex items-center justify-center w-12 h-12"
                >
                    <el-icon :size="22" class="transition-transform duration-300"><component :is="item.icon" /></el-icon>
                </div>
                <div class="relative z-10 min-w-0 flex-1 overflow-hidden ml-[78px] pr-4">
                    <span
                        class="font-medium whitespace-nowrap transition-all duration-300 overflow-hidden block"
                        :class="isSidebarCollapsed ? 'max-w-0 opacity-0' : 'max-w-[10rem] opacity-100'"
                    >
                        {{ item.name }}
                    </span>
                </div>
                <el-badge
                    v-if="item.path === '/chat' && chatUnreadCount > 0"
                    :value="chatUnreadCount"
                    :max="99"
                    class="absolute z-20"
                    :class="isSidebarCollapsed ? 'top-0.5 left-[52px]' : 'top-0.5 right-4'"
                />
                <span
                    v-else-if="item.path === '/team/manage' && teamApplicationUnreadCount > 0"
                    class="absolute z-20 h-2.5 w-2.5 rounded-full bg-red-500 border border-white/90 shadow-sm"
                    :class="isSidebarCollapsed ? 'top-2 left-[50px]' : 'top-2 right-5'"
                />

                <!-- Tooltip for collapsed state -->
                <div
                    v-if="isSidebarCollapsed"
                    class="absolute left-full ml-3 px-3 py-2 bg-neutral-800 dark:bg-neutral-700 text-white text-xs font-medium rounded-lg opacity-0 group-hover:opacity-100 pointer-events-none whitespace-nowrap z-50 transition-opacity shadow-xl"
                >
                    {{ item.name }}
                </div>
            </router-link>
        </nav>

        <!-- Sidebar Footer (Collapse Toggle) -->
        <div class="relative h-14 border-t border-primary-500/30">
            <button
                @click="toggleSidebar"
                class="absolute left-[18px] top-1/2 -translate-y-1/2 flex items-center justify-center w-12 h-10 rounded-xl text-white/70 hover:bg-white/10 hover:text-white transition-all duration-300"
            >
                <el-icon :size="18">
                    <Expand v-if="isSidebarCollapsed" />
                    <Fold v-else />
                </el-icon>
            </button>
        </div>
    </aside>

    <!-- Main Content Area -->
    <div class="flex-1 flex flex-col min-w-0 bg-transparent">
        <!-- Top Header -->
        <header class="z-10 flex min-h-[92px] flex-col gap-4 bg-transparent px-4 py-4 md:flex-row md:items-center md:justify-between md:px-8">
            <!-- Left: System Context -->
            <div class="min-w-0 flex-1">
                <div class="page-header-context">
                    <div class="page-header-context__main">
                        <h1 class="page-header-context__title">
                            {{ currentPageTitle }}
                        </h1>
                    </div>
                </div>
            </div>

            <!-- Right: Actions -->
            <div class="flex w-full flex-wrap items-center justify-end gap-3 md:w-auto md:gap-4">
                <div id="page-shell-header-actions" class="flex flex-wrap items-center justify-end gap-3"></div>
                <!-- Search Bar -->
                <div class="hidden md:flex items-center bg-white dark:bg-neutral-800 rounded-full px-4 py-2 w-72 shadow-subtle border border-neutral-100 dark:border-neutral-700 focus-within:border-primary-400 focus-within:ring-2 focus-within:ring-primary-100 dark:focus-within:ring-primary-900 transition-all duration-300">
                    <button
                        type="button"
                        @click="handleGlobalSearch"
                        class="text-neutral-400 hover:text-primary-600 dark:hover:text-primary-400 mr-2 flex items-center transition-colors"
                        :aria-label="t('common.search')"
                    >
                        <el-icon :size="18"><Search /></el-icon>
                    </button>
                    <input 
                        v-model="globalSearchQuery"
                        type="text" 
                        :placeholder="t('common.searchCompetitions')" 
                        :aria-label="t('common.search')"
                        class="bg-transparent border-none outline-none focus:outline-none text-sm w-full text-neutral-700 dark:text-neutral-200 placeholder-neutral-400 dark:placeholder-neutral-500"
                        @keyup.enter="handleGlobalSearch"
                    />
                    <button
                        v-if="globalSearchQuery"
                        type="button"
                        @click="clearGlobalSearch"
                        class="ml-1.5 text-neutral-400 hover:text-neutral-600 dark:hover:text-neutral-200 flex items-center transition-colors"
                        :aria-label="t('common.clear')"
                    >
                        <el-icon :size="15"><Close /></el-icon>
                    </button>
                </div>
                
                <!-- Action Icons Group -->
                <div class="flex items-center gap-2">
                    <button @click="toggleTheme" class="w-10 h-10 rounded-full bg-white dark:bg-neutral-800 flex items-center justify-center text-neutral-600 dark:text-neutral-300 hover:text-primary-600 dark:hover:text-primary-400 hover:shadow-md transition-all duration-300 hover:scale-110">
                        <el-icon :size="18">
                            <Moon v-if="!isDarkMode" />
                            <Sunny v-else />
                        </el-icon>
                    </button>

                    <!-- Notifications -->
                    <el-popover placement="bottom-end" :width="360" trigger="click" popper-class="notification-popover">
                        <template #reference>
                            <button class="relative w-10 h-10 rounded-full bg-white dark:bg-neutral-800 flex items-center justify-center text-neutral-600 dark:text-neutral-300 hover:text-primary-600 dark:hover:text-primary-400 hover:shadow-md transition-all duration-300 hover:scale-110">
                                <el-icon :size="18"><Bell /></el-icon>
                                <span v-if="unreadCount > 0" class="absolute top-2 right-2 h-2 w-2 bg-red-500 rounded-full border border-white dark:border-neutral-800"></span>
                            </button>
                        </template>
                        <!-- Notification Content -->
                        <div class="flex flex-col h-[500px] rounded-2xl overflow-hidden dark:bg-neutral-800">
                        <div class="px-4 py-3 border-b border-neutral-100 dark:border-neutral-700 flex justify-between items-center bg-neutral-50 dark:bg-neutral-800">
                            <h3 class="font-semibold text-sm text-neutral-800 dark:text-neutral-100">{{ t('common.notifications') }}</h3>
                            <button @click="handleMarkAllRead" class="text-xs text-primary-600 dark:text-primary-400 hover:underline">{{ t('common.markAllRead') }}</button>
                        </div>
                        
                        <!-- Tabs -->
                        <div class="flex border-b border-neutral-100 dark:border-neutral-700 px-4 bg-white dark:bg-neutral-800 overflow-x-auto no-scrollbar">
                            <button 
                                v-for="tab in ['ALL', 'SYSTEM', 'TEAM', 'COMPETITION', 'MESSAGE']" 
                                :key="tab"
                                @click="activeTab = tab"
                                class="px-3 py-2 text-xs font-medium border-b-2 transition-colors whitespace-nowrap"
                                :class="activeTab === tab ? 'border-primary-500 text-primary-600 dark:text-primary-400' : 'border-transparent text-neutral-500 dark:text-neutral-400 hover:text-neutral-700 dark:hover:text-neutral-200'"
                            >
                                {{ t('notification.' + tab.toLowerCase()) }}
                            </button>
                        </div>

                        <div class="overflow-y-auto flex-1">
                            <div v-if="filteredNotifications.length === 0" class="text-center text-neutral-400 dark:text-neutral-400 py-8 text-sm">
                                {{ t('common.allCaughtUp') }}
                            </div>
                            <div 
                                v-for="item in filteredNotifications" 
                                :key="item.id" 
                                class="group px-4 py-3 border-b border-neutral-100 dark:border-neutral-700/60 hover:bg-neutral-50 dark:hover:bg-neutral-700/50 cursor-pointer transition-colors relative"
                                :class="{ 'bg-primary-50 dark:bg-primary-500/15': !item.read }"
                                @click="handleNotificationClick(item)"
                            >
                                <div class="flex justify-between items-start gap-2 pr-6">
                                    <span class="text-sm font-medium text-neutral-800 dark:text-neutral-100 leading-tight">{{ item.title }}</span>
                                    <span class="text-xs text-neutral-400 dark:text-neutral-400 whitespace-nowrap">{{ new Date(item.createTime).toLocaleDateString() }}</span>
                                </div>
                                <p class="text-xs text-neutral-600 dark:text-neutral-300 mt-1 line-clamp-2">{{ item.content }}</p>
                                
                                <!-- Delete Button (Visible on Hover) -->
                                <button 
                                    @click="(e) => handleDeleteNotification(item, e)"
                                    class="absolute right-2 top-3 p-1 text-neutral-400 hover:text-red-500 hover:bg-red-50 dark:hover:text-red-400 dark:hover:bg-red-950/40 rounded opacity-0 group-hover:opacity-100 transition-all"
                                    :title="t('common.delete')"
                                >
                                    <el-icon><DeleteIcon /></el-icon>
                                </button>
                            </div>
                        </div>
                    </div>
                </el-popover>

                <!-- Language Switcher -->
                <button @click="toggleLanguage" class="px-3 py-2 text-sm font-medium text-neutral-600 dark:text-neutral-300 hover:text-primary-600 dark:hover:text-primary-400 bg-white dark:bg-neutral-800 rounded-full shadow-subtle hover:shadow-md transition-all duration-300">
                    {{ locale === 'zh' ? 'EN' : '中' }}
                </button>

                <!-- New Project Button (Only for Teachers/Admins) -->
                <button v-if="canCreateCompetition" @click="router.push('/competition/create')" class="app-create-button hidden md:flex items-center gap-2 text-white px-5 py-2 rounded-full font-medium transition-all duration-300 hover:scale-105">
                    {{ t('competition.createTitle') }}
                </button>

                <!-- User Profile -->
                <el-dropdown trigger="click">
                    <div class="flex items-center gap-2 cursor-pointer bg-white dark:bg-neutral-800 pl-2 pr-4 py-1.5 rounded-full shadow-subtle hover:shadow-md transition-all duration-300 border border-neutral-100 dark:border-neutral-700">
                        <el-avatar 
                            :size="32" 
                            :src="getAvatarUrl(authStore.user?.avatar)" 
                            class="border-2 border-white dark:border-neutral-800 shadow-sm"
                            :class="roleColorClass"
                        />
                        <span class="text-sm font-semibold text-neutral-700 dark:text-neutral-200 hidden md:block">{{ getUserDisplayName(authStore.user) }}</span>
                        <el-icon class="text-neutral-400 dark:text-neutral-500 ml-1"><ArrowDown /></el-icon>
                    </div>
                    <template #dropdown>
                        <el-dropdown-menu class="w-48 !rounded-2xl !p-2">
                            <el-dropdown-item @click="router.push('/profile')" class="!rounded-xl">
                                <el-icon><User /></el-icon> {{ t('common.profile') }}
                            </el-dropdown-item>
                            <el-dropdown-item @click="router.push('/settings')" class="!rounded-xl">
                                <el-icon><Setting /></el-icon> {{ t('settings.title') }}
                            </el-dropdown-item>
                            <el-dropdown-item divided @click="handleLogout" class="text-red-600 !rounded-xl">
                                {{ t('common.logout') }}
                            </el-dropdown-item>
                        </el-dropdown-menu>
                    </template>
                </el-dropdown>
            </div>
            </div>
        </header>

        <!-- Main View -->
        <main class="flex-1 overflow-y-auto p-4 md:px-8 md:pb-8 pt-0 relative pb-20">
            <div class="max-w-[1320px] mx-auto h-full">
                <router-view v-slot="{ Component }" :key="route.fullPath">
                    <transition name="fade-slide" mode="out-in">
                        <component :is="Component" :key="route.fullPath" />
                    </transition>
                </router-view>
            </div>
        </main>
    </div>

    <!-- Mobile Bottom Navigation -->
    <nav class="md:hidden fixed bottom-0 left-0 w-full bg-white/95 dark:bg-neutral-900/95 backdrop-blur-md border-t border-neutral-200 dark:border-neutral-700 z-50 flex justify-around items-center h-16 pb-[env(safe-area-inset-bottom)]">
        <router-link 
            v-for="item in mobileBottomNavItems" 
            :key="item.path" 
            :to="item.path"
            class="flex flex-col items-center justify-center w-full h-full space-y-1 px-1"
            :class="route.path === item.path ? 'text-primary-600 dark:text-primary-400' : 'text-neutral-500 dark:text-neutral-400'"
        >
            <el-badge
                :value="item.path === '/chat' && chatUnreadCount > 0 ? chatUnreadCount : ''"
                :max="99"
                :is-dot="item.path === '/team/manage' && teamApplicationUnreadCount > 0"
            >
                <el-icon :size="22"><component :is="item.icon" /></el-icon>
            </el-badge>
            <span class="text-[10px] font-medium truncate max-w-full">{{ item.name }}</span>
        </router-link>

        <button
            v-if="hasOverflowNav"
            type="button"
            @click="mobileDrawerVisible = true"
            class="flex flex-col items-center justify-center w-full h-full space-y-1 px-1"
            :class="mobileDrawerVisible || isDrawerRouteActive ? 'text-primary-600 dark:text-primary-400' : 'text-neutral-500 dark:text-neutral-400'"
            :aria-label="t('nav.more')"
        >
            <el-icon :size="22"><MoreFilled /></el-icon>
            <span class="text-[10px] font-medium truncate max-w-full">{{ t('nav.more') }}</span>
        </button>
    </nav>

    <!-- Mobile Complete Role Navigation Drawer -->
    <el-drawer
        v-model="mobileDrawerVisible"
        direction="btt"
        size="75%"
        :title="t('nav.menu')"
        :append-to-body="true"
        class="mobile-nav-drawer"
    >
        <div class="flex flex-col gap-5 pb-4">
            <div class="grid grid-cols-2 gap-2.5">
                <button
                    v-for="item in filteredNavItems"
                    :key="'drawer-' + item.path"
                    type="button"
                    @click="navigateFromMobileDrawer(item.path)"
                    class="relative flex items-center gap-3 px-3.5 py-3 rounded-xl border text-left transition-colors"
                    :class="route.path === item.path
                        ? 'border-primary-500/40 bg-primary-50 dark:bg-primary-500/15 text-primary-600 dark:text-primary-300 font-semibold'
                        : 'border-neutral-200/80 dark:border-neutral-700/80 bg-neutral-50/70 dark:bg-neutral-800/70 text-neutral-700 dark:text-neutral-200 hover:border-primary-400/50'"
                >
                    <el-badge
                        :value="item.path === '/chat' && chatUnreadCount > 0 ? chatUnreadCount : ''"
                        :max="99"
                        :is-dot="item.path === '/team/manage' && teamApplicationUnreadCount > 0"
                    >
                        <el-icon :size="20"><component :is="item.icon" /></el-icon>
                    </el-badge>
                    <span class="text-sm truncate">{{ item.name }}</span>
                </button>
            </div>

            <div class="pt-4 border-t border-neutral-200 dark:border-neutral-700/80 flex flex-col gap-3">
                <div class="text-xs font-semibold text-neutral-500 dark:text-neutral-400">
                    {{ t('nav.quickActions') }}
                </div>

                <button
                    v-if="canCreateCompetition"
                    type="button"
                    @click="navigateFromMobileDrawer('/competition/create')"
                    class="app-create-button flex items-center justify-center gap-2 text-white px-4 py-2.5 rounded-xl font-medium text-sm"
                >
                    <el-icon :size="16"><Plus /></el-icon>
                    <span>{{ t('competition.createTitle') }}</span>
                </button>

                <div class="grid grid-cols-3 gap-2">
                    <button
                        type="button"
                        @click="toggleTheme"
                        class="flex items-center justify-center gap-1.5 px-3 py-2.5 rounded-xl border border-neutral-200 dark:border-neutral-700 bg-neutral-50 dark:bg-neutral-800 text-neutral-700 dark:text-neutral-200 text-xs font-medium"
                    >
                        <el-icon :size="16">
                            <Moon v-if="!isDarkMode" />
                            <Sunny v-else />
                        </el-icon>
                        <span>{{ isDarkMode ? t('common.lightMode') : t('common.darkMode') }}</span>
                    </button>

                    <button
                        type="button"
                        @click="toggleLanguage"
                        class="flex items-center justify-center gap-1.5 px-3 py-2.5 rounded-xl border border-neutral-200 dark:border-neutral-700 bg-neutral-50 dark:bg-neutral-800 text-neutral-700 dark:text-neutral-200 text-xs font-medium"
                    >
                        <span>{{ locale === 'zh' ? 'English' : '中文' }}</span>
                    </button>

                    <button
                        type="button"
                        @click="navigateFromMobileDrawer('/settings')"
                        class="flex items-center justify-center gap-1.5 px-3 py-2.5 rounded-xl border border-neutral-200 dark:border-neutral-700 bg-neutral-50 dark:bg-neutral-800 text-neutral-700 dark:text-neutral-200 text-xs font-medium"
                    >
                        <el-icon :size="16"><Setting /></el-icon>
                        <span>{{ t('settings.title') }}</span>
                    </button>
                </div>
            </div>
        </div>
    </el-drawer>

    <AiAssistantPanel v-if="showAiAssistantPanel" />
  </div>
  </el-config-provider>
</template>

<style scoped>
.login-shell {
  position: relative;
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  padding: 32px 20px;
  background:
    radial-gradient(circle at top left, color-mix(in srgb, var(--ui-primary) 14%, var(--ui-mix-base)) 0%, transparent 32%),
    radial-gradient(circle at 85% 18%, rgb(var(--ui-primary-rgb) / 0.12) 0%, transparent 26%),
    linear-gradient(180deg, #f8fbff 0%, #eef5fb 54%, #e9f1f8 100%);
}

.dark .login-shell {
  background:
    radial-gradient(circle at top left, rgb(var(--ui-primary-rgb) / 0.16) 0%, transparent 32%),
    radial-gradient(circle at 85% 18%, rgb(var(--ui-primary-rgb) / 0.14) 0%, transparent 26%),
    linear-gradient(180deg, #0b1120 0%, #0f172a 52%, #172033 100%);
}

.login-shell__backdrop {
  position: absolute;
  inset: 0;
  pointer-events: none;
}

.login-shell__image {
  position: absolute;
  inset: 0;
  background: url('/login-bg.svg') center center / cover no-repeat;
  opacity: 0.78;
  animation: login-pan 24s ease-in-out infinite alternate;
}

.dark .login-shell__image {
  opacity: 0.18;
  filter: saturate(0.82) brightness(0.78);
}

.login-shell__orb {
  position: absolute;
  border-radius: 999px;
  filter: blur(14px);
  opacity: 0.9;
}

.login-shell__orb--primary {
  width: 360px;
  height: 360px;
  top: -96px;
  left: -64px;
  background: color-mix(in srgb, var(--ui-primary) 16%, var(--ui-mix-base));
  animation: login-float-a 18s ease-in-out infinite;
}

.login-shell__orb--secondary {
  width: 300px;
  height: 300px;
  right: -56px;
  bottom: 10%;
  background: color-mix(in srgb, var(--ui-primary-soft) 72%, var(--ui-mix-base));
  animation: login-float-b 22s ease-in-out infinite;
}

.login-shell__orb--accent {
  width: 180px;
  height: 180px;
  top: 14%;
  right: 14%;
  background: rgb(var(--ui-primary-rgb) / 0.12);
  animation: login-float-c 16s ease-in-out infinite;
}

.dark .login-shell__orb--primary,
.dark .login-shell__orb--secondary,
.dark .login-shell__orb--accent {
  opacity: 0.65;
}

.login-shell__grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(148, 163, 184, 0.08) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.08) 1px, transparent 1px);
  background-size: 40px 40px;
  mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0.2), transparent 85%);
}

.dark .login-shell__grid {
  background-image:
    linear-gradient(rgba(148, 163, 184, 0.08) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.08) 1px, transparent 1px);
}

.login-shell__content {
  position: relative;
  z-index: 1;
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
}

.page-header-context {
  position: relative;
  display: inline-grid;
  max-width: 100%;
}

.page-header-context::before {
  content: '';
  position: absolute;
  inset: -10px -18px;
  border-radius: 28px;
  background:
    linear-gradient(120deg, rgb(var(--ui-primary-rgb) / 0.1) 0%, transparent 58%),
    radial-gradient(circle at left center, rgb(var(--ui-primary-rgb) / 0.12) 0%, transparent 60%);
  pointer-events: none;
}

.page-header-context__main {
  position: relative;
  z-index: 1;
  display: block;
  min-width: 0;
  max-width: 100%;
}

.page-header-context__title {
  min-width: 0;
  margin: 0;
  color: var(--ui-text);
  font-size: clamp(1.75rem, 2.8vw, 2.75rem);
  font-weight: 800;
  line-height: 1;
  letter-spacing: -0.045em;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.app-create-button {
  background:
    linear-gradient(135deg, var(--ui-accent-base, var(--ui-primary)) 0%, rgb(var(--ui-primary-500-rgb)) 100%);
  box-shadow:
    0 12px 24px rgb(var(--ui-primary-rgb) / 0.24),
    inset 0 1px 0 rgba(255, 255, 255, 0.18);
}

.app-create-button:hover {
  box-shadow:
    0 16px 30px rgb(var(--ui-primary-rgb) / 0.3),
    inset 0 1px 0 rgba(255, 255, 255, 0.22);
}

@media (max-width: 767px) {
  .page-header-context::before {
    inset: -8px -10px;
  }

  .page-header-context {
    gap: 6px;
  }

  .page-header-context__title {
    font-size: clamp(1.45rem, 7vw, 2.1rem);
  }
}

@keyframes login-pan {
  from {
    transform: scale(1.02) translate3d(-1.5%, -1%, 0);
  }
  to {
    transform: scale(1.06) translate3d(1.5%, 1%, 0);
  }
}

@keyframes login-float-a {
  0%, 100% {
    transform: translate3d(0, 0, 0);
  }
  50% {
    transform: translate3d(28px, 18px, 0);
  }
}

@keyframes login-float-b {
  0%, 100% {
    transform: translate3d(0, 0, 0);
  }
  50% {
    transform: translate3d(-24px, -20px, 0);
  }
}

@keyframes login-float-c {
  0%, 100% {
    transform: translate3d(0, 0, 0);
  }
  50% {
    transform: translate3d(0, 22px, 0);
  }
}
</style>

<style>
/* Page Transition */
.fade-slide-enter-active,
.fade-slide-leave-active {
  transition: opacity 0.3s ease, transform 0.3s ease;
}

.fade-slide-enter-from {
  opacity: 0;
  transform: translateY(10px);
}

.fade-slide-leave-to {
  opacity: 0;
  transform: translateY(-10px);
}

/* Custom Popover Styling Override */
.notification-popover.el-popover {
    padding: 0 !important;
    border-radius: var(--ui-radius-lg) !important;
    box-shadow: var(--ui-shadow-md) !important;
    border: 1px solid var(--ui-border) !important;
    background: var(--ui-overlay) !important;
    backdrop-filter: blur(18px);
}

/* Sidebar Navigation Scrollbar Hiding */
.sidebar-nav::-webkit-scrollbar {
    width: 0px;
    background: transparent;
}
.sidebar-nav {
    scrollbar-width: none;
    -ms-overflow-style: none;
}
</style>

import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { getStoredUser } from '@/utils/authStorage'

const CompetitionList = () => import('../views/competition/CompetitionList.vue')
const ExpertReviewCenter = () => import('../views/expert/ExpertReviewCenter.vue')
const ChatView = () => import('../views/chat/ChatView.vue')
const TeamManagement = () => import('../views/team/TeamManagement.vue')
const DashboardView = () => import('../views/admin/DashboardView.vue')
const UserManagement = () => import('../views/admin/UserManagement.vue')
const AppealManagement = () => import('../views/admin/AppealManagement.vue')
const ExpertTagManagement = () => import('../views/admin/ExpertTagManagement.vue')
const ArbitrationManagement = () => import('../views/teacher/ArbitrationManagement.vue')
const RecruitmentSquare = () => import('../views/team/RecruitmentSquare.vue')
const UserProfile = () => import('../views/user/UserProfile.vue')
const FriendsView = () => import('../views/user/Friends.vue')
const WorkReview = () => import('../views/work/WorkReview.vue')
const LoginView = () => import('../views/LoginView.vue')
const CompetitionCreate = () => import('../views/competition/CompetitionCreate.vue')
const CompetitionCalendar = () => import('../views/competition/CompetitionCalendar.vue')
const CompetitionReservations = () => import('../views/competition/CompetitionReservations.vue')
const CompetitionDetail = () => import('../views/competition/CompetitionDetail.vue')
const SettingsView = () => import('../views/SettingsView.vue')

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      name: 'home',
      component: CompetitionList,
      meta: { requiresAuth: true, title: 'nav.competitions' }
    },
    {
      path: '/expert/review',
      name: 'expert-review-center',
      component: ExpertReviewCenter,
      meta: { requiresAuth: true, roles: ['ROLE_TEACHER', 'ROLE_EXPERT'], title: 'nav.expertReviewCenter' }
    },
    {
      path: '/chat',
      name: 'chat',
      component: ChatView,
      meta: { requiresAuth: true, title: 'nav.chat' }
    },
    {
      path: '/team/manage',
      name: 'team-manage',
      component: TeamManagement,
      meta: { requiresAuth: true, title: 'nav.teamManage' }
    },
    {
      path: '/dashboard',
      name: 'dashboard',
      component: DashboardView,
      meta: { requiresAuth: true, roles: ['ROLE_ADMIN', 'ROLE_DEPT_ADMIN'], title: 'nav.dashboard' }
    },
    {
      path: '/admin/users',
      name: 'user-management',
      component: UserManagement,
      meta: { requiresAuth: true, roles: ['ROLE_ADMIN', 'ROLE_DEPT_ADMIN'], title: 'nav.userManagement' }
    },
    {
      path: '/admin/appeals',
      name: 'appeal-management',
      component: AppealManagement,
      meta: { requiresAuth: true, roles: ['ROLE_ADMIN', 'ROLE_DEPT_ADMIN'], title: 'nav.appealManagement' }
    },
    {
      path: '/admin/statistics',
      redirect: '/dashboard'
    },
    {
      path: '/admin/expert-tags',
      name: 'expert-tag-management',
      component: ExpertTagManagement,
      meta: { requiresAuth: true, roles: ['ROLE_ADMIN'], title: 'nav.expertTagManagement' }
    },
    {
      path: '/teacher/arbitration',
      name: 'arbitration-management',
      component: ArbitrationManagement,
      meta: { requiresAuth: true, roles: ['ROLE_TEACHER', 'ROLE_EXPERT'], title: 'nav.arbitrationManagement' }
    },
    {
      path: '/recruitments',
      name: 'recruitment-square',
      component: RecruitmentSquare,
      meta: { requiresAuth: true, title: 'nav.recruitments' }
    },
    {
      path: '/profile',
      name: 'profile',
      component: UserProfile,
      meta: { requiresAuth: true, title: 'nav.profile' }
    },
    {
      path: '/user/friends',
      name: 'friends',
      component: FriendsView,
      meta: { requiresAuth: true, roles: ['ROLE_STUDENT', 'ROLE_TEACHER', 'ROLE_EXPERT'], title: 'nav.friends' }
    },
    {
      path: '/user/profile/:id',
      name: 'public-profile',
      component: UserProfile,
      meta: { requiresAuth: true, title: 'nav.profile' }
    },
    {
      path: '/competition/:id/review',
      name: 'competition-review',
      component: WorkReview,
      meta: { requiresAuth: true, roles: ['ROLE_TEACHER', 'ROLE_ADMIN', 'ROLE_DEPT_ADMIN', 'ROLE_EXPERT'], title: 'review.gradeWork' }
    },
    {
      path: '/login',
      name: 'login',
      component: LoginView,
      meta: { title: 'common.login' }
    },
    {
      path: '/competition/create',
      name: 'competition-create',
      component: CompetitionCreate,
      meta: { requiresAuth: true, roles: ['ROLE_ADMIN', 'ROLE_DEPT_ADMIN'], title: 'competition.createTitle' }
    },
    {
      path: '/competition/reservations',
      name: 'competition-reservations',
      component: CompetitionReservations,
      meta: { requiresAuth: true, title: 'competition.myReservations' }
    },
    {
      path: '/competition/calendar',
      name: 'competition-calendar',
      component: CompetitionCalendar,
      meta: { requiresAuth: true, title: 'competition.calendarView' }
    },
    {
      path: '/competition/:id',
      name: 'competition-detail',
      component: CompetitionDetail,
      meta: { requiresAuth: true, title: 'competition.detail' }
    },
    {
      path: '/settings',
      name: 'settings',
      component: SettingsView,
      meta: { requiresAuth: true, title: 'settings.title' }
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/'
    }
  ]
})

// 路由切换后重置主内容区域滚动位置，避免列表页滚动状态串到详情页。
router.afterEach((to, from) => {
  const mainContent = document.querySelector('main')
  if (mainContent) {
    mainContent.scrollTop = 0
  }
})

router.beforeEach((to, from, next) => {
  const publicPages = ['/login']
  const authRequired = !publicPages.includes(to.path)

  const authStore = useAuthStore()

  // 兼容后端返回 roles 数组或单个 role 字段两种结构。
  const extractRoles = (user: any): string[] => {
    if (!user) return []
    if (Array.isArray(user.roles)) return user.roles.filter(Boolean)
    if (typeof user.role === 'string' && user.role) return [user.role]
    return []
  }

  let loggedIn = Boolean(authStore.user?.token || authStore.user?.uid)
  let userRoles: string[] = extractRoles(authStore.user)

  try {
    const user = getStoredUser()
    if (user && (user.token || user.id || user.uid)) {
      loggedIn = true
      if (userRoles.length === 0) {
        userRoles = extractRoles(user)
      }
    }
  } catch (e) {
    console.error('Router: Failed to parse user', e)
  }

  if (authRequired && !loggedIn) {
    next('/login')
  } else {
    // 对需要角色权限的页面做二次拦截，未授权用户统一回到首页。
    if (to.meta.roles) {
        const requiredRoles = to.meta.roles as string[]
        const hasRole = userRoles.some(role => requiredRoles.includes(role))
        if (!hasRole) {
            next('/') // Redirect to home if unauthorized
            return
        }
    }
    next()
  }
})

export default router

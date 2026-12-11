import { defineStore } from 'pinia'
import { login } from '@/api/auth'
import { getUserProfile, updateUserProfile, changePassword } from '@/api/user'
import { normalizeUserIdentity } from '@/utils/user'
import { clearStoredUser, getStoredUserWithSource, persistUser } from '@/utils/authStorage'

export interface User {
  uid: string
  email: string
  name?: string
  nickname: string
  realName?: string
  avatar: string
  roles: string[]
  token?: string
  departmentId?: number
  [key: string]: any
}

export const useAuthStore = defineStore('auth', {
  state: () => {
    const { user: storedUser, source } = getStoredUserWithSource()
    const user = normalizeUserIdentity(storedUser) as User | null
    return {
      user,
      rememberMe: source === 'local'
    }
  },
  actions: {
    async login(loginData: any, rememberMe = false) {
      const response: any = await login(loginData)
      if (response.token) {
        if (!response.roles) response.roles = []
        this.user = normalizeUserIdentity(response) as User
        this.rememberMe = rememberMe
        persistUser(this.user, this.rememberMe)
      }
      return response
    },
    logout() {
      this.user = null
      this.rememberMe = false
      clearStoredUser()
    },
    async fetchProfile() {
        const response: any = await getUserProfile()
        const merged = this.user ? { ...this.user, ...response } : response
        this.user = normalizeUserIdentity(merged) as User
        if (this.user && !this.user.roles) this.user.roles = []
        persistUser(this.user, this.rememberMe)
        return response
    },
    async updateProfile(data: any) {
        const response: any = await updateUserProfile(data)
        const merged = this.user ? { ...this.user, ...response } : response
        this.user = normalizeUserIdentity(merged) as User
        persistUser(this.user, this.rememberMe)
        return response
    },
    async changePassword(data: any) {
        return await changePassword(data)
    }
  }
})

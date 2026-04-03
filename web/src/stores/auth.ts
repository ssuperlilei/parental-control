import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import type { UserInfo } from '@/types'
import { login as apiLogin, getMe, logout as apiLogout } from '@/api/auth'
import type { LoginPayload } from '@/api/auth'

export const useAuthStore = defineStore(
  'auth',
  () => {
    const token = ref<string | null>(null)
    const user = ref<UserInfo | null>(null)

    const isLoggedIn = computed(() => !!token.value && !!user.value)

    async function login(payload: LoginPayload): Promise<void> {
      const res = await apiLogin(payload)
      token.value = res.data.accessToken
      user.value = res.data.user
    }

    async function fetchProfile(): Promise<void> {
      const res = await getMe()
      user.value = res.data
    }

    async function logout(): Promise<void> {
      try {
        await apiLogout()
      } catch {
        // ignore logout API errors
      } finally {
        token.value = null
        user.value = null
        const { default: router } = await import('@/router')
        router.push('/login')
      }
    }

    function setAuth(newToken: string, userInfo: UserInfo): void {
      token.value = newToken
      user.value = userInfo
    }

    /** Clear local auth only; no API call. Used by HTTP 401 handler to avoid logout-request loops. */
    function clearSession(): void {
      token.value = null
      user.value = null
    }

    return { token, user, isLoggedIn, login, logout, fetchProfile, setAuth, clearSession }
  },
  {
    persist: {
      key: 'parental-auth',
      storage: localStorage,
      pick: ['token', 'user'],
    },
  },
)

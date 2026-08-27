import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

/**
 * iam4j 嵌入模式会话（/console/page/*）。
 *
 * 独立于主会话 (user store) 的轻量 token 容器:
 *  - 推荐级: useEmbedToken postMessage 握手写入, persist=false, 全程内存
 *  - 基础级: URL ?access_token=... 由路由守卫写入, persist=true 供 SPA 内跳转复用
 *
 * token 本身仍是 iam4j 操作员 access token（宿主系统自行通过 /v1/auth/login 换取）。
 */
export const useEmbedAuthStore = defineStore('embedAuth', () => {
  const token = ref<string | null>(localStorage.getItem('iam4j:embed_access_token'))
  const expiresAt = ref<number | null>(
    localStorage.getItem('iam4j:embed_expires_at')
      ? Number(localStorage.getItem('iam4j:embed_expires_at'))
      : null
  )

  const isLoggedIn = computed(() => {
    if (!token.value) return false
    if (expiresAt.value && Date.now() > expiresAt.value) {
      logout()
      return false
    }
    return true
  })

  const isExpiringSoon = computed(() => {
    if (!expiresAt.value) return false
    const fiveMin = 5 * 60 * 1000
    return Date.now() > expiresAt.value - fiveMin
  })

  function setToken(accessToken: string, expiresIn?: number, persist = true) {
    token.value = accessToken
    if (persist) {
      localStorage.setItem('iam4j:embed_access_token', accessToken)
    }
    if (expiresIn) {
      const at = Date.now() + expiresIn * 1000
      expiresAt.value = at
      if (persist) {
        localStorage.setItem('iam4j:embed_expires_at', String(at))
      }
    }
  }

  function logout() {
    token.value = null
    expiresAt.value = null
    localStorage.removeItem('iam4j:embed_access_token')
    localStorage.removeItem('iam4j:embed_expires_at')
  }

  return {
    token,
    isLoggedIn,
    isExpiringSoon,
    setToken,
    logout,
  }
})

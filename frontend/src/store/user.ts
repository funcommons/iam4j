import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { logger } from '@/utils'
import { login as loginApi, refresh as refreshApi, type LoginPayload } from '@/api/auth'

/**
 * iam4j 控制台操作员会话。
 *
 * 与账密站点不同点:
 *  - 凭据是 per-operator key（iami_operator 凭证，服务端固定角色集），无手机号/密码
 *  - 后端只发 access token（WEB 策略），无 refresh 端点 → 到期由 401 拦截器清态重登
 *  - 无 /users/me 端点 → userInfo 由登录响应本地合成（操作员名 + 服务端返回的 roles）
 */

const ACCESS_TOKEN_KEY = 'iam4j:access_token'
const ROLES_KEY = 'iam4j:roles'
const OPERATOR_NAME_KEY = 'iam4j:operator_name'
const REFRESH_TOKEN_KEY = 'iam4j:refresh_token'

function readJsonArray(key: string): string[] {
  try {
    const raw = localStorage.getItem(key)
    const parsed = raw ? JSON.parse(raw) : null
    return Array.isArray(parsed) ? parsed.filter((x) => typeof x === 'string') : []
  } catch {
    return []
  }
}

function readOperatorName(): string {
  try {
    return localStorage.getItem(OPERATOR_NAME_KEY) || ''
  } catch {
    return ''
  }
}

export interface OperatorInfo {
  id: string
  name: string
  avatar: string
  roles: string[]
  /** AppLayout / /dev 守卫用的管理员标记（操作员恒为 true） */
  ops: boolean
}

export const OPERATOR_ROLES = ['SUPER_ADMIN', 'PLATFORM_ADMIN', 'ACCOUNT_ADMIN'] as const

export const useUserStore = defineStore('user', () => {
  // State
  const userInfo = ref<OperatorInfo | null>(null)
  const loading = ref(false)
  const accessToken = ref<string>(localStorage.getItem(ACCESS_TOKEN_KEY) || '')
  const roles = ref<string[]>(readJsonArray(ROLES_KEY))

  // Getters
  const isLoggedIn = computed(() => !!accessToken.value && !!userInfo.value)
  const hasToken = computed(() => !!accessToken.value)
  const userName = computed(() => userInfo.value?.name ?? '')
  const userAvatar = computed(() => userInfo.value?.avatar ?? '')

  /** 是否具备任一所需角色（SUPER_ADMIN 全通） */
  function can(...required: string[]): boolean {
    if (roles.value.includes('SUPER_ADMIN')) return true
    return required.some((r) => roles.value.includes(r))
  }

  function persistSession(token: string, sessionRoles: string[], operatorName?: string, refreshToken?: string | null) {
    accessToken.value = token
    roles.value = sessionRoles
    try {
      localStorage.setItem(ACCESS_TOKEN_KEY, token)
      localStorage.setItem(ROLES_KEY, JSON.stringify(sessionRoles))
      if (operatorName) localStorage.setItem(OPERATOR_NAME_KEY, operatorName)
      if (refreshToken) localStorage.setItem(REFRESH_TOKEN_KEY, refreshToken)
    } catch { /* localStorage 不可用, 内存态兜底 */ }
  }

  /**
   * R3 刷新令牌轮换（request.ts 401 单飞入口）：调 /v1/auth/refresh 换新对并落盘。
   * 返回新 access token；失败抛错由调用方清态重登。
   */
  async function refreshAccessToken(): Promise<string> {
    const current = localStorage.getItem(REFRESH_TOKEN_KEY)
    if (!current) throw new Error('no refresh token')
    const result = await refreshApi(current)
    if (!result?.access_token) throw new Error('refresh returned empty token')
    persistSession(result.access_token, Array.isArray(result.roles) ? result.roles : roles.value,
      result.operator_name, result.refresh_token ?? undefined)
    return result.access_token
  }

  function clearAuth() {
    accessToken.value = ''
    roles.value = []
    userInfo.value = null
    try {
      localStorage.removeItem(ACCESS_TOKEN_KEY)
      localStorage.removeItem(ROLES_KEY)
      localStorage.removeItem(OPERATOR_NAME_KEY)
      localStorage.removeItem(REFRESH_TOKEN_KEY)
    } catch { /* noop */ }
  }

  /**
   * AppLayout 挂载时调用。无 /users/me 端点：
   * 有 token 时从本地 roles 合成操作员信息（名字来自上次登录持久化的凭证记录），保持布局层调用约定不变。
   */
  function fetchUserInfo() {
    if (!accessToken.value) return
    loading.value = true
    try {
      userInfo.value = {
        id: '0',
        name: readOperatorName() || '控制台操作员',
        avatar: '',
        roles: [...roles.value],
        ops: true,
      }
    } finally {
      loading.value = false
    }
  }

  /**
   * 采纳宿主下发的 access token（嵌入模式 /console/page/*）。
   * token 不落 localStorage（内存态），roles 未知 → 路由级角色门槛 fail-closed。
   * 请求层（setUserStoreGetter）只读 accessToken，嵌入会话由此生效。
   */
  function adoptToken(token: string) {
    accessToken.value = token
    userInfo.value = {
      id: '0',
      name: '嵌入会话',
      avatar: '',
      roles: [],
      ops: true,
    }
  }

  /** 操作员登录（POST /v1/auth/login；10204 密钥无效等由调用方 catch） */
  async function login(payload: LoginPayload) {
    const result = await loginApi(payload)
    // 后端 SNAKE_CASE: access_token / roles / operator_name — 角色由服务端固定
    const sessionRoles = Array.isArray(result?.roles) ? result.roles : []
    const operatorName = result?.operator_name ?? ''
    persistSession(result?.access_token ?? '', sessionRoles, operatorName, result?.refresh_token ?? undefined)
    userInfo.value = {
      id: '0',
      name: operatorName || '控制台操作员',
      avatar: '',
      roles: sessionRoles,
      ops: true,
    }
    logger.log('[Login] operator session established, roles =', sessionRoles)
  }

  /** 登出（iam4j 无登出端点，仅清前端态） */
  async function logout() {
    clearAuth()
  }

  return {
    // State
    userInfo,
    refreshAccessToken,
    loading,
    accessToken,
    roles,

    // Getters
    isLoggedIn,
    hasToken,
    userName,
    userAvatar,

    // Actions
    can,
    fetchUserInfo,
    login,
    logout,
    clearAuth,
    adoptToken,
  }
})

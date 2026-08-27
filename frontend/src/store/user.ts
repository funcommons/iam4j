import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { login as loginApi, type LoginPayload } from '@/api/auth'
import { logger } from '@/utils/logger'

const ACCESS_TOKEN_KEY = 'iam4j:access_token'
const ROLES_KEY = 'iam4j:roles'

function readRoles(): string[] {
  try {
    const v = JSON.parse(localStorage.getItem(ROLES_KEY) || '[]')
    return Array.isArray(v) ? v : []
  } catch {
    return []
  }
}

export const useUserStore = defineStore('user', () => {
  const accessToken = ref<string>(localStorage.getItem(ACCESS_TOKEN_KEY) || '')
  const roles = ref<string[]>(readRoles())
  const expiresIn = ref<number>(0)

  const hasToken = computed(() => accessToken.value.length > 0)
  const isLoggedIn = computed(() => hasToken.value)
  const can = computed(() => (role: string) => roles.value.includes(role))

  function persist(token: string, tokenRoles: string[]) {
    accessToken.value = token
    roles.value = tokenRoles
    try {
      localStorage.setItem(ACCESS_TOKEN_KEY, token)
      localStorage.setItem(ROLES_KEY, JSON.stringify(tokenRoles))
    } catch {
      logger.warn('localStorage 不可用，token 仅保存在内存')
    }
  }

  async function login(payload: LoginPayload): Promise<void> {
    const result = await loginApi(payload)
    persist(result.access_token, result.roles ?? [])
    expiresIn.value = Number(result.expires_in) || 0
    // 登录成功后才记住 operator key（失败不落存储）
    rememberOperatorKey(payload.operator_key)
  }

  /**
   * 401 单飞刷新的承接点：iam4j 控制台 token 为 operator-key 换发的长时 token
   * （无 refresh token 家族），刷新 = 用记住的 operator-key 重新登录。
   */
  const operatorKey = ref<string>(sessionStorage.getItem('iam4j:operator_key') || '')

  /** 仅内存 + sessionStorage（会话级）；登录成功后由 login() 调用 */
  function rememberOperatorKey(key: string) {
    operatorKey.value = key
    try {
      sessionStorage.setItem('iam4j:operator_key', key)
    } catch {
      /* ignore */
    }
  }

  async function refreshAccessToken(): Promise<string> {
    if (!operatorKey.value) {
      throw new Error('无可用 operator key，无法续期')
    }
    const result = await loginApi({ operator_key: operatorKey.value, roles: roles.value.length ? roles.value : undefined })
    persist(result.access_token, result.roles ?? [])
    return result.access_token
  }

  function clearAuth() {
    accessToken.value = ''
    roles.value = []
    try {
      localStorage.removeItem(ACCESS_TOKEN_KEY)
      localStorage.removeItem(ROLES_KEY)
      sessionStorage.removeItem('iam4j:operator_key')
      operatorKey.value = ''
    } catch {
      /* ignore */
    }
  }

  return {
    accessToken, roles, expiresIn, hasToken, isLoggedIn, can,
    login, refreshAccessToken, clearAuth, rememberOperatorKey, operatorKey,
  }
})

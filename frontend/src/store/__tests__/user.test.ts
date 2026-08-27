import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useUserStore } from '../user'

// mock 登录 API（不依赖网络）
vi.mock('@/api/auth', () => ({
  login: vi.fn(async (payload: { operator_key: string }) => {
    if (payload.operator_key === 'good-key') {
      return { access_token: 'tok-1', expires_in: 7200, token_type: 'Bearer', roles: ['PLATFORM_ADMIN'] }
    }
    const e = new Error('bad') as Error & { code?: number }
    e.code = 10204
    throw e
  }),
}))

describe('useUserStore', () => {
  beforeEach(() => {
    localStorage.clear()
    sessionStorage.clear()
    setActivePinia(createPinia())
  })

  it('login 成功后持久化 token 与 roles', async () => {
    const s = useUserStore()
    await s.login({ operator_key: 'good-key' })
    expect(s.accessToken).toBe('tok-1')
    expect(s.roles).toEqual(['PLATFORM_ADMIN'])
    expect(localStorage.getItem('iam4j:access_token')).toBe('tok-1')
    expect(s.isLoggedIn).toBe(true)
    expect(s.can('PLATFORM_ADMIN')).toBe(true)
    expect(s.can('ACCOUNT_ADMIN')).toBe(false)
  })

  it('refreshAccessToken 用记住的 operator-key 重登（单飞承接点）', async () => {
    const s = useUserStore()
    s.rememberOperatorKey('good-key')
    const token = await s.refreshAccessToken()
    expect(token).toBe('tok-1')
    expect(s.accessToken).toBe('tok-1')
  })

  it('无 operator key 时 refresh 抛错', async () => {
    const s = useUserStore()
    await expect(s.refreshAccessToken()).rejects.toThrow('operator key')
  })

  it('clearAuth 清空内存与存储', async () => {
    const s = useUserStore()
    s.rememberOperatorKey('good-key')
    await s.login({ operator_key: 'good-key' })
    s.clearAuth()
    expect(s.hasToken).toBe(false)
    expect(s.roles).toEqual([])
    expect(localStorage.getItem('iam4j:access_token')).toBeNull()
    expect(sessionStorage.getItem('iam4j:operator_key')).toBeNull()
  })
})

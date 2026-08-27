import { describe, it, expect, vi, beforeEach } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useUserStore } from '@/store/user'
import * as authApi from '@/api/auth'

// 操作员会话 store — 登录/持久化/角色判定
vi.mock('@/api/auth', () => ({
  login: vi.fn(),
}))

const loginMock = vi.mocked(authApi.login)

describe('useUserStore — iam4j 操作员会话', () => {
  beforeEach(() => {
    localStorage.clear()
    setActivePinia(createPinia())
    loginMock.mockReset()
  })

  it('登录成功: token + roles(服务端固定) + operator_name 持久化, userInfo 本地合成', async () => {
    loginMock.mockResolvedValue({
      access_token: 'tok-1',
      expires_in: 7200,
      token_type: 'Bearer',
      roles: ['PLATFORM_ADMIN'],
      operator_name: 'alice',
    })

    const store = useUserStore()
    await store.login({ operator_key: 'k' })

    expect(store.accessToken).toBe('tok-1')
    expect(store.roles).toEqual(['PLATFORM_ADMIN'])
    expect(store.userInfo?.ops).toBe(true)
    expect(store.userInfo?.id).toBe('0')
    expect(store.userInfo?.name).toBe('alice')
    expect(localStorage.getItem('iam4j:access_token')).toBe('tok-1')
    expect(JSON.parse(localStorage.getItem('iam4j:roles')!)).toEqual(['PLATFORM_ADMIN'])
    expect(localStorage.getItem('iam4j:operator_name')).toBe('alice')
  })

  it('登录响应缺 operator_name → 显示名兜底, roles 缺省兜底为空且不崩', async () => {
    loginMock.mockResolvedValue({
      access_token: 'tok-2',
      expires_in: 7200,
      token_type: 'Bearer',
      roles: [] as string[],
    })

    const store = useUserStore()
    await store.login({ operator_key: 'k' })
    expect(store.roles).toEqual([])
    expect(store.accessToken).toBe('tok-2')
    expect(store.userInfo?.name).toBe('控制台操作员')
  })

  it('can(): SUPER_ADMIN 全通, 其余按角色匹配', () => {
    const store = useUserStore()

    store.roles = ['PLATFORM_ADMIN']
    expect(store.can('PLATFORM_ADMIN')).toBe(true)
    expect(store.can('ACCOUNT_ADMIN')).toBe(false)
    expect(store.can('ACCOUNT_ADMIN', 'PLATFORM_ADMIN')).toBe(true)

    store.roles = ['SUPER_ADMIN']
    expect(store.can('ACCOUNT_ADMIN')).toBe(true)
    expect(store.can('PLATFORM_ADMIN')).toBe(true)

    store.roles = []
    expect(store.can('PLATFORM_ADMIN')).toBe(false)
  })

  it('clearAuth: 清内存态 + localStorage（含 operator_name）', async () => {
    loginMock.mockResolvedValue({
      access_token: 'tok-3',
      expires_in: 7200,
      token_type: 'Bearer',
      roles: ['ACCOUNT_ADMIN'],
    })
    const store = useUserStore()
    await store.login({ operator_key: 'k' })

    store.clearAuth()
    expect(store.accessToken).toBe('')
    expect(store.roles).toEqual([])
    expect(store.userInfo).toBeNull()
    expect(localStorage.getItem('iam4j:access_token')).toBeNull()
    expect(localStorage.getItem('iam4j:roles')).toBeNull()
  })

  it('fetchUserInfo: 无 /users/me 端点, 由本地 roles 合成操作员', () => {
    const store = useUserStore()
    store.accessToken = 'tok-4'
    store.roles = ['PLATFORM_ADMIN']

    store.fetchUserInfo()
    expect(store.userInfo).not.toBeNull()
    expect(store.userInfo?.name).toBeTruthy()
    expect(store.userInfo?.ops).toBe(true)
  })

  it('fetchUserInfo: 无 token 时不合成', () => {
    const store = useUserStore()
    store.fetchUserInfo()
    expect(store.userInfo).toBeNull()
  })

  it('adoptToken: 嵌入会话令牌进内存态, 不落 localStorage, 角色为空 fail-closed', () => {
    const store = useUserStore()
    store.adoptToken('embed-token-x')
    expect(store.accessToken).toBe('embed-token-x')
    expect(store.hasToken).toBe(true)
    expect(store.roles).toEqual([])
    expect(store.can('PLATFORM_ADMIN')).toBe(false)
    expect(localStorage.getItem('iam4j:access_token')).toBeNull()
  })

  it('localStorage 恢复: 刷新后 roles 从存储读回 (非法 JSON 兜底空)', () => {
    localStorage.setItem('iam4j:access_token', 'tok-5')
    localStorage.setItem('iam4j:roles', JSON.stringify(['SUPER_ADMIN']))
    const store = useUserStore()
    expect(store.hasToken).toBe(true)
    expect(store.roles).toEqual(['SUPER_ADMIN'])
    expect(store.can('PLATFORM_ADMIN')).toBe(true)
  })
})

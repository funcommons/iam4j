import { describe, expect, it, vi, beforeEach } from 'vitest'
import { http, setAuthStoreGetter } from '../request'

/**
 * request 层信封解构 — mock axios adapter，不走网络。
 * 覆盖：code!=0 抛 ApiError、公开路径不注入 Bearer、写方法注入 Idempotency-Key。
 */
function adapterWith(payload: unknown, status = 200) {
  return vi.fn(async () => ({
    data: payload,
    status,
    statusText: 'OK',
    headers: {},
    config: {} as never,
  }))
}

describe('request 信封解构', () => {
  beforeEach(() => {
    setAuthStoreGetter(() => ({
      accessToken: 'tok-abc',
      refreshAccessToken: async () => 'tok-abc',
      clearAuth: () => {},
      hasToken: true,
    }))
  })

  it('code=0 时返回 data 本体（信封已解构）', async () => {
    const { default: req } = await import('../request')
    const spy = adapterWith({ code: 0, message: 'ok', data: { user_id: 'u1' } })
    ;(req as unknown as { defaults: { adapter: unknown } }).defaults.adapter = spy
    const data = await http.get('/v1/users/u1')
    expect(data).toEqual({ user_id: 'u1' })
  })

  it('code!=0 抛 ApiError（带 code/message）', async () => {
    const { default: req } = await import('../request')
    ;(req as unknown as { defaults: { adapter: unknown } }).defaults.adapter =
      adapterWith({ code: 10400, message: '用户不存在', data: null })
    await expect(http.get('/v1/users/404')).rejects.toMatchObject({
      name: 'ApiError',
      code: 10400,
      message: '用户不存在',
    })
  })

  it('公开路径（登录）不注入 Authorization，写方法注入 Idempotency-Key', async () => {
    const { default: req } = await import('../request')
    let captured: Record<string, string> = {}
    const spy = vi.fn(async (config: { headers: Record<string, string> }) => {
      captured = config.headers
      return { data: { code: 0, message: 'ok', data: null }, status: 200, statusText: 'OK', headers: {}, config: {} as never }
    })
    ;(req as unknown as { defaults: { adapter: unknown } }).defaults.adapter = spy

    await http.post('/v1/auth/login', { operator_key: 'k' })
    expect(captured['Authorization']).toBeUndefined()
    expect(captured['Idempotency-Key']).toBeTruthy()
    expect(captured['X-Trace-Id']).toBeTruthy()
  })
})

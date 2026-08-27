import { describe, expect, it, vi, beforeEach } from 'vitest'
import axios from 'axios'
import type { AxiosAdapter, AxiosRequestConfig } from 'axios'
import { ApiError } from '../errorCodes'
import { http, axiosInstance, setAuthStoreGetter, setRedirectToLogin } from '../request'

/**
 * 401 刷新/重放全路径 — adapter mock，不走网络。
 * 覆盖：HTTP 401 → 单飞刷新 → 重放成功；刷新失败 → clearAuth + redirect；
 * 信封 10201@HTTP200 → 同样刷新重放；code:0 data:null；非信封透传；幂等键重试保留。
 */

interface Calls {
  clearAuth: ReturnType<typeof vi.fn>
  redirect: ReturnType<typeof vi.fn>
}

function makeStore(calls: Calls) {
  const store = {
    accessToken: 'tok-a',
    refreshAccessToken: async () => {
      store.accessToken = 'tok-b'
      return 'tok-b'
    },
    clearAuth: calls.clearAuth,
    hasToken: true,
  }
  return store
}

/** 每用例重设 getter/redirect（模块单例复用，两个 request 测试文件分 worker 隔离） */
function freshInstance(calls: Calls) {
  const mod = { http, axiosInstance, default: axiosInstance, setAuthStoreGetter, setRedirectToLogin }
  const store = makeStore(calls)
  setAuthStoreGetter(() => store)
  setRedirectToLogin(calls.redirect)
  return mod
}

function ok(envelope: unknown, headers: Record<string, string> = {}) {
  const resp = {
    data: envelope,
    status: 200,
    statusText: 'OK',
    headers,
    config: {} as never,
  }
  return resp
}

describe('request 401 刷新/重放', () => {
  let calls: Calls
  beforeEach(() => {
    calls = { clearAuth: vi.fn(), redirect: vi.fn() }
  })

  it('HTTP 401 → 刷新 → 重放成功（且 Authorization 换新 token）', async () => {
    const mod = freshInstance(calls)
    const seen: AxiosRequestConfig[] = []
    let once = true
    const adapter: AxiosAdapter = async (config) => {
      seen.push(config)
      if (once) {
        once = false
        const err = new axios.AxiosError('401', 'ERR_BAD_REQUEST', config, null, {
          data: { code: 10200, message: '未提供认证令牌', data: null },
          status: 401,
          statusText: 'UNAUTHORIZED',
          headers: {},
          config: config as never,
        })
        throw err
      }
      return ok({ code: 0, message: 'ok', data: 'replayed' }) as never
    }
    ;(mod.default as unknown as { defaults: { adapter: unknown } }).defaults.adapter = adapter

    const data = await mod.http.get<string>('/v1/users/u1')
    expect(data).toBe('replayed')
    expect(seen).toHaveLength(2)
    // 重放走 request 拦截器 → store 的 token 已是刷新后的 tok-b
    expect(seen[1].headers?.Authorization).toBe('Bearer tok-b')
    expect(calls.clearAuth).not.toHaveBeenCalled()
  })

  it('刷新失败 → clearAuth + redirect 跳登录，抛原 401 错误', async () => {
    const mod = freshInstance(calls)
    mod.setAuthStoreGetter(() => ({
      accessToken: 'tok-a',
      refreshAccessToken: async () => {
        throw new Error('refresh boom')
      },
      clearAuth: calls.clearAuth,
      hasToken: true,
    }))
    ;(mod.default as unknown as { defaults: { adapter: unknown } }).defaults.adapter = (async (config) => {
      throw new axios.AxiosError('401', 'ERR_BAD_REQUEST', config, null, {
        data: { code: 10201, message: '令牌已过期', data: null },
        status: 401,
        statusText: 'UNAUTHORIZED',
        headers: {},
        config: config as never,
      })
    }) as AxiosAdapter

    await expect(mod.http.get('/v1/users/u1')).rejects.toMatchObject({ code: 10201 })
    expect(calls.clearAuth).toHaveBeenCalledTimes(1)
    expect(calls.redirect).toHaveBeenCalledTimes(1)
  })

  it('信封 10201 @ HTTP 200 → 同样走刷新重放（不再静默丢 401）', async () => {
    const mod = freshInstance(calls)
    let once = true
    ;(mod.default as unknown as { defaults: { adapter: unknown } }).defaults.adapter = (async () => {
      if (once) {
        once = false
        return ok({ code: 10201, message: '令牌已过期', data: null }) as never
      }
      return ok({ code: 0, message: 'ok', data: { v: 1 } }) as never
    }) as AxiosAdapter

    const data = await mod.http.get('/v1/users/u1')
    expect(data).toEqual({ v: 1 })
    expect(calls.clearAuth).not.toHaveBeenCalled()
  })

  it('code=0 且 data=null → 正常返回 null（信封解构不炸）', async () => {
    const mod = freshInstance(calls)
    ;(mod.default as unknown as { defaults: { adapter: unknown } }).defaults.adapter = (async () =>
      ok({ code: 0, message: 'ok', data: null })) as AxiosAdapter
    expect(await mod.http.get('/v1/health')).toBeNull()
  })

  it('非信封响应透传（actuator 等原始 JSON）', async () => {
    const mod = freshInstance(calls)
    ;(mod.default as unknown as { defaults: { adapter: unknown } }).defaults.adapter = (async () =>
      ok({ status: 'UP' })) as AxiosAdapter
    const r = await mod.axiosInstance.get('/actuator/health')
    expect(r.data).toEqual({ status: 'UP' })
  })

  it('写请求 401 重放保留首次的 Idempotency-Key', async () => {
    const mod = freshInstance(calls)
    const keys: (string | undefined)[] = []
    let once = true
    ;(mod.default as unknown as { defaults: { adapter: unknown } }).defaults.adapter = (async (config) => {
      keys.push(config.headers?.['Idempotency-Key'])
      if (once) {
        once = false
        throw new axios.AxiosError('401', 'ERR', config, null, {
          data: { code: 10200, message: 'x', data: null },
          status: 401,
          statusText: 'U',
          headers: {},
          config: config as never,
        })
      }
      return ok({ code: 0, message: 'ok', data: null }) as never
    }) as AxiosAdapter

    await mod.http.post('/v1/accounts', { name: 'x' })
    expect(keys).toHaveLength(2)
    expect(keys[0]).toBeTruthy()
    expect(keys[1]).toBe(keys[0]) // 重放未换 key
  })

  it('非 102xx 业务错误不触发刷新（直接抛 ApiError）', async () => {
    const mod = freshInstance(calls)
    ;(mod.default as unknown as { defaults: { adapter: unknown } }).defaults.adapter = (async () =>
      ok({ code: 10400, message: '用户不存在', data: null })) as AxiosAdapter
    await expect(mod.http.get('/v1/users/404')).rejects.toBeInstanceOf(ApiError)
    expect(calls.clearAuth).not.toHaveBeenCalled()
  })
})

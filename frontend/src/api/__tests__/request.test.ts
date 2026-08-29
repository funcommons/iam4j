import { describe, expect, it, vi, beforeEach, afterEach } from 'vitest'
import request, { http, setUserStoreGetter } from '@/api/request'
import { ApiError } from '@/api/errorCodes'
import { AxiosError, type AxiosResponse } from 'axios'
import { TRACE_ID_STORAGE_KEY } from '@/utils/trace'

// request.ts 拦截器行为 — 网络层用自定义 axios adapter 打桩（不 mock 拦截器本身）
vi.mock('@/router', () => ({
  default: {
    hasRoute: () => true,
    getRoutes: () => [{ path: '/login' }],
    currentRoute: { value: { path: '/console/app/users', fullPath: '/console/app/users' } },
    push: vi.fn(),
  },
}))
import router from '@/router'

type Envelope = { code: number; message?: string; data?: unknown; error?: unknown; trace_id?: string }

const seen: any[] = []

function installAdapter(responder: (config: any) => any, opts?: { status?: number; headers?: Record<string, string> }) {
  request.defaults.adapter = async (config: any) => {
    seen.push(config)
    const body = await responder(config)
    return {
      data: body,
      status: opts?.status ?? 200,
      statusText: 'OK',
      headers: opts?.headers ?? {},
      config,
    }
  }
}

// eslint 只扫 *.vue — 测试文件以 any 收口（Promise<unknown>.catch 联合退化问题）
const asErr = (e: unknown): any => e as ApiError

const store = { accessToken: 'tok-1', hasToken: true, clearAuth: vi.fn() }

beforeEach(() => {
  seen.length = 0
  store.clearAuth.mockClear()
  ;(router.push as ReturnType<typeof vi.fn>).mockClear()
  setUserStoreGetter(() => store)
  sessionStorage.clear()
})

afterEach(() => {
  setUserStoreGetter(null)
})

describe('request 请求拦截器', () => {
  it('写操作注入 Idempotency-Key + X-Trace-Id + json Content-Type', async () => {
    installAdapter(() => ({ code: 0, data: null }))
    await http.post('/api/v1/users', { nickname: 'a' })
    const cfg = seen[0]
    expect(cfg.headers.get('Idempotency-Key')).toBeTruthy()
    expect(cfg.headers.get('X-Trace-Id')).toBeTruthy()
    expect(cfg.headers.get('Content-Type')).toContain('application/json')
  })

  it('GET 不注入 Idempotency-Key', async () => {
    installAdapter(() => ({ code: 0, data: null }))
    await http.get('/api/v1/users/1')
    expect(seen[0].headers.get('Idempotency-Key')).toBeUndefined()
  })

  it('有 token 注入 Bearer；公开端点 login 不注入', async () => {
    installAdapter(() => ({ code: 0, data: null }))
    await http.get('/api/v1/users/1')
    expect(seen[0].headers.get('Authorization')).toBe('Bearer tok-1')

    seen.length = 0
    await http.post('/api/v1/auth/login', { operator_key: 'k' })
    expect(seen[0].headers.get('Authorization')).toBeUndefined()
  })

  it('FormData 删除 Content-Type（让 axios 自动带 boundary）', async () => {
    installAdapter(() => ({ code: 0, data: null }))
    const fd = new FormData()
    fd.append('f', 'v')
    await http.post('/api/v1/upload', fd)
    // 拦截器已删 json 默认头；axios defaults 随后补 urlencoded，绝不能是 application/json
    expect(String(seen[0].headers.get('Content-Type'))).not.toContain('application/json')
  })
})

describe('request 响应拦截器 — 信封', () => {
  it('code=0 解包 data.data；data 为 null 时解析为 null', async () => {
    installAdapter(() => ({ code: 0, data: { user_id: '1' } }))
    await expect(http.get('/api/v1/users/1')).resolves.toEqual({ user_id: '1' })

    installAdapter(() => ({ code: 0, data: null }))
    await expect(http.get('/api/v1/users/1')).resolves.toBeNull()
  })

  it('无 code 字段的裸数据原样返回', async () => {
    installAdapter(() => ({ hello: 'world' }))
    await expect(http.get('/api/v1/anything')).resolves.toEqual({ hello: 'world' })
  })

  it('业务错误 → ApiError（details 字段级映射；非数组 error 无 details）', async () => {
    installAdapter(() => ({
      code: 10102,
      message: '手机号格式不正确',
      error: [
        { field: 'phone', code: 'FORMAT_INVALID', message: '手机号格式不正确', rejectedValue: '123' },
        null,
        { message: 42 },
      ],
    }))
    const err: ApiError = await http.post('/api/v1/users', {}).then(() => { throw new Error('expected rejection') }, asErr)
    expect(err).toBeInstanceOf(ApiError)
    expect(err.code).toBe(10102)
    expect(err.message).toBe('手机号格式不正确')
    expect(err.details!).toHaveLength(1)
    expect(err.details![0]).toEqual({
      field: 'phone', code: 'FORMAT_INVALID', message: '手机号格式不正确', rejectedValue: '123',
    })

    installAdapter(() => ({ code: 10402, message: '冲突', error: 'not-array' }))
    const err2: ApiError = await http.post('/api/v1/x', {}).then(() => { throw new Error('expected rejection') }, asErr)
    expect(err2.details).toBeUndefined()
  })

  it('silent:true → ApiError.silent 置位', async () => {
    installAdapter(() => ({ code: 10900, message: 'boom' }))
    const err: ApiError = await http.get('/api/v1/x', undefined, { silent: true }).then(() => { throw new Error('expected rejection') }, asErr)
    expect(err.silent).toBe(true)
  })

  it('102xx 认证段（HTTP 200）→ clearAuth + 跳登录（带 redirect）+ silent', async () => {
    installAdapter(() => ({ code: 10201, message: '登录已过期', data: null }))
    await http.get('/api/v1/users/1').catch(() => {})
    expect(store.clearAuth).toHaveBeenCalledTimes(1)
    expect(router.push).toHaveBeenCalledWith({ path: '/login', query: { redirect: '/console/app/users' } })
  })

  it('trace_id 回写：优先响应头，缺头用 body.trace_id', async () => {
    installAdapter(() => ({ code: 0, data: null }), { headers: { 'X-Trace-Id': 'from-header' } })
    await http.get('/api/v1/x')
    expect(sessionStorage.getItem(TRACE_ID_STORAGE_KEY)).toBe('from-header')

    installAdapter(() => ({ code: 0, data: null, trace_id: 'from-body' }))
    await http.get('/api/v1/x')
    expect(sessionStorage.getItem(TRACE_ID_STORAGE_KEY)).toBe('from-body')
  })
})

describe('request 响应拦截器 — HTTP 错误', () => {
  function rejectWith(status: number, body: Envelope | null) {
    // 自定义 adapter 直接 resolve 会绕过 axios settle 状态校验（500 也会走成功拦截器），
    // 因此按 settle 语义 reject 携带 response 的 AxiosError
    request.defaults.adapter = async (config: any) => {
      seen.push(config)
      const response: AxiosResponse = { data: body, status, statusText: 'ERR', headers: {}, config }
      throw new AxiosError('Request failed', AxiosError.ERR_BAD_REQUEST, config, null, response)
    }
  }

  it('500：message 取 body.message，ApiError.status=500', async () => {
    rejectWith(500, { code: 10900, message: '系统内部错误' })
    const err: ApiError = await http.get('/api/v1/x').then(() => { throw new Error('expected rejection') }, asErr)
    expect(err.status).toBe(500)
    expect(err.message).toBe('系统内部错误')
  })

  it('401：clearAuth + 跳登录 + 未登录态不清但仍跳转', async () => {
    rejectWith(401, { code: 10201, message: 'x' })
    const err: ApiError = await http.get('/api/v1/x').then(() => { throw new Error('expected rejection') }, asErr)
    expect(err.status).toBe(401)
    expect(store.clearAuth).toHaveBeenCalledTimes(1)
    expect(router.push).toHaveBeenCalledWith({ path: '/login', query: { redirect: '/console/app/users' } })
  })

  it('400：body 无 message 时落回默认文案', async () => {
    rejectWith(400, { code: 10101 })
    const err: ApiError = await http.get('/api/v1/x').then(() => { throw new Error('expected rejection') }, asErr)
    expect(err.status).toBe(400)
    expect(err.message).not.toBe('')
  })

  it('超时 ECONNABORTED → ApiError(0, timeout)', async () => {
    request.defaults.adapter = (config: any) => {
      seen.push(config)
      const e = Object.assign(new Error('timeout of 30000ms exceeded'), { code: 'ECONNABORTED', config })
      return Promise.reject(e)
    }
    const err: ApiError = await http.get('/api/v1/x', undefined, { silent: true }).then(() => { throw new Error('expected rejection') }, asErr)
    expect(err.code).toBe(0)
    expect(err.silent).toBe(true)
  })

  it('网络错误（无 response 无 code）→ ApiError(0, network)', async () => {
    request.defaults.adapter = (config: any) => {
      seen.push(config)
      return Promise.reject(Object.assign(new Error('getaddrinfo ENOTFOUND'), { config }))
    }
    const err: ApiError = await http.get('/api/v1/x').then(() => { throw new Error('expected rejection') }, asErr)
    expect(err.code).toBe(0)
  })
})

/**
 * 统一请求层 — 复刻 benefit4j 模式：
 *  - 6 字段信封解构（code != 0 抛 ApiError，带 error[]/trace_id）
 *  - X-Trace-Id 注入（utils/trace）
 *  - Authorization Bearer 自动注入（白名单除外）
 *  - 401 单飞刷新（并发只发一次）+ 原请求重放（HTTP 401 与信封 102xx 双路径）
 *  - 写方法自动注入 Idempotency-Key（重放保留首次的 key，framework4j-idempotency 语义）
 *  - 读取 X-Token-Expire-At 剩余秒数，< 300s 静默续期
 *  - 刷新失败 → clearAuth + 跳登录（带 redirect 回跳）
 */
import axios, { type AxiosError, type AxiosInstance, type AxiosResponse, type InternalAxiosRequestConfig } from 'axios'
import { v4 as uuidv4 } from 'uuid'
import { ApiError, HTTP_STATUS } from '@/api/errorCodes'
import type { ApiFieldError } from '@/api/errorCodes'
import { getOrCreateTraceId } from '@/utils/trace'

const BASE_URL = '/api'
const TIMEOUT = 30000
const WRITE_METHODS = new Set(['post', 'put', 'patch', 'delete'])
const REFRESH_THRESHOLD_SECONDS = 300

/** 不注入 Bearer、不触发 401 刷新的公开路径 */
const AUTH_PUBLIC_PATHS = new Set(['/v1/auth/login'])

export interface Envelope<T> {
  code: number
  message: string
  data: T | null
  error?: ApiFieldError[] | null
  trace_id?: string
  timestamp?: number
}

/** userStore 懒注入（避免 store↔api 循环依赖） */
export interface AuthStoreLike {
  accessToken: string
  refreshAccessToken: () => Promise<string>
  clearAuth: () => void
  hasToken: boolean
}
let authStoreGetter: (() => AuthStoreLike | null) | null = null
export function setAuthStoreGetter(getter: () => AuthStoreLike | null) {
  authStoreGetter = getter
}

/** 路由跳转懒注入（request.ts 不静态 import router，避免环）；回调自行读取当前路径 */
let redirectToLogin: (() => void) | null = null
export function setRedirectToLogin(fn: () => void) {
  redirectToLogin = fn
}

function kickToLogin() {
  authStoreGetter?.()?.clearAuth()
  redirectToLogin?.()
}

/** 401 刷新单飞锁 */
let refreshPromise: Promise<string> | null = null
function refreshSingleFlight(): Promise<string> {
  const store = authStoreGetter?.()
  if (!store || !store.hasToken) return Promise.reject(new ApiError(10200, '未登录'))
  if (!refreshPromise) {
    refreshPromise = store.refreshAccessToken().finally(() => {
      refreshPromise = null
    })
  }
  return refreshPromise
}

const request: AxiosInstance = axios.create({
  baseURL: BASE_URL,
  timeout: TIMEOUT,
  headers: { 'Content-Type': 'application/json' },
})

request.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  config.headers.set('X-Trace-Id', getOrCreateTraceId())
  const path = (config.url ?? '').split('?')[0]
  const store = authStoreGetter?.()
  if (store?.accessToken && !AUTH_PUBLIC_PATHS.has(path)) {
    config.headers.set('Authorization', `Bearer ${store.accessToken}`)
  }
  if (WRITE_METHODS.has(config.method ?? '') && !config.headers.get('Idempotency-Key')) {
    config.headers.set('Idempotency-Key', uuidv4())
  }
  return config
})

/** 从信封/HTTP 错误构造 ApiError */
function toApiError(envelope: Partial<Envelope<unknown>> | undefined, httpStatus: number, axiosMessage: string): ApiError {
  const code = envelope?.code ?? (httpStatus === HTTP_STATUS.UNAUTHORIZED ? 10200 : httpStatus === HTTP_STATUS.FORBIDDEN ? 10300 : 10001)
  const message = envelope?.message || axiosMessage || '请求失败'
  return new ApiError(code, message, {
    httpStatus,
    fieldErrors: envelope?.error ?? [],
    traceId: envelope?.trace_id,
  })
}

/** 公共：需要时单飞刷新并重放原请求（仅一次）。刷新失败清凭证 + 跳登录，抛原错误。 */
async function refreshAndReplay<T>(original: InternalAxiosRequestConfig, apiError: ApiError): Promise<AxiosResponse<T>> {
  const retried = original as InternalAxiosRequestConfig & { _retried?: boolean }
  const path = (retried.url ?? '').split('?')[0]
  if (AUTH_PUBLIC_PATHS.has(path)) {
    // 公开端点（如登录失败 10204）不是会话过期，不清凭证不跳转
    throw apiError
  }
  if (retried._retried || !authStoreGetter?.()?.hasToken) {
    kickToLogin()
    throw apiError
  }
  retried._retried = true
  try {
    await refreshSingleFlight()
  } catch {
    kickToLogin()
    throw apiError
  }
  return request<T>(retried)
}

request.interceptors.response.use(
  async (resp) => {
    const env = resp.data as Envelope<unknown>
    // 非信封响应（如 actuator）直接透传
    if (env === null || typeof env !== 'object' || typeof (env as Envelope<unknown>).code !== 'number') {
      return resp
    }
    if (env.code !== 0) {
      const apiError = toApiError(env, resp.status, '')
      // HTTP 200 信封里的 102xx（后端 GlobalExceptionHandler 模式）同样走刷新重放
      if (apiError.isAuthError) {
        return refreshAndReplay(resp.config, apiError)
      }
      throw apiError
    }
    // X-Token-Expire-At 主动续期（剩余 < 5min 后台刷新，不阻塞本次响应）
    maybeSilentRefresh(resp.headers?.['x-token-expire-at'])
    return { ...resp, data: env.data }
  },
  async (error: AxiosError<Envelope<unknown>>) => {
    const status = error.response?.status ?? 0
    const env = error.response?.data
    const apiError = toApiError(env, status, error.message)

    // HTTP 401 或信封 102xx → 单飞刷新后重放一次
    const original = error.config as InternalAxiosRequestConfig | undefined
    if (original && (status === HTTP_STATUS.UNAUTHORIZED || apiError.isAuthError)) {
      return refreshAndReplay(original, apiError)
    }
    if (status === HTTP_STATUS.UNAUTHORIZED || apiError.isAuthError) {
      kickToLogin()
    }
    throw apiError
  },
)

let silentRefreshInFlight = false
function maybeSilentRefresh(expireAtHeader: unknown) {
  const remain = Number(expireAtHeader)
  if (!Number.isFinite(remain) || remain >= REFRESH_THRESHOLD_SECONDS || silentRefreshInFlight) return
  const store = authStoreGetter?.()
  if (!store?.accessToken) return
  silentRefreshInFlight = true
  refreshSingleFlight()
    .catch(() => kickToLogin())
    .finally(() => {
      silentRefreshInFlight = false
    })
}

/** 业务 API 使用的轻量 http（信封已解构，data 直接返回） */
export const http = {
  async get<T>(url: string, params?: Record<string, unknown>): Promise<T> {
    const r = await request.get<T>(url, { params })
    return r.data
  },
  async post<T>(url: string, body?: unknown): Promise<T> {
    const r = await request.post<T>(url, body ?? {})
    return r.data
  },
  async patch<T>(url: string, body?: unknown): Promise<T> {
    const r = await request.patch<T>(url, body ?? {})
    return r.data
  },
  async delete<T>(url: string, body?: unknown): Promise<T> {
    const r = await request.delete<T>(url, { data: body })
    return r.data
  },
}

export { request as axiosInstance, refreshSingleFlight }
export default request

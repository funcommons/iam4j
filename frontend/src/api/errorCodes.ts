/**
 * framework4j ApiCode 段位 → 文案/处理策略。
 * 0 成功 | 10xxx 系统 | 101xx 参数 | 102xx 认证 | 103xx 权限 | 104xx 资源 | 105xx 流量 | 106xx 业务
 */
export const HTTP_STATUS = {
  UNAUTHORIZED: 401,
  FORBIDDEN: 403,
} as const

/** 信封字段级错误（101xx 参数校验时 error[] 非空） */
export interface ApiFieldError {
  field?: string
  message?: string
}

/** 解析后的业务错误（信封 code != 0 或 HTTP 4xx/5xx） */
export class ApiError extends Error {
  readonly code: number
  readonly httpStatus?: number
  readonly fieldErrors: ApiFieldError[]
  readonly traceId?: string

  constructor(code: number, message: string, opts: { httpStatus?: number; fieldErrors?: ApiFieldError[]; traceId?: string } = {}) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.httpStatus = opts.httpStatus
    this.fieldErrors = opts.fieldErrors ?? []
    this.traceId = opts.traceId
  }

  /** 401 类：需要刷新 token 或跳登录 */
  get isAuthError(): boolean {
    return this.code >= 10200 && this.code < 10300
  }

  /** 403 类：无权限（v1.4.1 角色校验 fail-closed 也走 10300） */
  get isForbidden(): boolean {
    return this.code >= 10300 && this.code < 10400
  }
}

/** 已知错误码文案（message 为兜底显示原文）。 */
const CODE_MESSAGES: Record<number, string> = {
  0: '操作成功',
  10001: '系统繁忙，请稍后重试',
  10100: '请求参数错误',
  10200: '未登录或令牌缺失',
  10201: '令牌已过期',
  10202: '令牌无效',
  10300: '没有操作权限',
  10400: '资源不存在',
  10401: '数据已存在（唯一冲突）',
  10402: '当前状态不允许此操作',
  10500: '操作过于频繁，请稍后再试',
  10501: '请勿重复提交',
}

export function messageForCode(code: number, fallback?: string): string {
  return CODE_MESSAGES[code] ?? fallback ?? `请求失败（code=${code}）`
}

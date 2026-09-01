import { http } from './request'
import type { LoginResultVO } from './types'

const BASE = '/api/v1/auth'

export interface LoginPayload {
  operator_key: string
}

/**
 * 操作员登录（POST /v1/auth/login，公开端点，无需 token）。
 *
 * P0 安全语义：角色由 iami_operator 凭证服务端固定，
 * 旧版请求体 `roles` 字段已被后端忽略，不再提交。
 */
export function login(payload: LoginPayload): Promise<LoginResultVO> {
  return http.post<LoginResultVO>(`${BASE}/login`, payload)
}

/** R3 刷新令牌轮换（POST /v1/auth/refresh，公开端点） */
export function refresh(refresh_token: string): Promise<LoginResultVO> {
  return http.post<LoginResultVO>(`${BASE}/refresh`, { refresh_token })
}

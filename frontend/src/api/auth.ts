import { http } from './request'
import type { LoginResultVO } from './types'

const BASE = '/api/v1/auth'

export interface LoginPayload {
  operator_key: string
  /** 申请角色；缺省后端给 PLATFORM_ADMIN。可选值见 ALLOWED_ROLES */
  roles?: string[]
}

/** 操作员登录（POST /v1/auth/login，公开端点，无需 token） */
export function login(payload: LoginPayload): Promise<LoginResultVO> {
  return http.post<LoginResultVO>(`${BASE}/login`, payload)
}

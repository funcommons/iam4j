import { http } from './request'
import type { LoginResultVO } from './types'

const BASE = '/v1/auth'

export interface LoginPayload {
  operator_key: string
  roles?: string[]
}

export function login(payload: LoginPayload): Promise<LoginResultVO> {
  return http.post<LoginResultVO>(`${BASE}/login`, payload)
}

import { http } from './request'
import type { PageVo, RealNameDto } from './types'

export function getPersonalRealName(userId: string): Promise<RealNameDto> {
  return http.get<RealNameDto>(`/v1/users/${encodeURIComponent(userId)}/real-name`)
}

export function getAccountRealName(accountId: string): Promise<RealNameDto> {
  return http.get<RealNameDto>(`/v1/accounts/${encodeURIComponent(accountId)}/real-name`)
}

export interface RealNameLogVo {
  log_id?: string
  action?: string
  status?: string
  operator_id?: string
  created_at?: string
}

export function listRealNameLogs(accountId: string, page = 1, size = 20): Promise<PageVo<RealNameLogVo>> {
  return http.get<PageVo<RealNameLogVo>>(`/v1/accounts/${encodeURIComponent(accountId)}/real-name/logs`, { page, size })
}

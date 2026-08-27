import { http } from './request'
import type { PageVo } from './types'

/** GET /v1/audit/logs 支持的来源（与后端 AuditLogDto.SOURCES 对齐） */
export const AUDIT_SOURCES = ['ACCOUNT', 'REALNAME', 'MEMBERSHIP', 'PLATFORM', 'CONSOLE'] as const

export type AuditSource = (typeof AUDIT_SOURCES)[number]

/** 统一审计条目（IamAuditController，SNAKE_CASE） */
export interface AuditLogVo {
  source: string
  action: string
  target_id: string
  actor_id: string
  summary: string
  trace_id: string
  created_at: string
}

/** 带索引签名以直接透传 http.get params */
export interface AuditLogQueryParams {
  [key: string]: unknown
  source?: string
  action?: string
  actor?: number | string
  from?: string
  to?: string
  page?: number
  size?: number
}

/**
 * 统一审计查询（SUPER_ADMIN / PLATFORM_ADMIN；ACCOUNT_ADMIN 会 403）。
 * params 为空值字段会被后端按"不过滤"处理，调用方自行省略空串。
 */
export function listAuditLogs(params: AuditLogQueryParams): Promise<PageVo<AuditLogVo>> {
  return http.get('/api/v1/audit/logs', params)
}

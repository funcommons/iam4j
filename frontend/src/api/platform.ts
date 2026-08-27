import { http } from './request'
import type { PageVo, PlatformAdminDto, PlatformAuditLogDto, PlatformDto } from './types'

const ADMIN_BASE = '/api/v1/admin/third-party-platforms'

export interface CreatePlatformPayload {
  platform_type: string
  platform_name: string
  icon_url?: string
  bind_count_limit?: number
  sort_order?: number
  remark?: string
}

/** PLAT-001 可用平台列表（面向终端用户，无管理字段） */
export function listActivePlatforms(): Promise<PlatformDto[]> {
  return http.get<PlatformDto[]>('/api/v1/third-party-platforms')
}

/** PLAT-002 按类型查询 */
export function getPlatformByType(platformType: string): Promise<PlatformDto> {
  return http.get<PlatformDto>(`/api/v1/third-party-platforms/${encodeURIComponent(platformType)}`)
}

/** PLAT-003 管理侧分页（需 PLATFORM_ADMIN）；keyword LIKE type/名称 */
export function adminListPlatforms(page = 1, size = 20, keyword?: string): Promise<PageVo<PlatformAdminDto>> {
  return http.get<PageVo<PlatformAdminDto>>(ADMIN_BASE, { page, size, keyword: keyword || undefined })
}

/** PLAT-004 创建平台（需 PLATFORM_ADMIN） */
export function createPlatform(payload: CreatePlatformPayload): Promise<PlatformAdminDto> {
  return http.post<PlatformAdminDto>(ADMIN_BASE, payload)
}

/** PLAT-005 更新平台 */
export function updatePlatform(
  platformId: string,
  payload: Partial<Omit<CreatePlatformPayload, 'platform_type'>>,
): Promise<PlatformAdminDto> {
  return http.patch<PlatformAdminDto>(`${ADMIN_BASE}/${encodeURIComponent(platformId)}`, payload)
}

/** PLAT-006 上/下架（需 PLATFORM_ADMIN）；后端期望 action: ACTIVATE | DEACTIVATE */
export function togglePlatform(platformId: string, active: boolean): Promise<PlatformAdminDto> {
  return http.patch<PlatformAdminDto>(`${ADMIN_BASE}/${encodeURIComponent(platformId)}/status`, {
    action: active ? 'ACTIVATE' : 'DEACTIVATE',
  })
}

/**
 * PLAT-007 平台审计日志。
 * 注意: query 走 @ModelAttribute 绑定（不走 Jackson snake），参数名为 camelCase platformId（实测核对）。
 */
export function listPlatformAuditLogs(page = 1, size = 20, platformId?: string): Promise<PageVo<PlatformAuditLogDto>> {
  return http.get<PageVo<PlatformAuditLogDto>>(`${ADMIN_BASE}/audit-logs`, {
    page,
    size,
    platformId: platformId || undefined,
  })
}

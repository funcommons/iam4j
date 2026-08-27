import { http } from './request'
import type { PageVo, PlatformAdminDto } from './types'

const BASE = '/v1/admin/third-party-platforms'

export interface CreatePlatformPayload {
  platform_type: string
  platform_name: string
  icon_url?: string
  bind_count_limit?: number
  sort_order?: number
  remark?: string
}

/** PLAT-003 管理侧分页（需 PLATFORM_ADMIN，v1.4.1 角色校验）；keyword LIKE type/名称 */
export function adminListPlatforms(page = 1, size = 20, keyword?: string): Promise<PageVo<PlatformAdminDto>> {
  return http.get<PageVo<PlatformAdminDto>>(BASE, { page, size, keyword })
}

export function createPlatform(payload: CreatePlatformPayload): Promise<PlatformAdminDto> {
  return http.post<PlatformAdminDto>(BASE, payload)
}

export function togglePlatform(platformId: string, active: boolean): Promise<PlatformAdminDto> {
  // 后端 ChangePlatformStatusRequest 期望 action: ACTIVATE | DEACTIVATE
  return http.patch<PlatformAdminDto>(`${BASE}/${encodeURIComponent(platformId)}/status`, {
    action: active ? 'ACTIVATE' : 'DEACTIVATE',
  })
}

import { http } from './request'
import type { AccountAdminDto, PageVo } from './types'

const BASE = '/v1/accounts'

export function createEnterpriseAccount(name: string): Promise<AccountAdminDto> {
  return http.post<AccountAdminDto>(BASE, { name, type: 'ENTERPRISE' })
}

export function getAccount(accountId: string): Promise<AccountAdminDto> {
  return http.get<AccountAdminDto>(`${BASE}/${encodeURIComponent(accountId)}`)
}

/** ACCT-006 管理侧分页查询（需 PLATFORM_ADMIN） */
export function adminListAccounts(page = 1, size = 20): Promise<PageVo<AccountAdminDto>> {
  return http.get<PageVo<AccountAdminDto>>(`${BASE}/admin/list`, { page, size })
}

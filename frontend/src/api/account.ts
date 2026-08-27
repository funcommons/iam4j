import { http } from './request'
import type {
  AccountAddressDto,
  AccountAdminDto,
  AccountChangeLogDto,
  AccountTagDto,
  PageVo,
} from './types'

const BASE = '/api/v1/accounts'

function withId(accountId: string): string {
  return `${BASE}/${encodeURIComponent(accountId)}`
}

/** ACCT-001 创建账户（后端仅接受 type=ENTERPRISE；PERSONAL 由 USER-001 自动创建） */
export function createAccount(name: string, type: 'ENTERPRISE' = 'ENTERPRISE'): Promise<AccountAdminDto> {
  return http.post<AccountAdminDto>(BASE, { name, type })
}

/** ACCT-002 查询账户 */
export function getAccount(accountId: string): Promise<AccountAdminDto> {
  return http.get<AccountAdminDto>(withId(accountId))
}

/** ACCT-003 更新账户（需 ACCOUNT_ADMIN） */
export function updateAccount(accountId: string, payload: { name?: string }): Promise<AccountAdminDto> {
  return http.patch<AccountAdminDto>(withId(accountId), payload)
}

/** ACCT-004 个人账户升级为企业账户（需 ACCOUNT_ADMIN） */
export function upgradeToEnterprise(accountId: string): Promise<AccountAdminDto> {
  return http.post<AccountAdminDto>(`${withId(accountId)}/upgrade-to-enterprise`)
}

/**
 * ACCT-007 账户状态变更（需 PLATFORM_ADMIN）。
 * 后端 ChangeAccountStatusRequest: { status: ACTIVE|FROZEN|CANCELLED, reason }（实测核对）。
 */
export function changeAccountStatus(
  accountId: string,
  status: 'ACTIVE' | 'FROZEN' | 'CANCELLED',
  reason?: string,
): Promise<AccountAdminDto> {
  return http.patch<AccountAdminDto>(`${withId(accountId)}/status`, { status, reason: reason ?? '' })
}

/** ACCT-005 账户变更日志 */
export function listAccountChangeLogs(accountId: string, page = 1, size = 20): Promise<PageVo<AccountChangeLogDto>> {
  return http.get<PageVo<AccountChangeLogDto>>(`${withId(accountId)}/change-logs`, { page, size })
}

// ============ 地址簿（实测字段: recipient/province/city/district/street/detail/postal_code/contact_phone/is_default） ============

export interface AddressPayload {
  recipient: string
  contact_phone: string
  province?: string
  city?: string
  district?: string
  street?: string
  detail?: string
  postal_code?: string
  is_default?: boolean
}

/** ACCT-009 地址列表 */
export function listAddresses(accountId: string): Promise<AccountAddressDto[]> {
  return http.get<AccountAddressDto[]>(`${withId(accountId)}/addresses`)
}

/** ACCT-010 新增地址（需 ACCOUNT_ADMIN） */
export function addAddress(accountId: string, payload: AddressPayload): Promise<AccountAddressDto> {
  return http.post<AccountAddressDto>(`${withId(accountId)}/addresses`, payload)
}

/** ACCT-011 更新地址 */
export function updateAddress(
  accountId: string,
  addressId: string,
  payload: Partial<AddressPayload>,
): Promise<AccountAddressDto> {
  return http.patch<AccountAddressDto>(
    `${withId(accountId)}/addresses/${encodeURIComponent(addressId)}`,
    payload,
  )
}

/** ACCT-012 删除地址 */
export function deleteAddress(accountId: string, addressId: string): Promise<void> {
  return http.delete<void>(`${withId(accountId)}/addresses/${encodeURIComponent(addressId)}`)
}

// ============ 标签 ============

/** ACCT-013 标签列表 */
export function listAccountTags(accountId: string): Promise<AccountTagDto[]> {
  return http.get<AccountTagDto[]>(`${withId(accountId)}/tags`)
}

/** ACCT-014 设置标签（需 ACCOUNT_ADMIN）。{ tagIds } 为字典标签 id 全量覆盖（实测核对） */
export function setAccountTags(accountId: string, tagIds: number[]): Promise<AccountTagDto[]> {
  return http.put<AccountTagDto[]>(`${withId(accountId)}/tags`, { tagIds })
}

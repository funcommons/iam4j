import { http } from './request'
import type {
  AccountRealNameDto,
  PageVo,
  RealNameChangeDto,
  RealNameLogVo,
  UserRealNameDetailDto,
} from './types'

function u(userId: string): string {
  return `/api/v1/users/${encodeURIComponent(userId)}`
}

function a(accountId: string): string {
  return `/api/v1/accounts/${encodeURIComponent(accountId)}`
}

// ============ 个人实名（查询侧） ============

/** REALNAME-002 个人实名详情 */
export function getPersonalRealName(userId: string): Promise<UserRealNameDetailDto> {
  return http.get<UserRealNameDetailDto>(`${u(userId)}/real-name`)
}

/** 个人实名日志 */
export function listPersonalRealNameLogs(userId: string, page = 1, size = 20): Promise<PageVo<RealNameLogVo>> {
  return http.get<PageVo<RealNameLogVo>>(`${u(userId)}/real-name/logs`, { page, size })
}

// ============ 企业实名（查询侧） ============

/** REALNAME-005 企业实名详情 */
export function getAccountRealName(accountId: string): Promise<AccountRealNameDto> {
  return http.get<AccountRealNameDto>(`${a(accountId)}/real-name`)
}

/** 企业实名日志 */
export function listAccountRealNameLogs(accountId: string, page = 1, size = 20): Promise<PageVo<RealNameLogVo>> {
  return http.get<PageVo<RealNameLogVo>>(`${a(accountId)}/real-name/logs`, { page, size })
}

// ============ 企业实名变更单（REALNAME-006~010） ============

/** REALNAME-007 变更单列表 */
export function listRealNameChanges(
  accountId: string,
  page = 1,
  size = 20,
): Promise<PageVo<RealNameChangeDto>> {
  return http.get<PageVo<RealNameChangeDto>>(`${a(accountId)}/real-name/changes`, { page, size })
}

/** 变更单详情 */
export function getRealNameChange(accountId: string, changeId: string): Promise<RealNameChangeDto> {
  return http.get<RealNameChangeDto>(`${a(accountId)}/real-name/changes/${encodeURIComponent(changeId)}`)
}

/** REALNAME-009 用户确认变更单 */
export function confirmRealNameChange(accountId: string, changeId: string): Promise<RealNameChangeDto> {
  return http.post<RealNameChangeDto>(`${a(accountId)}/real-name/changes/${encodeURIComponent(changeId)}/confirm`)
}

/** REALNAME-010 平台审批通过（需 PLATFORM_ADMIN） */
export function approveRealNameChange(accountId: string, changeId: string): Promise<RealNameChangeDto> {
  return http.post<RealNameChangeDto>(`${a(accountId)}/real-name/changes/${encodeURIComponent(changeId)}/approve`)
}

/** REALNAME-010 平台驳回（需 PLATFORM_ADMIN） */
export function rejectRealNameChange(accountId: string, changeId: string, reason: string): Promise<RealNameChangeDto> {
  return http.post<RealNameChangeDto>(
    `${a(accountId)}/real-name/changes/${encodeURIComponent(changeId)}/reject`,
    { reason },
  )
}

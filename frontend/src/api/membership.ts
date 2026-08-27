import { http } from './request'
import type { MembershipDto, PageVo, RoleDto } from './types'

export function listRoles(accountId: string): Promise<RoleDto[]> {
  return http.get<RoleDto[]>(`/v1/accounts/${encodeURIComponent(accountId)}/roles`)
}

export function createRole(accountId: string, name: string, displayName?: string): Promise<RoleDto> {
  return http.post<RoleDto>(`/v1/accounts/${encodeURIComponent(accountId)}/roles`, { name, display_name: displayName ?? name })
}

export function pageMembers(
  accountId: string,
  params: { page?: number; size?: number; status?: string; role_id?: string } = {},
): Promise<PageVo<MembershipDto>> {
  return http.get<PageVo<MembershipDto>>(`/v1/accounts/${encodeURIComponent(accountId)}/members`, params)
}

export function inviteMember(accountId: string, userId: string, roleId: string, remark?: string): Promise<unknown> {
  return http.post(`/v1/accounts/${encodeURIComponent(accountId)}/invitations`, {
    user_id: userId,
    role_id: roleId,
    remark: remark ?? '',
  })
}

export function changeMemberStatus(
  accountId: string,
  userId: string,
  status: 'SUSPENDED' | 'ACTIVE',
  reason?: string,
): Promise<MembershipDto> {
  return http.patch<MembershipDto>(`/v1/accounts/${encodeURIComponent(accountId)}/members/${encodeURIComponent(userId)}/status`, {
    status,
    reason: reason ?? '',
  })
}

export function removeMember(accountId: string, userId: string, reason?: string): Promise<void> {
  return http.delete(`/v1/accounts/${encodeURIComponent(accountId)}/members/${encodeURIComponent(userId)}`, { reason: reason ?? '' })
}

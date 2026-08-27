import { http } from './request'
import type {
  BatchMembersResponse,
  InvitationDto,
  MembershipAuditLogDto,
  MembershipDto,
  MembershipTagDto,
  PageVo,
  RoleDto,
} from './types'

function a(accountId: string): string {
  return `/api/v1/accounts/${encodeURIComponent(accountId)}`
}

function au(accountId: string, userId: string): string {
  return `${a(accountId)}/members/${encodeURIComponent(userId)}`
}

// ============ 角色（MEMB-001~004） ============

/** MEMB-001 角色列表 */
export function listRoles(accountId: string): Promise<RoleDto[]> {
  return http.get<RoleDto[]>(`${a(accountId)}/roles`)
}

/** MEMB-002 创建角色（需 ACCOUNT_ADMIN）。实测: display_name 走 snake 映射 displayName */
export function createRole(accountId: string, name: string, displayName?: string): Promise<RoleDto> {
  return http.post<RoleDto>(`${a(accountId)}/roles`, { name, display_name: displayName ?? name })
}

/** MEMB-003 更新角色（实测: UpdateRoleRequest 仅 displayName/sortOrder，无 name） */
export function updateRole(accountId: string, roleId: string, payload: { display_name?: string; sort_order?: number }): Promise<RoleDto> {
  return http.patch<RoleDto>(`${a(accountId)}/roles/${encodeURIComponent(roleId)}`, payload)
}

/** MEMB-004 删除角色 */
export function deleteRole(accountId: string, roleId: string): Promise<void> {
  return http.delete<void>(`${a(accountId)}/roles/${encodeURIComponent(roleId)}`)
}

// ============ 邀请（MEMB-005~008） ============

/** MEMB-006 邀请成员（需 ACCOUNT_ADMIN）；重复邀请由后端唯一索引拦 10401 */
export function inviteMember(accountId: string, userId: string, roleId: string, remark?: string): Promise<InvitationDto> {
  return http.post<InvitationDto>(`${a(accountId)}/invitations`, {
    user_id: userId,
    role_id: roleId,
    remark: remark ?? '',
  })
}

/** MEMB-007 邀请列表 */
export function listInvitations(accountId: string): Promise<InvitationDto[]> {
  return http.get<InvitationDto[]>(`${a(accountId)}/invitations`)
}

/** MEMB-008a 接受邀请 */
export function acceptInvitation(invitationId: string): Promise<MembershipDto> {
  return http.post<MembershipDto>(`/api/v1/invitations/${encodeURIComponent(invitationId)}/accept`)
}

/** MEMB-008b 拒绝邀请 */
export function rejectInvitation(invitationId: string, reason?: string): Promise<MembershipDto> {
  return http.post<MembershipDto>(`/api/v1/invitations/${encodeURIComponent(invitationId)}/reject`, {
    reason: reason ?? '',
  })
}

// ============ 成员（MEMB-009~014） ============

export interface MemberPageQuery {
  page?: number
  size?: number
  status?: string
  role_id?: string
  [key: string]: unknown
}

/** MEMB-009 成员分页 */
export function pageMembers(accountId: string, params: MemberPageQuery = {}): Promise<PageVo<MembershipDto>> {
  return http.get<PageVo<MembershipDto>>(`${a(accountId)}/members`, params)
}

/** MEMB-010 成员详情 */
export function getMember(accountId: string, userId: string): Promise<MembershipDto> {
  return http.get<MembershipDto>(au(accountId, userId))
}

/** MEMB-011 变更成员角色（需 ACCOUNT_ADMIN） */
export function changeMemberRole(accountId: string, userId: string, roleId: string): Promise<MembershipDto> {
  return http.patch<MembershipDto>(`${au(accountId, userId)}/role`, { role_id: roleId })
}

/** MEMB-012 成员停用/恢复（需 ACCOUNT_ADMIN） */
export function changeMemberStatus(
  accountId: string,
  userId: string,
  status: 'SUSPENDED' | 'ACTIVE',
  reason?: string,
): Promise<MembershipDto> {
  return http.patch<MembershipDto>(`${au(accountId, userId)}/status`, { status, reason: reason ?? '' })
}

/** MEMB-013 移除成员（需 ACCOUNT_ADMIN；DELETE body { reason }，实测核对） */
export function removeMember(accountId: string, userId: string, reason?: string): Promise<void> {
  return http.delete<void>(au(accountId, userId), { data: { reason: reason ?? '' } })
}

/** MEMB-014 成员主动退出 */
export function leaveAccount(accountId: string, userId: string): Promise<MembershipDto> {
  return http.post<MembershipDto>(`${au(accountId, userId)}/leave`)
}

// ============ 审计 + 标签（MEMB-015~017） ============

/** MEMB-015 成员审计日志 */
export function listMemberAuditLogs(
  accountId: string,
  userId: string,
  page = 1,
  size = 20,
): Promise<PageVo<MembershipAuditLogDto>> {
  return http.get<PageVo<MembershipAuditLogDto>>(`${au(accountId, userId)}/audit`, { page, size })
}

/** MEMB-016 成员标签 */
export function getMembershipTags(membershipId: string): Promise<MembershipTagDto[]> {
  return http.get<MembershipTagDto[]>(`/api/v1/memberships/${encodeURIComponent(membershipId)}/tags`)
}

/** MEMB-017 设置成员标签（需 ACCOUNT_ADMIN） */
export function setMembershipTags(membershipId: string, tagIds: number[]): Promise<number[]> {
  return http.put<number[]>(`/api/v1/memberships/${encodeURIComponent(membershipId)}/tags`, { tagIds })
}

// ============ 批量（MEMB-018~021，部分成功语义，实测核对） ============

export interface BatchImportItem {
  /** 按手机号导入（不存在则自动建用户） */
  phone: string
  role_id: string
  remark?: string
}

/** MEMB-019 批量导入成员（需 ACCOUNT_ADMIN；{ members } 逐行事务，failures 带失败明细） */
export function batchImportMembers(accountId: string, members: BatchImportItem[]): Promise<BatchMembersResponse> {
  return http.post<BatchMembersResponse>(`${a(accountId)}/members/batch-import`, { members })
}

/** MEMB-020 批量移除成员 */
export function batchRemoveMembers(accountId: string, userIds: string[], reason?: string): Promise<BatchMembersResponse> {
  return http.post<BatchMembersResponse>(`${a(accountId)}/members/batch-remove`, { user_ids: userIds, reason: reason ?? '' })
}

/** MEMB-021 批量变更角色 */
export function batchChangeMemberRole(accountId: string, userIds: string[], roleId: string): Promise<BatchMembersResponse> {
  return http.patch<BatchMembersResponse>(`${a(accountId)}/members/batch-role`, { user_ids: userIds, role_id: roleId })
}

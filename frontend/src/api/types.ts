/**
 * iam4j 域类型 — 后端 Jackson SNAKE_CASE，字段一律 snake_case 声明。
 * 与 backend/iam4j-identity 各 Controller 的 DTO 对齐。
 */

// ============ 分页 ============

/** MyBatis-Plus IPage 序列化形态 */
export interface PageVo<T> {
  records: T[]
  total: number
  size: number
  current: number
  pages?: number
}

// ============ 认证 ============

/** POST /v1/auth/login 响应（IamAuthController，SNAKE_CASE） */
export interface LoginResultVO {
  access_token: string
  expires_in: number | string
  token_type: string
  roles: string[]
}

// ============ 用户域 ============

export type UserStatus = 'ACTIVE' | 'FROZEN' | 'CANCELLED'

export interface UserDto {
  user_id: string
  nickname: string
  phone_masked: string
  avatar_url?: string
  status: UserStatus
  default_account_id?: string
  created_at?: string
}

export interface UserPhoneDto {
  phone_id?: string
  user_id?: string
  phone_masked?: string
  is_primary?: boolean
  created_at?: string
}

export interface UserEmailDto {
  email_id?: string
  user_id?: string
  email_masked?: string
  is_primary?: boolean
  created_at?: string
}

export interface UserThirdPartyBindDto {
  bind_id?: string
  user_id?: string
  platform_type?: string
  open_id?: string
  bound_at?: string
}

// ============ 账户域 ============

export type AccountType = 'PERSONAL' | 'ENTERPRISE'

export interface AccountAdminDto {
  account_id: string
  name: string
  type: AccountType | string
  status: string
  owner_user_id?: string
  created_at?: string
}

export interface AccountChangeLogDto {
  log_id?: string
  account_id?: string
  action?: string
  operator_id?: string
  detail?: string
  created_at?: string
}

export interface AccountAddressDto {
  address_id?: string
  account_id?: string
  contact_name?: string
  phone?: string
  region?: string
  detail?: string
  is_default?: boolean
  created_at?: string
}

export interface AccountTagDto {
  tag?: number
  name?: string
}

// ============ 实名域 ============

export interface UserRealNameDetailDto {
  realname_id?: string
  user_id?: string
  realname_type?: 'PERSONAL' | 'ENTERPRISE'
  status?: string
  real_name?: string
  id_no_masked?: string
  submitted_at?: string
}

export interface AccountRealNameDto {
  realname_id?: string
  account_id?: string
  realname_type?: 'PERSONAL' | 'ENTERPRISE'
  status?: string
  enterprise_name?: string
  license_no_masked?: string
  legal_person_name?: string
  submitted_at?: string
}

export interface RealNameLogVo {
  log_id?: string
  action?: string
  status?: string
  operator_id?: string
  created_at?: string
}

/** 企业实名变更单（REALNAME-006~010） */
export interface RealNameChangeDto {
  change_id?: string
  account_id?: string
  from_snapshot?: Record<string, unknown>
  to_snapshot?: Record<string, unknown>
  status?: 'PENDING' | 'CONFIRMED' | 'APPROVED' | 'REJECTED' | 'CANCELLED' | string
  submitted_by?: string
  confirmed_by?: string
  audited_by?: string
  reject_reason?: string
  created_at?: string
  audited_at?: string
}

// ============ 成员/角色域 ============

export interface RoleDto {
  role_id: string
  account_id?: string
  name: string
  display_name?: string
  is_system: boolean
  sort_order?: number
}

export type MembershipStatus = 'PENDING' | 'ACTIVE' | 'SUSPENDED' | 'REMOVED' | 'REJECTED'

export interface MembershipDto {
  membership_id: string
  account_id: string
  user_id: string
  role_id: string
  status: MembershipStatus | string
  remark?: string
  joined_at?: string
  nickname?: string
  role_name?: string
}

export interface InvitationDto {
  invitation_id: string
  account_id: string
  user_id: string
  role_id: string
  status: string
  remark?: string
  created_at?: string
  expire_at?: string
}

export interface MembershipAuditLogDto {
  log_id?: string
  membership_id?: string
  action?: string
  operator_id?: string
  detail?: string
  created_at?: string
}

export interface MembershipTagDto {
  tag?: number
  name?: string
}

/** 批量操作响应（部分成功语义：failed 明细 + 成功数） */
export interface BatchMembersResponse {
  total?: number
  succeeded?: number
  failed?: { user_id?: string; reason?: string }[]
}

// ============ 三方平台域 ============

export interface PlatformDto {
  platform_id?: string
  platform_type: string
  platform_name: string
  icon_url?: string
  is_active?: boolean
  bind_count_limit?: number
}

export interface PlatformAdminDto {
  platform_id: string
  platform_type: string
  platform_name: string
  icon_url?: string
  is_active: boolean
  bind_count_limit?: number
  sort_order?: number
  remark?: string
  created_at?: string
}

export interface PlatformAuditLogDto {
  log_id?: string
  platform_id?: string
  action?: string
  operator_id?: string
  detail?: string
  created_at?: string
}

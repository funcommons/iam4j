/**
 * iam4j 域类型 — 后端 Jackson SNAKE_CASE，字段一律 snake_case 声明。
 * 与 backend/iam4j-identity 各 Controller 的 DTO 对齐（已 curl 实测核对）。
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
  /** 服务端固定角色集（请求体不再接受自报 roles） */
  roles: string[]
  /** 操作员显示名（来自 iami_operator 凭证记录） */
  operator_name?: string
  /** R3：刷新令牌（与 access 同发；轮换语义） */
  refresh_token?: string | null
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
  created_at?: string | number
}

export interface UserPhoneDto {
  phone_id?: string
  user_id?: string
  phone_masked?: string
  is_primary?: boolean
  created_at?: string | number
}

export interface UserEmailDto {
  email_id?: string
  user_id?: string
  email_masked?: string
  is_primary?: boolean
  created_at?: string | number
}

export interface UserThirdPartyBindDto {
  bind_id?: string
  user_id?: string
  platform_type?: string
  open_id?: string
  bound_at?: string | number
}

// ============ 账户域 ============

export type AccountType = 'PERSONAL' | 'ENTERPRISE'

export interface AccountAdminDto {
  account_id: string
  name: string
  type: AccountType | string
  status: string
  owner_user_id?: string
  created_at?: string | number
}

export interface AccountChangeLogDto {
  log_id?: string
  account_id?: string
  action?: string
  operator_id?: string
  detail?: string
  created_at?: string | number
}

/** 地址簿（实测: recipient/province/city/district/street/detail/postal_code/contact_phone/is_default） */
export interface AccountAddressDto {
  address_id?: string
  account_id?: string
  recipient?: string
  province?: string
  city?: string
  district?: string
  street?: string
  detail?: string
  postal_code?: string
  contact_phone?: string
  is_default?: boolean
  created_at?: string | number
}

/** 账户标签（实测: tag_id/category/tag_value/label/sort_order） */
export interface AccountTagDto {
  tag_id?: number
  category?: string
  tag_value?: string
  label?: string
  sort_order?: number
}

// ============ 实名域 ============

export interface UserRealNameDetailDto {
  realname_id?: string
  user_id?: string
  realname_type?: 'PERSONAL' | 'ENTERPRISE'
  status?: string
  real_name?: string
  id_no_masked?: string
  submitted_at?: string | number
}

export interface AccountRealNameDto {
  realname_id?: string
  account_id?: string
  realname_type?: 'PERSONAL' | 'ENTERPRISE'
  status?: string
  enterprise_name?: string
  license_no_masked?: string
  legal_person_name?: string
  submitted_at?: string | number
}

export interface RealNameLogVo {
  log_id?: string
  action?: string
  status?: string
  operator_id?: string
  created_at?: string | number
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
  created_at?: string | number
  audited_at?: string | number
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
  joined_at?: string | number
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
  created_at?: string | number
  expire_at?: string | number
}

export interface MembershipAuditLogDto {
  log_id?: string
  membership_id?: string
  action?: string
  operator_id?: string
  detail?: string
  created_at?: string | number
}

export interface MembershipTagDto {
  tag_id?: number
  category?: string
  tag_value?: string
  label?: string
  sort_order?: number
}

/** 批量操作响应（实测: successes/failures/success_count/failure_count，部分成功语义） */
export interface BatchMembersResponse {
  successes?: { user_id?: string; membership_id?: string; key?: string; status?: string }[]
  failures?: { error_code?: number; key?: string; message?: string }[]
  success_count?: number
  failure_count?: number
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
  created_at?: string | number
}

export interface PlatformAuditLogDto {
  log_id?: string
  platform_id?: string
  action?: string
  operator_id?: string
  detail?: string
  created_at?: string | number
}

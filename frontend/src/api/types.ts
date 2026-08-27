/** 共享 VO — 后端 Jackson SNAKE_CASE，字段一律 snake_case 声明。 */

export interface UserDto {
  user_id: string
  nickname: string
  phone_masked: string
  avatar_url?: string
  status: 'ACTIVE' | 'FROZEN' | 'CANCELLED'
  default_account_id?: string
  created_at?: string
}

export interface AccountDto {
  account_id: string
  name: string
  type: 'PERSONAL' | 'ENTERPRISE'
  status: string
  created_at?: string
}

export interface AccountAdminDto {
  account_id: string
  name: string
  type: string
  status: string
  owner_user_id?: string
  created_at?: string
}

export interface RoleDto {
  role_id: string
  account_id?: string
  name: string
  display_name?: string
  is_system: boolean
  sort_order?: number
}

export interface MembershipDto {
  membership_id: string
  account_id: string
  user_id: string
  role_id: string
  status: 'PENDING' | 'ACTIVE' | 'SUSPENDED' | 'REMOVED' | 'REJECTED'
  remark?: string
  joined_at?: string
  nickname?: string
  role_name?: string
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

export interface RealNameDto {
  realname_id?: string
  user_id?: string
  account_id?: string
  realname_type?: 'PERSONAL' | 'ENTERPRISE'
  status?: string
  real_name?: string
  id_no_masked?: string
  submitted_at?: string
}

export interface PageVo<T> {
  records: T[]
  total: number
  size: number
  current: number
  pages?: number
}

/** 登录响应（IamAuthController，SNAKE_CASE） */
export interface LoginResultVO {
  access_token: string
  expires_in: number | string
  token_type: string
  roles: string[]
}

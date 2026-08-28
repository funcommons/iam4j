import { http } from './request'
import type { UserDto, UserEmailDto, UserPhoneDto, UserThirdPartyBindDto } from './types'

const BASE = '/api/v1/users'

export interface CreateUserPayload {
  nickname: string
  phone: string
  avatar_url?: string
}

export interface UpdateUserPayload {
  nickname?: string
  avatar_url?: string
}

/** 路径参数一律 encodeURIComponent；模板字符串中的 BASE 不编码 */
function withId(userId: string): string {
  return `${BASE}/${encodeURIComponent(userId)}`
}

/** USER-001 创建用户（POST /v1/users） */
export function createUser(payload: CreateUserPayload): Promise<UserDto> {
  return http.post<UserDto>(BASE, payload)
}

/** USER-002 查询用户 */
export function getUser(userId: string): Promise<UserDto> {
  return http.get<UserDto>(withId(userId))
}

/** USER-020 手机号解析用户（邀请场景）；未注册/格式非法返回 null */
export interface UserResolveVo {
  user_id: number | string
  nickname: string
  status: string
}

export function resolveUserByPhone(phone: string): Promise<UserResolveVo | null> {
  return http.get<UserResolveVo | null>(`${BASE}/resolve`, { phone })
}

/** USER-003 更新基本信息 */
export function updateUser(userId: string, payload: UpdateUserPayload): Promise<UserDto> {
  return http.patch<UserDto>(withId(userId), payload)
}

/** USER-010 冻结/解冻（PATCH /{id}/status，需 PLATFORM_ADMIN）；后端枚举 FREEZE|UNFREEZE|CANCEL */
export function changeUserStatus(
  userId: string,
  action: 'freeze' | 'unfreeze' | 'cancel',
  reason?: string,
): Promise<UserDto> {
  const backendAction = action.toUpperCase()
  return http.patch<UserDto>(`${withId(userId)}/status`, { action: backendAction, reason: reason ?? '' })
}

/** USER-004 绑定手机 */
export function bindPhone(userId: string, phone: string): Promise<UserPhoneDto> {
  return http.post<UserPhoneDto>(`${withId(userId)}/phones`, { phone })
}

/** USER-005 解绑手机 */
export function unbindPhone(userId: string, phoneId: string): Promise<void> {
  return http.delete<void>(`${withId(userId)}/phones/${encodeURIComponent(phoneId)}`)
}

/** USER-006 绑定邮箱 */
export function bindEmail(userId: string, email: string): Promise<UserEmailDto> {
  return http.post<UserEmailDto>(`${withId(userId)}/emails`, { email })
}

/** USER-007 解绑邮箱 */
export function unbindEmail(userId: string, emailId: string): Promise<void> {
  return http.delete<void>(`${withId(userId)}/emails/${encodeURIComponent(emailId)}`)
}

/** USER-008 三方绑定列表 */
export function listThirdPartyBinds(userId: string): Promise<UserThirdPartyBindDto[]> {
  return http.get<UserThirdPartyBindDto[]>(`${withId(userId)}/third-party-binds`)
}

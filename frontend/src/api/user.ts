import { http } from './request'
import type { UserDto } from './types'

const BASE = '/v1/users'

export interface CreateUserPayload {
  nickname: string
  phone: string
  avatar_url?: string
}

export function createUser(payload: CreateUserPayload): Promise<UserDto> {
  return http.post<UserDto>(BASE, payload)
}

export function getUser(userId: string): Promise<UserDto> {
  return http.get<UserDto>(`${BASE}/${encodeURIComponent(userId)}`)
}

/** USER-010 冻结/解冻（PATCH /{id}/status，需 PLATFORM_ADMIN） */
export function changeUserStatus(userId: string, action: 'freeze' | 'unfreeze', reason?: string): Promise<UserDto> {
  // 后端 ChangeUserStatusRequest 校验 ^(FREEZE|UNFREEZE|CANCEL)$
  const backendAction = action === 'freeze' ? 'FREEZE' : 'UNFREEZE'
  return http.patch<UserDto>(`${BASE}/${encodeURIComponent(userId)}/status`, { action: backendAction, reason: reason ?? '' })
}

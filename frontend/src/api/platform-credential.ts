import { http } from './request'

/** 平台接入凭证（IamPlatformCredentialController，SNAKE_CASE）。secret 仅签发/轮换响应返回一次 */
export interface PlatformCredentialVo {
  id: number | string
  platform_id: number | string
  access_key: string
  /** 仅 issue/rotate 响应非空 */
  secret?: string | null
  scopes: string
  callback_domains: string
  status: 'ACTIVE' | 'REVOKED' | string
  rotated_from_id?: number | string | null
  last_rotated_at?: string | null
  created_at?: string | null
}

export interface PlatformCredentialIssuePayload {
  /** CSV：read / user:write / account:write / membership:write */
  scopes: string
  callback_domains?: string
}

const BASE = '/api/v1/admin/third-party-platforms'

export function listPlatformCredentials(platformId: string | number): Promise<PlatformCredentialVo[]> {
  return http.get(`${BASE}/${platformId}/credentials`)
}

export function issuePlatformCredential(
  platformId: string | number,
  payload: PlatformCredentialIssuePayload,
): Promise<PlatformCredentialVo> {
  return http.post(`${BASE}/${platformId}/credentials`, payload)
}

export function rotatePlatformCredential(credentialId: string | number): Promise<PlatformCredentialVo> {
  return http.post(`${BASE}/credentials/${credentialId}/rotate`)
}

export function revokePlatformCredential(credentialId: string | number): Promise<PlatformCredentialVo> {
  return http.post(`${BASE}/credentials/${credentialId}/revoke`)
}

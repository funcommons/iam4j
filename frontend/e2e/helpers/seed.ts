/**
 * E2E 通用 helper: 操作员鉴权注入 + 数据 seed
 *
 * 关键约束 (framework4j-accesstoken 单会话策略):
 *   - 同一 (app_id, token_type) 下每个新 token 会覆盖 Redis nonce
 *   - 因此 UI 登录产生的 token 会被 API token 顶替, 反之亦然
 *   - 解决: 一次 token 复用, 不在 spec 内部并发再申请
 *
 * 用法:
 *   test.beforeAll(async ({ request }) => { await ensureToken(request) })
 *   test.beforeEach(async ({ page }) => { await authPage(page) })
 *   const { accountId, userId } = await seedAccount(request)
 *
 * 环境变量: API_URL (默认 http://localhost:8080) / IAM4J_E2E_OPERATOR_KEY (默认 e2e-operator-key)
 */

import type { APIRequestContext, Page } from '@playwright/test'

export const OPERATOR_KEY = process.env.IAM4J_E2E_OPERATOR_KEY ?? 'e2e-operator-key'
export const BASE_BE = process.env.API_URL ?? 'http://localhost:9001'

// Module-level 单例: beforeAll 申请一次, 全 spec 复用 (避免顶替 UI 会话)
let SHARED_TOKEN: string | null = null
let SHARED_ROLES: string[] = []
let SHARED_EXPIRES_AT: number | null = null

export interface SeedContext {
  token: string
  roles: string[]
  accountId?: string
  userId?: string
}

/** 等后端就绪（Spring Boot 启动期间 seed 不至于直接失败） */
export async function waitForBackend(timeoutMs = 60_000): Promise<void> {
  const deadline = Date.now() + timeoutMs
  while (Date.now() < deadline) {
    try {
      const r = await fetch(`${BASE_BE}/actuator/health`)
      if (r.ok && (await r.text()).includes('UP')) return
    } catch {
      /* not up yet */
    }
    await new Promise((res) => setTimeout(res, 2_000))
  }
  throw new Error(`backend not healthy after ${timeoutMs}ms: ${BASE_BE}`)
}

/** 操作员登录拿 token（失败抛错，e2e 直接失败暴露环境问题） */
export async function login(request?: APIRequestContext, roles: string[] = ['SUPER_ADMIN']): Promise<SeedContext> {
  await waitForBackend()
  const resp = await fetch(`${BASE_BE}/v1/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ operator_key: OPERATOR_KEY, roles }),
  })
  const env = (await resp.json()) as { code: number; message: string; data?: { access_token: string; roles: string[] } }
  if (env.code !== 0 || !env.data) {
    throw new Error(`e2e login failed: ${env.code} ${env.message}（检查后端 IAM4J_OPERATOR_KEY）`)
  }
  return { token: env.data.access_token, roles: env.data.roles }
}

/** 申请操作员 token. 已有就复用 (regression spec 的 beforeAll 用) */
export async function ensureToken(_request: APIRequestContext): Promise<{ token: string; roles: string[] }> {
  if (SHARED_TOKEN && SHARED_EXPIRES_AT && Date.now() < SHARED_EXPIRES_AT - 60_000) {
    return { token: SHARED_TOKEN!, roles: SHARED_ROLES }
  }
  const ctx = await login(undefined, ['SUPER_ADMIN'])
  SHARED_TOKEN = ctx.token
  SHARED_ROLES = ctx.roles
  SHARED_EXPIRES_AT = Date.now() + 2 * 60 * 60 * 1000
  return { token: SHARED_TOKEN, roles: SHARED_ROLES }
}

function authHeaders(token: string) {
  return { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` }
}

/** 把 ensureToken 拿到的 token 注入到页面 localStorage, 让前端 store 直接读到 */
export async function authPage(page: Page): Promise<void> {
  if (!SHARED_TOKEN || !SHARED_EXPIRES_AT) {
    throw new Error('authPage called before ensureToken; use beforeAll to initialize.')
  }
  await page.goto('/login')
  await page.waitForLoadState('domcontentloaded')
  await page.evaluate(
    ({ token, roles }) => {
      localStorage.setItem('iam4j:access_token', token)
      localStorage.setItem('iam4j:roles', JSON.stringify(roles))
    },
    { token: SHARED_TOKEN, roles: SHARED_ROLES },
  )
}

/** 创建企业账户（幂等场景由调用方保证唯一名） */
export async function createAccount(ctx: SeedContext, name: string): Promise<string> {
  const resp = await fetch(`${BASE_BE}/v1/accounts`, {
    method: 'POST',
    headers: authHeaders(ctx.token),
    body: JSON.stringify({ name, type: 'ENTERPRISE' }),
  })
  const env = (await resp.json()) as { code: number; message?: string; data?: { account_id: string } }
  if (env.code !== 0 || !env.data) throw new Error(`createAccount failed: ${env.code} ${env.message ?? ''}`)
  return env.data.account_id
}

/** 创建用户（随机 11 位手机号：1[3-9]\d{9}），返回 user_id + phone。10500 限流自动退避重试 */
export async function createUser(ctx: SeedContext, nickname: string): Promise<{ userId: string; phone: string }> {
  for (let attempt = 0; ; attempt++) {
    const phone = `13${String(Date.now()).slice(-8)}${Math.floor(Math.random() * 10)}`
    if (!/^1[3-9]\d{9}$/.test(phone)) throw new Error(`generated invalid phone: ${phone}`)
    const resp = await fetch(`${BASE_BE}/v1/users`, {
      method: 'POST',
      headers: authHeaders(ctx.token),
      body: JSON.stringify({ nickname, phone }),
    })
    const env = (await resp.json()) as { code: number; message?: string; data?: { user_id: string } }
    if (env.code === 0 && env.data) return { userId: env.data.user_id, phone }
    const waitSec = Number(env.message?.match(/(\d+)\s*秒/)?.[1] ?? 0)
    if (env.code === 10500 && waitSec > 0 && attempt < 5) {
      await new Promise((r) => setTimeout(r, (waitSec + 1) * 1000))
      continue
    }
    throw new Error(`createUser failed: ${env.code} ${env.message ?? ''}`)
  }
}

/** 新账户邀请首个成员: 无角色则先建 member 角色再邀请（返回 PENDING membership 行） */
export async function inviteFirstMember(ctx: SeedContext, accountId: string, userId: string): Promise<void> {
  const rolesResp = await fetch(`${BASE_BE}/v1/accounts/${accountId}/roles`, { headers: authHeaders(ctx.token) })
  const rolesEnv = (await rolesResp.json()) as { code: number; data?: { role_id: string }[] }
  let roleId = rolesEnv.data?.[0]?.role_id
  if (!roleId) {
    const createResp = await fetch(`${BASE_BE}/v1/accounts/${accountId}/roles`, {
      method: 'POST',
      headers: authHeaders(ctx.token),
      body: JSON.stringify({ name: 'member', display_name: '成员' }),
    })
    const createEnv = (await createResp.json()) as { code: number; message?: string; data?: { role_id: string } }
    if (createEnv.code !== 0 || !createEnv.data) throw new Error(`createRole failed: ${createEnv.code} ${createEnv.message ?? ''}`)
    roleId = createEnv.data.role_id
  }
  const resp = await fetch(`${BASE_BE}/v1/accounts/${accountId}/invitations`, {
    method: 'POST',
    headers: authHeaders(ctx.token),
    body: JSON.stringify({ user_id: userId, role_id: roleId, remark: 'e2e' }),
  })
  const env = (await resp.json()) as { code: number; message?: string }
  if (env.code !== 0) throw new Error(`invite failed: ${env.code} ${env.message ?? ''}`)
}

/** 取第一个角色，无则创建 member 角色并返回 role_id */
export async function ensureRole(ctx: SeedContext, accountId: string): Promise<string> {
  const rolesResp = await fetch(`${BASE_BE}/v1/accounts/${accountId}/roles`, { headers: authHeaders(ctx.token) })
  const rolesEnv = (await rolesResp.json()) as { code: number; data?: { role_id: string }[] }
  const existing = rolesEnv.data?.[0]?.role_id
  if (existing) return existing
  const createResp = await fetch(`${BASE_BE}/v1/accounts/${accountId}/roles`, {
    method: 'POST',
    headers: authHeaders(ctx.token),
    body: JSON.stringify({ name: 'member', display_name: '成员' }),
  })
  const createEnv = (await createResp.json()) as { code: number; message?: string; data?: { role_id: string } }
  if (createEnv.code !== 0 || !createEnv.data) throw new Error(`createRole failed: ${createEnv.code} ${createEnv.message ?? ''}`)
  return createEnv.data.role_id
}

/** 创建自定义角色（避开系统角色）并返回 role_id */
export async function createCustomRole(ctx: SeedContext, accountId: string, name: string): Promise<string> {
  const resp = await fetch(`${BASE_BE}/v1/accounts/${accountId}/roles`, {
    method: 'POST',
    headers: authHeaders(ctx.token),
    body: JSON.stringify({ name, display_name: name }),
  })
  const env = (await resp.json()) as { code: number; message?: string; data?: { role_id: string } }
  if (env.code !== 0 || !env.data) throw new Error(`createCustomRole failed: ${env.code} ${env.message ?? ''}`)
  return env.data.role_id
}

export const api = { login, ensureToken, authPage, createAccount, createUser, inviteFirstMember, ensureRole, createCustomRole, waitForBackend, BASE_BE }
export default api

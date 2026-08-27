/**
 * E2E 种子数据 — 直连后端 API（不依赖 UI）。
 * 环境变量：API_URL（默认 http://localhost:8080）、IAM4J_E2E_OPERATOR_KEY（默认 dev 回退）
 */
const API_URL = process.env.API_URL ?? 'http://localhost:8080'
const OPERATOR_KEY = process.env.IAM4J_E2E_OPERATOR_KEY ?? 'e2e-operator-key'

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
      const r = await fetch(`${API_URL}/actuator/health`)
      if (r.ok && (await r.text()).includes('UP')) return
    } catch {
      /* not up yet */
    }
    await new Promise((res) => setTimeout(res, 2_000))
  }
  throw new Error(`backend not healthy after ${timeoutMs}ms: ${API_URL}`)
}

/** 登录拿 token（失败抛错，e2e 直接失败暴露环境问题） */
export async function login(roles?: string[]): Promise<SeedContext> {
  await waitForBackend()
  const resp = await fetch(`${API_URL}/v1/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ operator_key: OPERATOR_KEY, roles: roles ?? ['SUPER_ADMIN'] }),
  })
  const env = (await resp.json()) as { code: number; message: string; data?: { access_token: string; roles: string[] } }
  if (env.code !== 0 || !env.data) {
    throw new Error(`e2e login failed: ${env.code} ${env.message}（检查后端 IAM4J_OPERATOR_KEY）`)
  }
  return { token: env.data.access_token, roles: env.data.roles }
}

function authHeaders(token: string) {
  return { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` }
}

/** 创建企业账户（幂等场景由调用方保证唯一名） */
export async function createAccount(ctx: SeedContext, name: string): Promise<string> {
  const resp = await fetch(`${API_URL}/v1/accounts`, {
    method: 'POST',
    headers: authHeaders(ctx.token),
    body: JSON.stringify({ name, type: 'ENTERPRISE' }),
  })
  const env = (await resp.json()) as { code: number; data?: { account_id: string } }
  if (env.code !== 0 || !env.data) throw new Error(`createAccount failed: ${env.code}`)
  return env.data.account_id
}

/** 创建用户（随机 11 位手机号：1[3-9]\d{9}） */
export async function createUser(ctx: SeedContext, nickname: string): Promise<string> {
  const phone = `13${String(Date.now()).slice(-8)}${Math.floor(Math.random() * 10)}`
  if (!/^1[3-9]\d{9}$/.test(phone)) throw new Error(`generated invalid phone: ${phone}`)
  const resp = await fetch(`${API_URL}/v1/users`, {
    method: 'POST',
    headers: authHeaders(ctx.token),
    body: JSON.stringify({ nickname, phone }),
  })
  const env = (await resp.json()) as { code: number; data?: { user_id: string } }
  if (env.code !== 0 || !env.data) throw new Error(`createUser failed: ${env.code}`)
  return env.data.user_id
}

export const api = { login, createAccount, createUser, waitForBackend, API_URL }
export default api

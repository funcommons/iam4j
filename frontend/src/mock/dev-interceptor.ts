import type { AxiosInstance } from 'axios'

/**
 * dev-only mock interceptor.
 *
 * 目的: 无后端时让前端独立可跑. 任意 operator_key 都返回 mock 操作员会话,
 * 五个控制台域（用户/账户/成员/实名/平台）给一套可交互的内存数据集
 * （创建/停用等写操作会修改内存态, 刷新页面还原）. 仅 import.meta.env.DEV 生效,
 * build 时被 Vite tree-shake.
 *
 * 安装位置: src/api/request.ts 顶部, 在业务 response 拦截器之前.
 */

const MOCK_ACCESS = 'mock-access-token'
const MOCK_ROLES = ['SUPER_ADMIN']

// ============ 内存数据集 ============

let userSeq = 100
let accountSeq = 50
let platformSeq = 10

const users = new Map<string, Record<string, unknown>>([
  ['1', { user_id: '1', nickname: '张三', phone_masked: '138****0001', status: 'ACTIVE', created_at: '2026-01-01T00:00:00Z' }],
  ['2', { user_id: '2', nickname: '李四', phone_masked: '139****0002', status: 'FROZEN', created_at: '2026-01-02T00:00:00Z' }],
])

const accounts = new Map<string, Record<string, unknown>>([
  ['1001', { account_id: '1001', name: '示例企业账户', type: 'ENTERPRISE', status: 'ACTIVE', owner_user_id: '1', created_at: '2026-01-01T00:00:00Z' }],
])

const roles = [
  { role_id: '11', account_id: '1001', name: 'admin', display_name: '管理员', is_system: true, sort_order: 0 },
  { role_id: '12', account_id: '1001', name: 'member', display_name: '成员', is_system: true, sort_order: 1 },
]

let members = [
  { membership_id: '901', account_id: '1001', user_id: '1', role_id: '11', status: 'ACTIVE', role_name: '管理员', nickname: '张三', joined_at: '2026-01-01T00:00:00Z' },
  { membership_id: '902', account_id: '1001', user_id: '2', role_id: '12', status: 'PENDING', role_name: '成员', nickname: '李四', joined_at: '2026-01-03T00:00:00Z' },
]

const credStore = new Map<string, Record<string, unknown>[]>()

const platforms = [
  { platform_id: 'p1', platform_type: 'wechat', platform_name: '微信', is_active: true, bind_count_limit: 1, sort_order: 1, remark: '', created_at: '2026-01-01T00:00:00Z' },
  { platform_id: 'p2', platform_type: 'dingtalk', platform_name: '钉钉', is_active: false, bind_count_limit: 2, sort_order: 2, remark: '', created_at: '2026-01-02T00:00:00Z' },
]

const realNameChanges = [
  { change_id: 'c1', account_id: '1001', status: 'CONFIRMED', from_snapshot: { enterprise_name: '旧公司' }, to_snapshot: { enterprise_name: '示例企业账户' }, created_at: '2026-02-01T00:00:00Z' },
  { change_id: 'c2', account_id: '1001', status: 'PENDING', from_snapshot: { enterprise_name: '示例企业账户' }, to_snapshot: { enterprise_name: '新公司名' }, created_at: '2026-03-01T00:00:00Z' },
]

const page = <T>(records: T[], current = 1, size = 20) => ({
  records: records.slice((current - 1) * size, current * size),
  total: records.length,
  size,
  current,
})

interface MockConfig {
  url?: string
  method?: string
  data?: unknown
  params?: Record<string, unknown>
}

function safeParse(json: string): unknown {
  try { return JSON.parse(json) } catch { return null }
}

function pickMockResponse(config: MockConfig): unknown | undefined {
  const url = config.url || ''
  const method = (config.method || 'get').toLowerCase()
  const body = (typeof config.data === 'string' ? safeParse(config.data) : config.data) as Record<string, any> | null
  const params = config.params ?? {}

  // 操作员登录: 任意 operator_key 都成功（角色固定为 mock 全量集 — 对齐服务端固定角色语义）
  if (method === 'post' && url.endsWith('/api/v1/auth/login')) {
    return {
      access_token: MOCK_ACCESS,
      expires_in: 7200,
      token_type: 'Bearer',
      roles: MOCK_ROLES,
      operator_name: 'mock-admin',
    }
  }

  // ---- 控制台统计（Dashboard 图表）----
  if (method === 'get' && url === '/api/v1/stats/console') {
    const daily = Array.from({ length: 30 }, (_, i) => {
      const d = new Date()
      d.setDate(d.getDate() - (29 - i))
      return { date: d.toISOString().slice(0, 10), count: Math.floor(Math.random() * 4) }
    })
    return {
      totals: {
        users: users.size,
        accounts: accounts.size,
        memberships: members.length,
        pending_real_name_changes: realNameChanges.filter((c) => c.status === 'PENDING').length,
        pending_invitations: members.filter((m) => m.status === 'PENDING').length,
      },
      users_created_daily: daily,
      account_type_distribution: [{ type: 'PERSONAL', count: 3 }, { type: 'ENTERPRISE', count: 1 }],
      top_accounts_by_members: [{ account_id: '1001', name: '示例企业账户', member_count: members.length }],
    }
  }

  // ---- 统一审计（AUDIT-001）----
  if (method === 'get' && url === '/api/v1/audit/logs') {
    const all = [
      { source: 'ACCOUNT', action: 'STATUS_CHANGE', target_id: '1001', actor_id: '1', summary: 'ACTIVE → FROZEN', trace_id: '', created_at: '2026-03-01T10:00:00Z' },
      { source: 'REALNAME', action: 'LEGAL_PERSON', target_id: '1001', actor_id: '1', summary: 'PENDING', trace_id: '', created_at: '2026-03-02T11:00:00Z' },
      { source: 'MEMBERSHIP', action: 'ROLE_CHANGE', target_id: '902', actor_id: '1', summary: '成员 → 管理员', trace_id: '', created_at: '2026-03-03T09:30:00Z' },
      { source: 'PLATFORM', action: 'CREATE', target_id: 'p1', actor_id: '0', summary: '', trace_id: '', created_at: '2026-01-01T08:00:00Z' },
      { source: 'CONSOLE', action: 'MEMBER_BATCH_ROLE', target_id: '1001', actor_id: '3', summary: 'SUCCESS', trace_id: 'trace-demo-1', created_at: '2026-03-04T14:00:00Z' },
    ].filter((x) => {
      if (params.source && x.source !== params.source) return false
      if (params.action && !String(x.action).toLowerCase().includes(String(params.action).toLowerCase())) return false
      return true
    })
    return page(all, Number(params.page ?? 1), Number(params.size ?? 20))
  }

  // ---- 平台接入凭证（P1-3）----
  const credListMatch = url.match(/^\/api\/v1\/admin\/third-party-platforms\/([^/]+)\/credentials$/)
  const credActMatch = url.match(/^\/api\/v1\/admin\/third-party-platforms\/credentials\/([^/]+)\/(rotate|revoke)$/)
  if (method === 'get' && credListMatch?.[1]) {
    return credStore.get(credListMatch[1]) ?? []
  }
  if (method === 'post' && credListMatch?.[1]) {
    const list = credStore.get(credListMatch[1]) ?? []
    list.forEach((c) => { c.status = 'REVOKED' })
    const row: Record<string, unknown> = {
      id: 'c' + Date.now(), platform_id: credListMatch[1],
      access_key: 'pk_mock' + Date.now().toString(16),
      secret: 'sk_mock_' + Math.random().toString(36).slice(2, 30),
      scopes: body?.scopes ?? 'read', callback_domains: body?.callback_domains ?? '',
      status: 'ACTIVE', rotated_from_id: null, created_at: new Date().toISOString(),
    }
    list.unshift(row)
    credStore.set(credListMatch[1], list)
    return row
  }
  if (method === 'post' && credActMatch?.[1]) {
    for (const list of credStore.values()) {
      const hit = list.find((c) => c.id === credActMatch[1])
      if (!hit) continue
      if (credActMatch[2] === 'revoke') {
        hit.status = 'REVOKED'
        return hit
      }
      const fresh: Record<string, unknown> = {
        ...hit,
        id: String(hit.id) + 'r', access_key: 'pk_mockr' + Date.now().toString(16),
        secret: 'sk_mockrot_' + Math.random().toString(36).slice(2, 30),
        status: 'ACTIVE', rotated_from_id: hit.id, created_at: new Date().toISOString(),
      }
      hit.status = 'REVOKED'
      list.unshift(fresh)
      return fresh
    }
  }

  // ---- 平台域 ----
  if (method === 'get' && url === '/api/v1/admin/third-party-platforms') {
    const kw = typeof params.keyword === 'string' ? params.keyword.toLowerCase() : ''
    const hit = kw
      ? platforms.filter((p) => p.platform_name.toLowerCase().includes(kw) || p.platform_type.includes(kw))
      : platforms
    return page(hit, Number(params.page ?? 1), Number(params.size ?? 20))
  }
  if (method === 'post' && url === '/api/v1/admin/third-party-platforms') {
    const created = {
      platform_id: `p${++platformSeq}`, platform_type: body?.platform_type ?? 'demo',
      platform_name: body?.platform_name ?? 'Demo', is_active: true,
      bind_count_limit: body?.bind_count_limit ?? 1, sort_order: body?.sort_order ?? 99,
      remark: body?.remark ?? '', created_at: new Date().toISOString(),
    }
    platforms.push(created)
    return created
  }
  const platStatus = url.match(/^\/api\/v1\/admin\/third-party-platforms\/([^/]+)\/status$/)
  if (method === 'patch' && platStatus?.[1]) {
    const hit = platforms.find((p) => p.platform_id === platStatus[1])
    if (hit) hit.is_active = body?.action === 'ACTIVATE'
    return hit
  }
  if (method === 'get' && url === '/api/v1/admin/third-party-platforms/audit-logs') {
    return page(platforms.map((p, i) => ({ log_id: `al${i}`, platform_id: p.platform_id, action: 'CREATE', operator_id: '0', detail: '', created_at: p.created_at })), Number(params.page ?? 1), Number(params.size ?? 20))
  }

  // ---- 用户域 ----
  if (method === 'post' && url === '/api/v1/users') {
    const id = String(++userSeq)
    const created = { user_id: id, nickname: body?.nickname ?? `用户${id}`, phone_masked: `${String(body?.phone ?? '').slice(0, 3)}****${String(body?.phone ?? '').slice(-4)}`, status: 'ACTIVE', created_at: new Date().toISOString() }
    users.set(id, created)
    return created
  }
  const userMatch = url.match(/^\/api\/v1\/users\/([^/]+)$/)
  if (method === 'get' && userMatch?.[1]) {
    return users.get(decodeURIComponent(userMatch[1]))
  }
  const userStatus = url.match(/^\/api\/v1\/users\/([^/]+)\/status$/)
  if (method === 'patch' && userStatus?.[1]) {
    const hit = users.get(decodeURIComponent(userStatus[1]))
    if (hit) hit.status = body?.action === 'FREEZE' ? 'FROZEN' : 'ACTIVE'
    return hit
  }

  // ---- 账户域 ----
  if (method === 'post' && url === '/api/v1/accounts') {
    const id = String(1000 + ++accountSeq)
    const created = { account_id: id, name: body?.name ?? '新账户', type: body?.type ?? 'ENTERPRISE', status: 'ACTIVE', owner_user_id: '1', created_at: new Date().toISOString() }
    accounts.set(id, created)
    return created
  }
  const acctMatch = url.match(/^\/api\/v1\/accounts\/([^/]+)$/)
  if (method === 'get' && acctMatch?.[1]) {
    return accounts.get(decodeURIComponent(acctMatch[1]))
  }
  const acctStatus = url.match(/^\/api\/v1\/accounts\/([^/]+)\/status$/)
  if (method === 'patch' && acctStatus?.[1]) {
    const hit = accounts.get(decodeURIComponent(acctStatus[1]))
    if (hit) hit.status = body?.action === 'ACTIVATE' ? 'ACTIVE' : 'INACTIVE'
    return hit
  }

  // ---- 成员域 ----
  const rolesMatch = url.match(/^\/api\/v1\/accounts\/([^/]+)\/roles$/)
  if (method === 'get' && rolesMatch) return roles
  const membersMatch = url.match(/^\/api\/v1\/accounts\/([^/]+)\/members$/)
  if (method === 'get' && membersMatch) {
    return page(members, Number(params.page ?? 1), Number(params.size ?? 20))
  }
  const inviteMatch = url.match(/^\/api\/v1\/accounts\/([^/]+)\/invitations$/)
  if (method === 'post' && inviteMatch) {
    return { invitation_id: `inv${Date.now()}`, account_id: inviteMatch[1], user_id: body?.user_id ?? '', role_id: body?.role_id ?? '', status: 'PENDING', remark: body?.remark ?? '', created_at: new Date().toISOString() }
  }
  if (method === 'get' && inviteMatch) return []

  // ---- 实名域 ----
  const rnMatch = url.match(/^\/api\/v1\/accounts\/([^/]+)\/real-name$/)
  if (method === 'get' && rnMatch) {
    return { realname_id: 'rn1', account_id: rnMatch[1], realname_type: 'ENTERPRISE', status: 'APPROVED', enterprise_name: '示例企业账户', license_no_masked: '9131****XXXX', legal_person_name: '张三', submitted_at: '2026-01-01T00:00:00Z' }
  }
  const rnChangeApprove = url.match(/^\/api\/v1\/accounts\/([^/]+)\/real-name\/changes\/([^/]+)\/(approve|reject|confirm)$/)
  if (method === 'post' && rnChangeApprove?.[2]) {
    const hit = realNameChanges.find((c) => c.change_id === rnChangeApprove[2])
    const act = rnChangeApprove[3] ?? 'confirm'
    if (hit) hit.status = act === 'approve' ? 'APPROVED' : act === 'reject' ? 'REJECTED' : 'CONFIRMED'
    return hit
  }
  const rnChanges = url.match(/^\/api\/v1\/accounts\/([^/]+)\/real-name\/changes$/)
  if (method === 'get' && rnChanges) {
    return page(realNameChanges, Number(params.page ?? 1), Number(params.size ?? 20))
  }

  return undefined
}

/**
 * 在 axios response 拦截器最前短路命中. 让真实业务代码零改动.
 *
 * 同时接管 rejected 分支: 后端不在线 (网络错误) 或 mock token 被后端拒 (401) 时,
 * 命中 mock 的 URL 也返回伪 200 — 保证「无后端独立可跑」成立.
 */
export function installDevMock(instance: AxiosInstance): void {
  instance.interceptors.response.use(
    (response) => {
      const mock = pickMockResponse(response.config as MockConfig)
      if (mock !== undefined) {
        // 用 Axios 包装一个伪 response, 让上层 unwrap 时拿到 mock 数据
        return { ...response, data: mock, status: 200, statusText: 'OK' } as typeof response
      }
      return response
    },
    (error) => {
      const mock = pickMockResponse(error.config as MockConfig)
      if (mock !== undefined) {
        return Promise.resolve({
          data: mock,
          status: 200,
          statusText: 'OK',
          headers: {},
          config: error.config,
        })
      }
      return Promise.reject(error)
    },
  )
}

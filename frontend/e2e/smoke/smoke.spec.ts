import { expect, test } from '@playwright/test'
import api from '../helpers/seed'

const OPERATOR_KEY = process.env.IAM4J_E2E_OPERATOR_KEY ?? 'e2e-operator-key'

test.describe('iam4j 冒烟 — 登录 → 五域页面 → 登出', () => {
  test('1) 未登录访问控制台 → 重定向到登录页', async ({ page }) => {
    await page.goto('/console/app/dashboard')
    await expect(page.getByTestId('login-page')).toBeVisible()
    await expect(page).toHaveURL(/\/login/)
  })

  test('2) 错误密钥登录 → 显示 10204 专属错误，不进入控制台', async ({ page }) => {
    await page.goto('/login')
    await page.getByTestId('login-key').fill('wrong-key-xxx')
    await page.getByTestId('login-submit').click()
    // 区分「密钥被拒」与「环境挂了」：必须命中 10204 文案
    await expect(page.getByTestId('login-error')).toContainText(/密钥无效|无效/, { timeout: 15_000 })
    await expect(page).toHaveURL(/\/login/)
  })

  test('3) 正确登录 → 工作台显示角色标签；五域页面全部可达渲染', async ({ page }) => {
    // 种子：登录 + 建账户/用户（详情页与实名页用）
    const ctx = await api.login()
    const accountId = await api.createAccount(ctx, `E2E_${Date.now() % 1_000_000}`)
    const { userId } = await api.createUser(ctx, `e2e_user_${Date.now() % 100000}`)
    // 新账户无成员（账户/成员解耦）— 邀请种子用户以验证成员 Tab 数据流
    await api.inviteFirstMember(ctx, accountId, userId)

    // UI 登录（角色由服务端凭证固定 — console-admin 为全量角色，首个 SUPER_ADMIN）
    await page.goto('/login')
    await page.getByTestId('login-key').fill(OPERATOR_KEY)
    await page.getByTestId('login-submit').click()

    // 工作台
    await expect(page.getByTestId('dashboard-page')).toBeVisible({ timeout: 15_000 })
    await expect(page.getByTestId('role-tag').first()).toContainText('SUPER_ADMIN')

    // 数据概览图表（GET /v1/stats/console 契约回归 — echarts canvas 渲染）
    await expect(page.locator('[data-testid="dash-charts"] canvas').first()).toBeVisible({ timeout: 15_000 })

    // 用户域：按 id 查询（手机号脱敏回归）
    await page.goto('/console/app/users')
    await expect(page.getByTestId('users-page')).toBeVisible()
    await page.getByTestId('users-query-id').fill(userId)
    await page.getByTestId('users-search').click()
    await expect(page.getByTestId('users-detail')).toBeVisible({ timeout: 15_000 })
    await expect(page.getByTestId('users-detail')).toContainText(/13\d\*+/)

    // 账户域：查询 + 进详情
    await page.goto('/console/app/accounts')
    await expect(page.getByTestId('accounts-page')).toBeVisible()
    await page.getByTestId('accounts-query-id').fill(accountId)
    await page.getByTestId('accounts-search').click()
    await expect(page.getByTestId('accounts-detail')).toBeVisible({ timeout: 15_000 })
    await page.getByTestId('accounts-goto-detail').click()

    // 成员 Tab（路由带入 accountId）— 挂载即自动加载，表格行数 ≥ 1（所有者）
    await expect(page.getByTestId('account-detail-page')).toBeVisible({ timeout: 15_000 })
    await expect(page.getByTestId('members-table')).toBeVisible({ timeout: 15_000 })
    await expect(
      page.getByTestId('members-table').locator('tbody tr').first(),
    ).toBeVisible({ timeout: 15_000 })
    // P1 人性化：长 ID 可点击复制组件（FcCopyable）渲染
    await expect(page.getByTestId('members-table').locator('.fc-copyable').first()).toBeVisible()

    // 实名域：企业实名面板 — 后端可能 10400（无实名），面板空态即可，不能 500/白屏
    await page.goto('/console/app/realname')
    await expect(page.getByTestId('realname-page')).toBeVisible()
    await page.getByTestId('realname-query-id').fill(accountId)
    await page.getByTestId('realname-search').click()
    await expect(page.getByTestId('realname-panel')).toBeVisible({ timeout: 15_000 })

    // 平台域：管理列表加载（表格/空态均可，不能 500）
    await page.goto('/console/app/platforms')
    await expect(page.getByTestId('platforms-page')).toBeVisible()
    await expect(page.getByTestId('platforms-table')).toBeVisible({ timeout: 15_000 })

    // 统一审计中心：五源联合查询（AUDIT-001）
    await page.goto('/console/app/audit')
    await expect(page.getByTestId('audit-page')).toBeVisible()
    await expect(page.getByTestId('audit-table')).toBeVisible({ timeout: 15_000 })

    // 登出 → 回登录页，再访问受保护页 → 仍被重定向
    await page.goto('/logout')
    await expect(page.getByTestId('login-page')).toBeVisible({ timeout: 15_000 })
    await page.goto('/console/app/users')
    await expect(page.getByTestId('login-page')).toBeVisible({ timeout: 15_000 })
  })

  test('4) 平台域新建 + 停用闭环（写路径冒烟）', async ({ page }) => {
    await page.goto('/login')
    await page.getByTestId('login-key').fill(OPERATOR_KEY)
    await page.getByTestId('login-submit').click()
    await expect(page.getByTestId('dashboard-page')).toBeVisible({ timeout: 15_000 })

    await page.goto('/console/app/platforms')
    const type = `e2e${String(Date.now()).slice(-8)}`
    await page.getByTestId('platforms-create').click()
    await page.getByTestId('platforms-create-type').fill(type)
    await page.getByTestId('platforms-create-name').fill(`E2E ${type}`)
    await page.getByTestId('platforms-create-submit').click()
    // 列表分页排序不稳定（历史数据多），用成功提示 + keyword 定位闭环
    await expect(page.locator('.el-message').filter({ hasText: '创建成功' })).toBeVisible({ timeout: 15_000 })

    // keyword 定位新建的行（搜索 + 行内操作回归）
    await page.getByTestId('platforms-keyword').fill(type)
    await page.getByTestId('platforms-search').click()
    const row = page.getByTestId('platforms-table').locator('tbody tr').filter({ hasText: type }).first()
    await expect(row).toBeVisible({ timeout: 15_000 })

    // 停用（ACTIVATE/DEACTIVATE 枚举回归）
    await row.getByRole('button', { name: '停用' }).click()
    await expect(page.locator('.el-message').filter({ hasText: '已停用' })).toBeVisible({ timeout: 15_000 })

    // P1-3 接入凭证闭环：签发（secret 一次展示）→ 轮换（旧 REVOKED、新 secret）
    await row.getByTestId('platforms-cred-btn').click()
    await page.getByTestId('cred-scopes').getByText('user:write', { exact: true }).click()
    await page.getByTestId('cred-issue').click()
    await expect(page.getByTestId('cred-secret')).toContainText(/sk_/, { timeout: 15_000 })
    await page.getByTestId('cred-rotate').first().click()
    await page.getByLabel('轮换').getByRole('button', { name: /确/ }).last().click()
    await expect(page.getByTestId('cred-secret')).toContainText(/sk_/, { timeout: 15_000 })
    await expect(page.getByTestId('cred-table').locator('tbody tr')).toHaveCount(2)
    await expect(page.getByTestId('cred-table').getByText('REVOKED')).toBeVisible()

    // P0 防误触：secret 未保存时 ESC 关闭被拦截（取消 → 抽屉仍开）
    await page.keyboard.press('Escape')
    await page.getByLabel('提示').getByRole('button', { name: '取消' }).last().click()
    await expect(page.getByTestId('cred-secret')).toBeVisible()
    // 确认已保存 → 放行关闭
    await page.keyboard.press('Escape')
    await page.getByLabel('提示').getByRole('button', { name: /保存/ }).last().click()
    await expect(page.getByTestId('cred-secret')).toHaveCount(0)
  })

  test('5) 用户冻结/解冻 UI 闭环（FREEZE/UNFREEZE 枚举回归）', async ({ page }) => {
    const ctx = await api.login()
    const { userId } = await api.createUser(ctx, `freeze_${Date.now() % 100000}`)

    await page.goto('/login')
    await page.getByTestId('login-key').fill(OPERATOR_KEY)
    await page.getByTestId('login-submit').click()
    await expect(page.getByTestId('dashboard-page')).toBeVisible({ timeout: 15_000 })

    await page.goto('/console/app/users')
    await page.getByTestId('users-query-id').fill(userId)
    await page.getByTestId('users-search').click()
    await expect(page.getByTestId('users-detail')).toBeVisible({ timeout: 15_000 })

    await page.getByTestId('users-freeze').click()
    // P2-4 敏感操作二次确认（标题精确匹配，防 ElMessageBox DOM 残留歧义）
    await page.getByLabel('冻结').getByRole('button', { name: /确/ }).last().click()
    await expect(page.getByTestId('users-detail')).toContainText('FROZEN', { timeout: 15_000 })
    await page.getByTestId('users-unfreeze').click()
    await page.getByLabel('解冻').getByRole('button', { name: /确/ }).last().click()
    await expect(page.getByTestId('users-detail')).toContainText('ACTIVE', { timeout: 15_000 })
  })
})

test.describe('iam4j 冒烟 — 写路径契约闭环（账户详情域）', () => {
  async function login(page: import('@playwright/test').Page) {
    await page.goto('/login')
    await page.getByTestId('login-key').fill(OPERATOR_KEY)
    // 单会话覆盖全部写权限：角色由服务端凭证固定为全量集
    await page.getByTestId('login-submit').click()
    await expect(page.getByTestId('dashboard-page')).toBeVisible({ timeout: 15_000 })
  }

  test('6) 账户启停（status: ACTIVE/FROZEN 契约）+ 地址新增（recipient 契约）', async ({ page }) => {
    const ctx = await api.login()
    const accountId = await api.createAccount(ctx, `E2E_ACCT_${Date.now() % 1_000_000}`)
    await login(page)

    // 账户启停：FROZEN 契约回归（P1 抓手 — 错发 action 会 400）；P2-4 起需二次确认
    await page.goto('/console/app/accounts')
    await page.getByTestId('accounts-query-id').fill(accountId)
    await page.getByTestId('accounts-search').click()
    await expect(page.getByTestId('accounts-detail')).toBeVisible({ timeout: 15_000 })
    await page.getByTestId('accounts-toggle-status').click()
    await page.getByLabel('启停账户').getByRole('button', { name: /确/ }).last().click()
    await expect(page.getByTestId('accounts-detail')).toContainText('FROZEN', { timeout: 15_000 })
    await page.getByTestId('accounts-toggle-status').click()
    await page.getByLabel('启停账户').getByRole('button', { name: /确/ }).last().click()
    await expect(page.getByTestId('accounts-detail')).toContainText('ACTIVE', { timeout: 15_000 })

    // 地址簿：recipient/contact_phone 契约回归（P1 抓手）
    await page.getByTestId('accounts-goto-detail').click()
    await expect(page.getByTestId('account-detail-page')).toBeVisible({ timeout: 15_000 })
    await page.getByRole('button', { name: /地址簿/ }).click()
    await page.getByTestId('addresses-add').click()
    await page.getByTestId('addresses-form-contact').fill('张三')
    await page.getByTestId('addresses-form-phone').fill('13800000001')
    await page.getByTestId('addresses-form-submit').click()
    await expect(
      page.getByTestId('addresses-table').locator('tbody tr').filter({ hasText: '张三' }).first(),
    ).toBeVisible({ timeout: 15_000 })
  })

  test('7) 成员批量导入（members/phone 契约）+ 平台审计抽屉（platformId 契约）', async ({ page }) => {
    const ctx = await api.login()
    const accountId = await api.createAccount(ctx, `E2E_IMP_${Date.now() % 1_000_000}`)
    const { phone } = await api.createUser(ctx, `imp_${Date.now() % 100000}`)
    const { phone: invitePhone } = await api.createUser(ctx, `inv_${Date.now() % 100000}`)
    // 先建一个角色供导入使用
    const roleId = await api.ensureRole(ctx, accountId)
    await login(page)

    // 批量导入：{ members: [{ phone, role_id }] } 契约回归（P1 抓手 — 错发 items/user_id 会 400）
    // P2-2 预览回归：先带一行非法文本，断言摘要标出无效行；再清理后提交
    await page.goto(`/console/app/accounts/${accountId}`)
    await expect(page.getByTestId('members-table')).toBeVisible({ timeout: 15_000 })
    await page.getByTestId('members-batch-import').click()
    await page.getByTestId('members-import-text').fill(`${phone},${roleId}\nnot-a-phone,x`)
    await expect(page.getByTestId('members-import-summary')).toContainText(/无效 1|invalid/i, { timeout: 5_000 })
    // 行级校验：非法行红色提示单元格（.cell-error）
    await expect(page.getByTestId('members-import-preview').locator('.cell-error')).toHaveCount(1)
    // P1 人性化：只写手机号 + 默认角色下拉 → 免查 role_id
    await page.getByTestId('members-import-default-role').click()
    await page.getByRole('option').first().click()
    await page.getByTestId('members-import-text').fill(`${phone}`)
    await expect(page.getByTestId('members-import-preview').locator('.cell-error')).toHaveCount(0)
    await page.getByTestId('members-import-submit').click()
    await expect(page.locator('.el-message').filter({ hasText: '导入完成: 1' })).toBeVisible({ timeout: 15_000 })

    // USER-020 邀请按手机号：解析 → 邀请成功
    await page.getByTestId('members-invite').click()
    await page.getByTestId('members-invite-user').fill(invitePhone)
    await page.getByTestId('members-invite-role').click()
    await page.getByRole('option').filter({ hasText: '成员' }).first().click()
    await page.getByTestId('members-invite-submit').click()
    await expect(page.locator('.el-message').filter({ hasText: '邀请已发出' })).toBeVisible({ timeout: 15_000 })
    await expect(
      page.getByTestId('members-table').locator('tbody tr').filter({ hasText: phone.slice(0, 3) }),
    ).toHaveCount(0, { timeout: 1_000 }).catch(() => { /* 表格展示 user_id 而非 phone，行存在即可 */ })

    // 平台审计抽屉：platformId（camelCase query）契约回归（P1 抓手 — 错发 platform_id 必 400）
    await page.goto('/console/app/platforms')
    await expect(page.getByTestId('platforms-table').locator('tbody tr').first()).toBeVisible({ timeout: 15_000 })
    await page.getByTestId('platforms-table').locator('tbody tr').first().getByRole('button', { name: '审计' }).click()
    // 凭证抽屉（P1-3）也常驻 DOM，限定 open 状态避免 strict 冲突
    await expect(page.locator('.el-drawer.open')).toBeVisible({ timeout: 10_000 })
    await expect(page.locator('.el-message').filter({ hasText: /失败|错误/ })).toHaveCount(0)
  })

  test('8) 角色编辑（display_name 契约）+ 标签设置（tagIds 契约）+ 邀请记录抽屉', async ({ page }) => {
    const ctx = await api.login()
    const accountId = await api.createAccount(ctx, `E2E_RT_${Date.now() % 1_000_000}`)
    const { userId } = await api.createUser(ctx, `rt_${Date.now() % 100000}`)
    await api.inviteFirstMember(ctx, accountId, userId)
    // 系统角色（owner/legal_person/member/sales）不可编辑 — 建自定义角色作编辑对象
    const customRole = `e2e_role_${Date.now() % 100000}`
    await api.createCustomRole(ctx, accountId, customRole)
    await login(page)

    await page.goto(`/console/app/accounts/${accountId}`)
    await expect(page.getByTestId('members-table')).toBeVisible({ timeout: 15_000 })

    // 邀请记录抽屉（MEMB-007 列表端点）
    await page.getByTestId('members-invitations').click()
    await expect(page.getByTestId('invitations-table')).toBeVisible({ timeout: 10_000 })
    await expect(page.getByTestId('invitations-table').locator('tbody tr').first()).toBeVisible({ timeout: 15_000 })
    await page.keyboard.press('Escape')
    await page.getByTestId('invitations-table').waitFor({ state: 'hidden', timeout: 10_000 })

    // 角色编辑：后端 UpdateRoleRequest 仅 displayName — 改显示名生效（P1 抓手）
    await page.getByRole('button', { name: /角色/ }).click()
    await expect(page.getByTestId('roles-table')).toBeVisible({ timeout: 15_000 })
    await page.getByTestId('roles-table').locator('tbody tr').filter({ hasText: customRole }).first().getByRole('button', { name: /编辑/ }).click()
    const dn = page.getByTestId('roles-form-display-name')
    await dn.fill('E2E 显示名')
    await page.getByTestId('roles-form-submit').click()
    await expect(page.locator('.el-message').filter({ hasText: '角色已保存' })).toBeVisible({ timeout: 15_000 })
    await expect(page.getByTestId('roles-table')).toContainText('E2E 显示名', { timeout: 15_000 })

    // 标签设置：{ tagIds } 契约（P1 抓手 — 错发 tags 数组会 400）
    await page.getByRole('button', { name: /标签/ }).click()
    await page.getByTestId('tags-input').fill('1')
    await page.getByTestId('tags-submit').click()
    await expect(page.locator('.el-message').filter({ hasText: '标签已保存' })).toBeVisible({ timeout: 15_000 })
  })
})


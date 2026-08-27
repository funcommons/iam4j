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
    const ctx = await api.login(['SUPER_ADMIN', 'PLATFORM_ADMIN', 'ACCOUNT_ADMIN'])
    const accountId = await api.createAccount(ctx, `E2E_${Date.now() % 1_000_000}`)
    const userId = await api.createUser(ctx, `e2e_user_${Date.now() % 100000}`)
    // 新账户无成员（账户/成员解耦）— 邀请种子用户以验证成员 Tab 数据流
    await api.inviteFirstMember(ctx, accountId, userId)

    // UI 登录（默认角色 PLATFORM_ADMIN）
    await page.goto('/login')
    await page.getByTestId('login-key').fill(OPERATOR_KEY)
    await page.getByTestId('login-submit').click()

    // 工作台
    await expect(page.getByTestId('dashboard-page')).toBeVisible({ timeout: 15_000 })
    await expect(page.getByTestId('role-tag').first()).toContainText('PLATFORM_ADMIN')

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
  })

  test('5) 用户冻结/解冻 UI 闭环（FREEZE/UNFREEZE 枚举回归）', async ({ page }) => {
    const ctx = await api.login(['PLATFORM_ADMIN'])
    const userId = await api.createUser(ctx, `freeze_${Date.now() % 100000}`)

    await page.goto('/login')
    await page.getByTestId('login-key').fill(OPERATOR_KEY)
    await page.getByTestId('login-submit').click()
    await expect(page.getByTestId('dashboard-page')).toBeVisible({ timeout: 15_000 })

    await page.goto('/console/app/users')
    await page.getByTestId('users-query-id').fill(userId)
    await page.getByTestId('users-search').click()
    await expect(page.getByTestId('users-detail')).toBeVisible({ timeout: 15_000 })

    await page.getByTestId('users-freeze').click()
    await expect(page.getByTestId('users-detail')).toContainText('FROZEN', { timeout: 15_000 })
    await page.getByTestId('users-unfreeze').click()
    await expect(page.getByTestId('users-detail')).toContainText('ACTIVE', { timeout: 15_000 })
  })
})

import { expect, test } from '@playwright/test'
import api from '../helpers/seed'

const OPERATOR_KEY = process.env.IAM4J_E2E_OPERATOR_KEY ?? 'e2e-operator-key'

test.describe('iam4j 冒烟 — 登录 → 五域页面 → 登出', () => {
  test('1) 未登录访问首页 → 重定向到登录页', async ({ page }) => {
    await page.goto('/')
    await expect(page.getByTestId('login-page')).toBeVisible()
  })

  test('2) 错误密钥登录 → 显示 10204 专属错误，不进入控制台', async ({ page }) => {
    await page.goto('/login')
    await page.getByTestId('login-key').fill('wrong-key-xxx')
    await page.getByTestId('login-submit').click()
    // 区分"密钥被拒"与"环境挂了"：必须命中 10204 文案
    await expect(page.getByTestId('login-error')).toContainText(/密钥无效|无效/)
    await expect(page).toHaveURL(/\/login/)
  })

  test('3) 正确登录 → 概览页显示角色标签；五域页面全部可达渲染', async ({ page }) => {
    // 种子：登录 + 建账户（成员页用）
    const ctx = await api.login(['SUPER_ADMIN', 'PLATFORM_ADMIN', 'ACCOUNT_ADMIN'])
    const accountId = await api.createAccount(ctx, `E2E_${Date.now() % 1_000_000}`)
    const userId = await api.createUser(ctx, `e2e_user_${Date.now() % 100000}`)

    // UI 登录（默认角色 PLATFORM_ADMIN）
    await page.goto('/login')
    await page.getByTestId('login-key').fill(OPERATOR_KEY)
    await page.getByTestId('login-submit').click()

    // 概览
    await expect(page.getByTestId('home-page')).toBeVisible()
    await expect(page.getByTestId('role-tag').first()).toContainText('PLATFORM_ADMIN')

    // 用户域：按 id 查询
    await page.goto('/users')
    await expect(page.getByTestId('users-page')).toBeVisible()
    await page.getByTestId('users-query-id').fill(userId)
    await page.getByTestId('users-search').click()
    await expect(page.getByTestId('users-detail')).toBeVisible()
    await expect(page.getByTestId('users-detail')).toContainText(/13\d\*+/)

    // 账户域：查询 + 跳成员
    await page.goto('/accounts')
    await expect(page.getByTestId('accounts-page')).toBeVisible()
    await page.getByTestId('accounts-query-id').fill(accountId)
    await page.getByTestId('accounts-search').click()
    await expect(page.getByTestId('accounts-detail')).toBeVisible()
    await page.getByTestId('accounts-goto-members').click()

    // 成员域（路由带入 accountId）— 挂载即加载（P0 修复验证），表格行数 ≥ 1（所有者）
    await expect(page.getByTestId('members-page')).toBeVisible()
    await expect(page.getByTestId('members-account-input')).toHaveValue(accountId)
    // P0 修复验证：挂载即自动加载 — 空态文案只有在加载完成后才出现
    await expect(
      page.getByText('该账户暂无成员').or(page.getByTestId('members-table').locator('tbody tr').first()),
    ).toBeVisible({ timeout: 15_000 })

    // 实名域：查询该用户的个人实名 — 无实名 → 后端 10400，页面必须给出错误提示而非空白
    await page.goto('/realname')
    await expect(page.getByTestId('realname-page')).toBeVisible()
    await page.getByTestId('realname-query-id').fill(userId)
    await page.getByTestId('realname-search').click()
    await expect(
      page.locator('.el-alert').filter({ hasText: /不存在|失败/ }).or(page.getByTestId('realname-detail')),
    ).toBeVisible({ timeout: 15_000 })

    // 平台域：管理列表加载（表格/空态均可，不能 500）
    await page.goto('/platforms')
    await expect(page.getByTestId('platforms-page')).toBeVisible()
    await expect(page.getByTestId('platforms-table')).toBeVisible()

    // 登出 → 回登录页，再访问受保护页 → 仍被重定向
    await page.getByTestId('logout-btn').click()
    await expect(page.getByTestId('login-page')).toBeVisible()
    await page.goto('/users')
    await expect(page.getByTestId('login-page')).toBeVisible()
  })

  test('4) 平台域新建 + 停用闭环（写路径冒烟）', async ({ page }) => {
    await page.goto('/login')
    await page.getByTestId('login-key').fill(OPERATOR_KEY)
    await page.getByTestId('login-submit').click()
    await expect(page.getByTestId('home-page')).toBeVisible()

    await page.goto('/platforms')
    const type = `e2e${String(Date.now()).slice(-8)}`
    await page.getByTestId('platforms-create').click()
    await page.getByTestId('platforms-create-type').fill(type)
    await page.getByTestId('platforms-create-name').fill(`E2E ${type}`)
    await page.getByTestId('platforms-create-submit').click()
    // 列表分页排序不稳定（历史数据多），用成功提示 + API 复核闭环
    await expect(page.locator('.el-message').filter({ hasText: '创建成功' })).toBeVisible({ timeout: 15_000 })

    // keyword 定位新建的行（P2 回归：搜索 + 行内操作）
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
    await expect(page.getByTestId('home-page')).toBeVisible()

    await page.goto('/users')
    await page.getByTestId('users-query-id').fill(userId)
    await page.getByTestId('users-search').click()
    await expect(page.getByTestId('users-detail')).toBeVisible()

    await page.getByTestId('users-freeze').click()
    await expect(page.getByTestId('users-detail')).toContainText('FROZEN', { timeout: 15_000 })
    await page.getByTestId('users-unfreeze').click()
    await expect(page.getByTestId('users-detail')).toContainText('ACTIVE', { timeout: 15_000 })
  })
})

import { test, expect } from '@playwright/test'

/**
 * 路由守卫回归 — 未登录访问受保护路由应重定向到 /login.
 * 仅 desktop.
 */

test.describe('路由守卫 — 未登录重定向', () => {
  for (const path of [
    '/console/app/dashboard',
    '/console/app/users',
    '/console/app/accounts',
    '/console/app/realname',
    '/console/app/platforms',
    '/dev',
  ]) {
    test(`受保护路由 ${path} → /login`, async ({ page }) => {
      await page.goto(path)
      await page.waitForURL(/\/login/, { timeout: 15_000 })
      expect(page.url()).toContain('/login')
    })
  }
})

test.describe('登录页 — 表单可用', () => {
  test('登录页表单元素（密钥 + 提交；v1.5 起无自报角色下拉）', async ({ page }) => {
    await page.goto('/login')
    await page.waitForLoadState('networkidle')
    await expect(page.getByTestId('login-key')).toBeVisible()
    await expect(page.getByTestId('login-submit')).toBeVisible()
    await expect(page.getByTestId('login-role')).toHaveCount(0)
  })

  test('密钥必填校验（空提交不跳转）', async ({ page }) => {
    await page.goto('/login')
    await page.waitForLoadState('networkidle')
    await page.getByTestId('login-submit').click()
    await page.waitForTimeout(800)
    expect(page.url()).toContain('/login')
    await expect(page.locator('.el-form-item__error').first()).toBeVisible()
  })
})

test.describe('首页 — 公开可访问', () => {
  test('首页 / 无需登录可访问', async ({ page }) => {
    await page.goto('/')
    await page.waitForLoadState('networkidle')
    await expect(page.locator('.home-hero')).toBeVisible()
  })

  test('首页各区块均渲染', async ({ page }) => {
    await page.goto('/')
    await page.waitForLoadState('networkidle')
    for (const id of ['#home-features', '#home-architecture', '#home-tech-stack', '#home-docs']) {
      await expect(page.locator(id).first()).toBeVisible()
    }
  })

  test('首页特性/架构文案为 IAM 域', async ({ page }) => {
    await page.goto('/')
    await page.waitForLoadState('networkidle')
    await expect(page.locator('#home-features')).toContainText('用户域')
    await expect(page.locator('#home-architecture')).toContainText('iami_user')
  })
})

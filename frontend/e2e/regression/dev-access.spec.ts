import { test, expect } from '@playwright/test'

/**
 * dev 页可用性回归 — /dev/* 是给开发者用的功能, 必须可访问可渲染.
 * 登录走 dev mock (dev-interceptor: 任意 operator_key 返回操作员会话).
 * 仅 desktop.
 */

async function mockLogin(page: import('@playwright/test').Page) {
  // 显式开启 dev mock (请求层读取 localStorage 开关)
  await page.addInitScript(() => localStorage.setItem('iam4j:dev-mock', '1'))
  await page.goto('/login')
  await page.waitForLoadState('networkidle')
  // 开发模式: 任意密钥即可登录 (mock 返回 SUPER_ADMIN 操作员)
  await page.getByTestId('login-key').fill('dev-any-key')
  await page.getByTestId('login-submit').click()
  await page.waitForTimeout(1500)
}

test.describe('dev 页可用性', () => {
  test('登录 (mock 操作员) → 访问 /dev 渲染', async ({ page }) => {
    await mockLogin(page)

    await page.goto('/dev')
    await page.waitForLoadState('networkidle')

    // 守卫应通过 (操作员 ops), 不停在 /login
    expect(page.url()).not.toContain('/login')
    await expect(page.locator('body')).not.toBeEmpty()
  })

  test('/dev 子页可访问 (InspirationDemo)', async ({ page }) => {
    await mockLogin(page)

    await page.goto('/dev/inspiration')
    await page.waitForLoadState('networkidle')
    expect(page.url()).not.toContain('/login')
    await expect(page.locator('body')).not.toBeEmpty()
  })
})

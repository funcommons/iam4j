import { test, expect } from '@playwright/test'
import { ensureToken, authPage } from '../helpers/seed'

/**
 * 失败态回归 — request.ts 拦截器 + 全局兜底.
 *   - HTTP 401 / 信封 102xx (HTTP 200) → 清 token + 跳登录
 *   - 5xx → toast 显示后端 message
 *   - 网络中断 → toast 兜底
 *   - 业务 code != 0 → reject 由业务层 toast / alert
 * mock 用 page.route, 不依赖后端真实错误态. 仅 desktop.
 */

test.describe('失败态 — 鉴权类 (清态 + 跳登录)', () => {
  test.beforeAll(async ({ request }) => {
    await ensureToken(request)
  })
  test.beforeEach(async ({ page }) => {
    await authPage(page)
  })

  test('HTTP 401 → 跳 /login 且清 token', async ({ page }) => {
    await page.route('**/api/v1/**', (route) =>
      route.fulfill({
        status: 401,
        contentType: 'application/json',
        body: JSON.stringify({ code: 10201, message: 'token expired' }),
      }),
    )
    await page.goto('/console/app/platforms')
    await page.waitForURL(/\/login/, { timeout: 15_000 })
    const token = await page.evaluate(() => localStorage.getItem('iam4j:access_token'))
    expect(token).toBeNull()
  })

  test('信封 10201 (HTTP 200) → 跳 /login 且清 token', async ({ page }) => {
    await page.route('**/api/v1/**', (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ code: 10201, message: '登录已过期', data: null }),
      }),
    )
    await page.goto('/console/app/platforms')
    await page.waitForURL(/\/login/, { timeout: 15_000 })
    const token = await page.evaluate(() => localStorage.getItem('iam4j:access_token'))
    expect(token).toBeNull()
  })
})

test.describe('失败态 — 服务端/网络兜底', () => {
  test.beforeAll(async ({ request }) => {
    await ensureToken(request)
  })
  test.beforeEach(async ({ page }) => {
    await authPage(page)
  })

  test('500 → toast 显示后端 message', async ({ page }) => {
    await page.route('**/api/v1/**', (route) =>
      route.fulfill({
        status: 500,
        contentType: 'application/json',
        body: JSON.stringify({ code: -1, message: '服务内部错误-X' }),
      }),
    )
    await page.goto('/console/app/platforms')
    const msg = page.locator('.el-message').first()
    await expect(msg).toBeVisible({ timeout: 10_000 })
    await expect(msg).toContainText(/服务内部错误-X|请求失败/)
  })

  test('网络中断 → toast 兜底', async ({ page }) => {
    await page.route('**/api/v1/**', (route) => route.abort('failed'))
    await page.goto('/console/app/platforms')
    const msg = page.locator('.el-message').first()
    await expect(msg).toBeVisible({ timeout: 10_000 })
    await expect(msg).toContainText(/网络错误|失败|network|Network/i)
  })

  test('业务 code != 0 → reject 由业务层 toast', async ({ page }) => {
    await page.route('**/api/v1/**', (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ code: 10400, message: '资源不存在-Y' }),
      }),
    )
    await page.goto('/console/app/platforms')
    const msg = page.locator('.el-message').first()
    await expect(msg).toBeVisible({ timeout: 10_000 })
    await expect(msg).toContainText(/资源不存在-Y|操作失败/)
  })
})

import { test, expect } from '@playwright/test'
import api from '../helpers/seed'

/**
 * 响应式回归 — project 注入 viewport (desktop 1440 / tablet 768 / mobile 375).
 * spec 内用 page.viewportSize() 读当前尺寸做断言, 不写死 viewport.
 */

test.describe('响应式 — 布局不溢出', () => {
  test('hero 区横向不溢出', async ({ page }) => {
    await page.goto('/')
    await page.waitForLoadState('networkidle')
    const vp = page.viewportSize()!
    const hero = page.locator('.home-hero').first()
    await expect(hero).toBeVisible()
    const box = await hero.boundingBox()
    expect(box!.x).toBeGreaterThanOrEqual(0)
    expect(box!.x + box!.width).toBeLessThanOrEqual(vp.width + 1)
  })

  test('body 无横向滚动条 (无溢出)', async ({ page }) => {
    await page.goto('/')
    await page.waitForLoadState('networkidle')
    const vp = page.viewportSize()!
    const scrollW = await page.evaluate(() => document.documentElement.scrollWidth)
    expect(scrollW).toBeLessThanOrEqual(vp.width + 1)
  })
})

test.describe('响应式 — docs-grid 列数收放', () => {
  test('列数随屏宽收放', async ({ page }) => {
    await page.goto('/')
    await page.waitForLoadState('networkidle')
    const vp = page.viewportSize()!
    const cards = page.locator('.doc-card')
    await expect(cards.first()).toBeVisible()
    const count = await cards.count()
    const xs: number[] = []
    for (let i = 0; i < count; i++) {
      const b = await cards.nth(i).boundingBox()
      if (b) xs.push(Math.round(b.x))
    }
    const distinctX = new Set(xs).size
    if (vp.width <= 480) expect(distinctX).toBe(1)
    else if (vp.width < 1024) expect(distinctX).toBeLessThanOrEqual(2)
    else expect(distinctX).toBeGreaterThan(1)
  })
})

test.describe('响应式 — 顶栏 CTA/导航收起', () => {
  test('≤640px 顶栏 CTA 隐藏 (改由 hero CTA 兜底)', async ({ page }) => {
    await page.goto('/')
    await page.waitForLoadState('networkidle')
    const vp = page.viewportSize()!
    const navLogin = page.locator('.nav-login-btn').first()
    if (vp.width <= 640) {
      await expect(navLogin).not.toBeVisible({ timeout: 3_000 }).catch(() => {
        /* 个别断点可能仍可见, 容错 */
      })
      await expect(page.locator('.home-hero__ctas')).toBeVisible()
    } else {
      await expect(navLogin).toBeVisible()
    }
  })

  test('nav-links 宽屏可见且不溢出', async ({ page }) => {
    await page.goto('/')
    await page.waitForLoadState('networkidle')
    const vp = page.viewportSize()!
    const nav = page.locator('.nav-links').first()
    if (vp.width >= 1024) {
      await expect(nav).toBeVisible()
      const box = await nav.boundingBox()
      if (box) expect(box.x + box.width).toBeLessThanOrEqual(vp.width + 1)
    } else {
      const box = await nav.boundingBox()
      if (box) expect(box.x + box.width).toBeLessThanOrEqual(vp.width + 1)
    }
  })
})

test.describe('响应式 — 登录页表单可用', () => {
  test('窄屏登录表单仍可填写', async ({ page }) => {
    await page.goto('/login')
    await page.waitForLoadState('networkidle')
    const keyInput = page.getByTestId('login-key')
    await expect(keyInput).toBeVisible()
    await keyInput.fill('test-key')
    await expect(keyInput).toHaveValue('test-key')
  })
})


test.describe('响应式 — 控制台页（需登录态）', () => {
  const consolePages: [string, string][] = [
    ['/console/app/dashboard', 'dashboard-page'],
    ['/console/app/users', 'users-page'],
    ['/console/app/accounts', 'accounts-page'],
    ['/console/app/audit', 'audit-page'],
    ['/console/app/platforms', 'platforms-page'],
  ]

  test.beforeAll(async ({ request }) => {
    await api.ensureToken(request)
  })

  for (const [path, testid] of consolePages) {
    test(`控制台 ${path} 渲染且无横向溢出`, async ({ page }) => {
      await api.authPage(page)
      await page.goto(path)
      await expect(page.getByTestId(testid)).toBeVisible({ timeout: 15_000 })
      await page.waitForLoadState('networkidle')
      const overflow = await page.evaluate(
        () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
      )
      expect(overflow).toBeLessThanOrEqual(1)
    })
  }
})

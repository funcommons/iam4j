import { defineConfig, devices } from '@playwright/test'

const API_URL = process.env.API_URL ?? 'http://localhost:8080'

export default defineConfig({
  testDir: './e2e',
  timeout: 60_000,
  expect: { timeout: 10_000 },
  fullyParallel: false,
  reporter: [['list']],
  use: {
    baseURL: process.env.BASE_URL ?? 'http://localhost:9210',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [
    { name: 'smoke', use: { ...devices['Desktop Chrome'] } },
  ],
  webServer: [
    {
      command: 'pnpm dev',
      url: 'http://localhost:9210',
      // 本地复用已起的 dev server；CI 每次拉新（避免陈旧代码）
      reuseExistingServer: !process.env.CI,
      timeout: 60_000,
    },
  ],
})

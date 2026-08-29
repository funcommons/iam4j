import { defineConfig } from 'vitest/config'
import { resolve } from 'path'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': resolve(__dirname, 'src'),
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    // Node 22.4+ 实验性 webstorage 与 jsdom 冲突时 window.localStorage 丢失,
    // MemoryStorage 兜底 (见 src/test/setup-storage.ts);
    // SDK setup 注册 i18n/pinia/ElementPlus 全局插件 + matchMedia/ResizeObserver mock
    setupFiles: ['src/test/setup-storage.ts', 'src/components/sdk/__tests__/setup.ts'],
    exclude: ['node_modules/**', 'dist/**', 'e2e/**'],
  },
  coverage: {
    provider: 'v8',
    include: ['src/**'],
    // 逻辑层门禁（R4）：只锁我们owns的逻辑模块，UI 视图层由 Playwright e2e 覆盖不设阈
    thresholds: {
      'src/api/**': { lines: 80, branches: 70 },
      'src/utils/import-parser.ts': { lines: 100, branches: 100 },
      'src/locales/**': { lines: 100, branches: 100 },
    },
  },
})

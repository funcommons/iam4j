import { describe, it, expect, beforeEach } from 'vitest'
import { createApp } from 'vue'
import { createPinia, setActivePinia } from 'pinia'
import { createI18n } from 'vue-i18n'
import { useUserStore } from '@/store/user'
import { useSidebarNavItems } from '@/composables/useSidebarNavItems'

// 侧栏导航工厂 — 控制台 5 域 + 开发者入口, 平台项按角色显隐
// 用独立 createApp 挂载 (不经 VTU), 避开 SDK setup 注入的全局 pinia 干扰
const i18n = createI18n({
  legacy: false,
  locale: 'zh-CN',
  fallbackLocale: 'zh-CN',
  messages: {},
  missingWarn: false,
  fallbackWarn: false,
})

function navList(pinia: ReturnType<typeof createPinia>) {
  let items: { index: string; label: string; visible?: boolean }[] = []
  const app = createApp({
    setup() {
      items = useSidebarNavItems().value as typeof items
      return () => null
    },
  })
  app.use(i18n)
  app.use(pinia)
  const root = document.createElement('div')
  app.mount(root)
  app.unmount()
  return items
}

describe('useSidebarNavItems — iam4j 控制台导航', () => {
  let pinia: ReturnType<typeof createPinia>
  beforeEach(() => {
    localStorage.clear()
    pinia = createPinia()
    setActivePinia(pinia)
  })

  it('基础 5 项: 工作台/用户/账户/实名/平台 + 开发者', () => {
    const userStore = useUserStore()
    userStore.roles = ['SUPER_ADMIN']
    userStore.fetchUserInfo()

    const items = navList(pinia)
    expect(items.map((x) => x.index)).toEqual([
      '/console/app/dashboard',
      '/console/app/users',
      '/console/app/accounts',
      '/console/app/realname',
      '/console/app/platforms',
      '/console/app/audit',
      '/dev',
    ])
  })

  it('PLATFORM_ADMIN 可见平台项; ACCOUNT_ADMIN 隐藏', () => {
    const userStore = useUserStore()
    userStore.roles = ['ACCOUNT_ADMIN']
    userStore.fetchUserInfo()
    expect(navList(pinia).find((x) => x.index === '/console/app/platforms')?.visible).toBe(false)
    // 统一审计与平台管理同门槛（跨域视图不放给 ACCOUNT_ADMIN）
    expect(navList(pinia).find((x) => x.index === '/console/app/audit')?.visible).toBe(false)

    userStore.roles = ['PLATFORM_ADMIN']
    const pinia2 = createPinia()
    setActivePinia(pinia2)
    const store2 = useUserStore()
    store2.roles = ['PLATFORM_ADMIN']
    store2.fetchUserInfo()
    expect(navList(pinia2).find((x) => x.index === '/console/app/platforms')?.visible).toBe(true)
    expect(navList(pinia2).find((x) => x.index === '/console/app/audit')?.visible).toBe(true)
  })

  it('导航 label 已过 i18n (非空字符串)', () => {
    const userStore = useUserStore()
    userStore.roles = ['SUPER_ADMIN']
    userStore.fetchUserInfo()

    for (const item of navList(pinia)) {
      expect(typeof item.label).toBe('string')
      expect(item.label.length).toBeGreaterThan(0)
    }
  })
})

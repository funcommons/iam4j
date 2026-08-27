import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useUserStore } from '@/store/user'
import { useEmbedAuthStore } from '@/store/embedAuth'
import { isFeatureEnabled, type FeatureKey } from '@/config/features'
import { useEmbedParams } from '@/composables/useEmbedParams'
import i18n from '@/locales'
import { ElMessageBox } from 'element-plus'

const t = i18n.global.t

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/auth/Login.vue'),
    meta: { title: 'router.login', public: true, hideInMenu: true, layout: 'blank' }
  },
  {
    path: '/logout',
    name: 'Logout',
    component: () => import('@/views/auth/Logout.vue'),
    meta: { title: 'router.logout', public: true, hideInMenu: true, layout: 'blank' }
  },
  {
    path: '/',
    name: 'Portal',
    component: () => import('@/views/PortalHome.vue'),
    meta: { title: 'router.portal', public: true, hideInMenu: true, layout: 'blank' }
  },
  // —— iam4j 控制台（AppLayout 侧栏） — /console/app/* ——
  {
    path: '/console/app',
    component: () => import('@/layout/AppLayout.vue'),
    redirect: '/console/app/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'ConsoleDashboard',
        component: () => import('@/views/iam/Dashboard.vue'),
        meta: { title: 'router.console-dashboard', icon: 'Odometer' }
      },
      {
        path: 'users',
        name: 'ConsoleUsers',
        component: () => import('@/views/iam/Users.vue'),
        meta: { title: 'router.console-users', icon: 'User' }
      },
      {
        path: 'accounts',
        name: 'ConsoleAccounts',
        component: () => import('@/views/iam/Accounts.vue'),
        meta: { title: 'router.console-accounts', icon: 'Wallet' }
      },
      {
        path: 'accounts/:accountId',
        name: 'ConsoleAccountDetail',
        component: () => import('@/views/iam/AccountDetail.vue'),
        meta: { title: 'router.console-account-detail', icon: 'Wallet', hideInMenu: true }
      },
      {
        path: 'realname',
        name: 'ConsoleRealName',
        component: () => import('@/views/iam/RealName.vue'),
        meta: { title: 'router.console-realname', icon: 'Avatar' }
      },
      {
        path: 'platforms',
        name: 'ConsolePlatforms',
        component: () => import('@/views/iam/Platforms.vue'),
        // PLAT-* 管理端点需 PLATFORM_ADMIN（SUPER_ADMIN 由 store.can 兜底放行）
        meta: { title: 'router.console-platforms', icon: 'Link', roles: ['PLATFORM_ADMIN'] }
      },
      {
        path: 'audit',
        name: 'ConsoleAudit',
        component: () => import('@/views/iam/AuditCenter.vue'),
        // AUDIT-001 统一审计为跨域视图，仅管理端角色
        meta: { title: 'router.console-audit', icon: 'Document', roles: ['PLATFORM_ADMIN'] }
      }
    ]
  },
  // —— iam4j 控制台（嵌入单页, 无侧栏, postMessage 握手 / URL token） — /console/page/* ——
  {
    path: '/console/page',
    component: () => import('@/layout/PageLayout.vue'),
    meta: { layout: 'page' },
    redirect: '/console/page/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'ConsolePageDashboard',
        component: () => import('@/views/iam/Dashboard.vue'),
        meta: { title: 'router.console-dashboard', hideInMenu: true }
      },
      {
        path: 'users',
        name: 'ConsolePageUsers',
        component: () => import('@/views/iam/Users.vue'),
        meta: { title: 'router.console-users', hideInMenu: true }
      },
      {
        path: 'accounts',
        name: 'ConsolePageAccounts',
        component: () => import('@/views/iam/Accounts.vue'),
        meta: { title: 'router.console-accounts', hideInMenu: true }
      },
      {
        path: 'realname',
        name: 'ConsolePageRealName',
        component: () => import('@/views/iam/RealName.vue'),
        meta: { title: 'router.console-realname', hideInMenu: true }
      },
      {
        path: 'platforms',
        name: 'ConsolePagePlatforms',
        component: () => import('@/views/iam/Platforms.vue'),
        meta: { title: 'router.console-platforms', hideInMenu: true, roles: ['PLATFORM_ADMIN'] }
      }
    ]
  },
  // —— /dev 演示页 (16 个子页 + 1 个索引) — AppLayout 侧栏, URL 保持 /dev/* ——
  {
    path: '/dev',
    component: () => import('@/layout/AppLayout.vue'),
    children: [
      {
        path: '',
        name: 'DevIndex',
        component: () => import('@/views/dev/index.vue'),
        meta: { title: 'router.dev-index', icon: 'Tools', feature: 'dev' }
      },
      {
        path: 'inspiration',
        name: 'DevInspiration',
        component: () => import('@/views/dev/InspirationDemo.vue'),
        meta: { title: 'router.dev-inspiration', hideInMenu: true }
      },
      {
        path: 'users',
        name: 'DevUsers',
        component: () => import('@/views/dev/UsersDemo.vue'),
        meta: { title: 'router.dev-users', hideInMenu: true }
      },
      {
        path: 'statistics',
        name: 'DevStatistics',
        component: () => import('@/views/dev/StatisticsDemo.vue'),
        meta: { title: 'router.dev-statistics', hideInMenu: true }
      },
      {
        path: 'workspace',
        name: 'DevWorkspace',
        component: () => import('@/views/dev/WorkspaceDemo.vue'),
        meta: { title: 'router.dev-workspace', hideInMenu: true }
      },
      {
        path: 'profile',
        name: 'DevProfile',
        component: () => import('@/views/dev/ProfileDemo.vue'),
        meta: { title: 'router.dev-profile', hideInMenu: true }
      },
      {
        path: 'creator',
        name: 'DevCreator',
        component: () => import('@/views/dev/CreatorDemo.vue'),
        meta: { title: 'router.dev-creator', hideInMenu: true }
      },
      {
        path: 'detail',
        name: 'DevDetail',
        component: () => import('@/views/dev/DetailDemo.vue'),
        meta: { title: 'router.dev-detail', hideInMenu: true }
      },
      {
        path: 'templates',
        name: 'DevTemplates',
        component: () => import('@/views/dev/TemplatesDemo.vue'),
        meta: { title: 'router.dev-templates', hideInMenu: true }
      },
      {
        path: 'chat',
        name: 'DevChat',
        component: () => import('@/views/dev/ChatDemo.vue'),
        meta: { title: 'router.dev-chat', hideInMenu: true }
      },
      {
        path: 'form',
        name: 'DevForm',
        component: () => import('@/views/dev/FormDemo.vue'),
        meta: { title: 'router.dev-form', hideInMenu: true }
      },
      {
        path: 'search',
        name: 'DevSearch',
        component: () => import('@/views/dev/SearchDemo.vue'),
        meta: { title: 'router.dev-search', hideInMenu: true }
      },
      {
        path: 'notifications',
        name: 'DevNotifications',
        component: () => import('@/views/dev/NotificationsDemo.vue'),
        meta: { title: 'router.dev-notifications', hideInMenu: true }
      },
      {
        path: 'settings',
        name: 'DevSettings',
        component: () => import('@/views/dev/SettingsDemo.vue'),
        meta: { title: 'router.dev-settings', hideInMenu: true }
      },
      {
        path: 'kanban',
        name: 'DevKanban',
        component: () => import('@/views/dev/KanbanDemo.vue'),
        meta: { title: 'router.dev-kanban', hideInMenu: true }
      },
      {
        path: 'timeline',
        name: 'DevTimeline',
        component: () => import('@/views/dev/TimelineDemo.vue'),
        meta: { title: 'router.dev-timeline', hideInMenu: true }
      },
      {
        path: 'ux-demo',
        name: 'DevUxDemo',
        component: () => import('@/views/dev/UxDemo.vue'),
        meta: { title: 'router.dev-ux-demo', hideInMenu: true }
      },
      {
        path: 'embed-test',
        name: 'DevEmbedTest',
        component: () => import('@/views/dev/EmbedTestDemo.vue'),
        meta: { title: 'router.dev-embed-test', hideInMenu: true }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫
router.beforeEach(async (to, _from) => {
  const title = to.meta.title as string
  if (title) {
    document.title = `${t(title)} - ${t('app.name')}`
  }

  // 嵌入模式: 解析外观参数 (brand/mode/language), 即时生效不持久化
  const embed = useEmbedParams()
  embed.applyFromRoute(to)
  const userStore = useUserStore()

  // 嵌入模式 (基础级): URL 带 access_token → 写入 embedAuth + user store (/console/page/*)
  const urlToken = to.query.access_token
  if (typeof urlToken === 'string' && urlToken.length > 0) {
    const embedAuth = useEmbedAuthStore()
    embedAuth.setToken(urlToken, undefined)
    userStore.adoptToken(urlToken)
  }

  // 功能开关: 关闭的功能直接重定向到 /console/app/dashboard
  const feature = to.meta.feature as FeatureKey | undefined
  if (feature && !isFeatureEnabled(feature)) {
    return { path: '/console/app/dashboard', replace: true }
  }

  // /console/* 与 /dev/* 均需操作员会话
  const isProtected =
    to.path.startsWith('/console/') ||
    to.path === '/dev' ||
    to.path?.startsWith('/dev/')
  if (isProtected) {
    if (!userStore.hasToken) {
      return { path: '/login', query: to.fullPath !== '/' ? { redirect: to.fullPath } : undefined, replace: true }
    }
    // 本地合成操作员信息（无 /users/me 端点）
    if (!userStore.userInfo) {
      userStore.fetchUserInfo()
    }
    // /dev 演示页仅管理员可见（操作员恒为 ops）
    const isOpsRoute = to.path === '/dev' || to.path?.startsWith('/dev/')
    if (isOpsRoute && !userStore.userInfo?.ops) {
      return { path: '/login', replace: true }
    }
    // 路由级角色门槛（meta.roles；SUPER_ADMIN 全通）
    const required = to.meta.roles as string[] | undefined
    if (required && required.length > 0 && !userStore.can(...required)) {
      return { path: '/console/app/dashboard', replace: true }
    }
  }

  // 已登录操作员访问 /login → 直接回控制台
  if (to.path === '/login' && userStore.hasToken) {
    return { path: '/console/app/dashboard', replace: true }
  }

  return true
})

// 全局兜底: 任意路由变化都过一遍 dirty form registry (#2)
router.beforeEach(async (_to, _from) => {
  const dirty = dirtyFormRegistry.findDirty()
  if (dirty) {
    try {
      await ElMessageBox.confirm(
        i18n.global.t('ux.dirty-form.message'),
        i18n.global.t('ux.dirty-form.title'),
        {
          confirmButtonText: i18n.global.t('ux.dirty-form.discard'),
          cancelButtonText: i18n.global.t('ux.dirty-form.cancel'),
          type: 'warning',
        },
      )
      dirty.discard()
      return true
    } catch {
      return false
    }
  }
  return true
})

/**
 * 脏表单全局注册表 (#2 表单未保存提示 — 路由级兜底).
 * useDirtyForm 自动 register/unregister, 此处提供 findDirty 给 router guard 用.
 */
export const dirtyFormRegistry = {
  _forms: new Set<{ isDirty: () => boolean; discard: () => void }>(),

  register(form: { isDirty: () => boolean; discard: () => void }) {
    this._forms.add(form)
  },

  unregister(form: { isDirty: () => boolean; discard: () => void }) {
    this._forms.delete(form)
  },

  findDirty() {
    for (const f of this._forms) {
      if (f.isDirty()) return f
    }
    return null
  },
}

export default router

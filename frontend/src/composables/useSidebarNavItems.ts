/**
 * useSidebarNavItems — 项目侧 nav 工厂 (基于 SDK 底座).
 *
 * iam4j 控制台两组菜单:
 *   - 控制台: 工作台 / 用户 / 账户 / 实名审核 / 平台管理 (平台管理按角色显隐)
 *   - 开发者: /dev 演示页入口
 */
import { computed, type ComputedRef } from 'vue'
import type { Component } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  Odometer, User, Wallet, Avatar, Link, Tools, Document,
} from '@element-plus/icons-vue'
import type { NavItem } from '@/components/sdk'
import { useUserStore } from '@/store/user'

/** 默认展开的 sub-menu id 列表 (控制台为顶层叶子, 无 sub-menu) */
export const NAV_DEFAULT_OPENEDS: string[] = []

export function useSidebarNavItems(): ComputedRef<NavItem[]> {
  const { t } = useI18n()
  const userStore = useUserStore()

  return computed<NavItem[]>(() => [
    {
      index: '/console/app/dashboard',
      label: t('router.console-dashboard'),
      icon: Odometer as unknown as Component,
    },
    {
      index: '/console/app/users',
      label: t('router.console-users'),
      icon: User as unknown as Component,
    },
    {
      index: '/console/app/accounts',
      label: t('router.console-accounts'),
      icon: Wallet as unknown as Component,
    },
    {
      index: '/console/app/realname',
      label: t('router.console-realname'),
      icon: Avatar as unknown as Component,
    },
    {
      index: '/console/app/platforms',
      label: t('router.console-platforms'),
      icon: Link as unknown as Component,
      // PLAT-* 管理端点需 PLATFORM_ADMIN；SUPER_ADMIN 由 store.can 兜底放行
      visible: userStore.can('PLATFORM_ADMIN'),
    },
    {
      index: '/console/app/audit',
      label: t('router.console-audit'),
      icon: Document as unknown as Component,
      // 统一审计为跨域视图，仅管理端角色可见
      visible: userStore.can('PLATFORM_ADMIN'),
    },
    {
      index: '/dev',
      label: t('router.dev-index'),
      icon: Tools as unknown as Component,
      visible: !!userStore.userInfo?.ops,
    },
  ])
}

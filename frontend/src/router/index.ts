import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useUserStore } from '@/store/user'
import i18n from '@/locales'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/auth/Login.vue'),
    meta: { title: 'router.login', public: true, layout: 'blank' },
  },
  {
    path: '/',
    component: () => import('@/layout/AppLayout.vue'),
    children: [
      { path: '', name: 'Home', component: () => import('@/views/home/Home.vue'), meta: { title: 'router.home' } },
      { path: 'users', name: 'Users', component: () => import('@/views/user/Users.vue'), meta: { title: 'router.users' } },
      { path: 'realname', name: 'Realname', component: () => import('@/views/realname/RealnameReview.vue'), meta: { title: 'router.realname' } },
      { path: 'accounts', name: 'Accounts', component: () => import('@/views/account/Accounts.vue'), meta: { title: 'router.accounts' } },
      { path: 'accounts/:accountId/members', name: 'Members', component: () => import('@/views/membership/Members.vue'), meta: { title: 'router.members' } },
      // 平台管理端点需 PLATFORM_ADMIN（v1.4.1 角色校验）
      {
        path: 'platforms',
        name: 'Platforms',
        component: () => import('@/views/platform/Platforms.vue'),
        meta: { title: 'router.platforms', roles: ['SUPER_ADMIN', 'PLATFORM_ADMIN'] },
      },
    ],
  },
  { path: '/:pathMatch(.*)*', redirect: '/' },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to) => {
  const userStore = useUserStore()
  if (!to.meta.public && !userStore.hasToken) {
    return { name: 'Login', query: { redirect: to.fullPath } }
  }
  // 角色守卫：无所需角色直接回概览，避免进入满屏 403 的页面
  const required = (to.meta.roles as string[] | undefined) ?? []
  if (required.length > 0 && userStore.hasToken && !required.some((r) => userStore.can(r))) {
    return { name: 'Home' }
  }
  return true
})

router.afterEach((to) => {
  const key = (to.meta.title as string) || 'router.home'
  document.title = `${i18n.global.t(key)} · iam4j`
})

export default router

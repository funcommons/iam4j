<template>
  <div class="app-page dashboard-page" data-testid="dashboard-page">
    <FcSectionHeader :title="t('iam.dashboard-title')" :subtitle="t('iam.dashboard-subtitle')" />

    <!-- 会话概览: 操作员角色 + 快速入口 -->
    <FcSection class="dash-session">
      <div class="dash-session-main">
        <div class="dash-session-hello">{{ t('iam.dashboard-hello') }}</div>
        <div class="dash-session-roles">
          <FcTag v-for="r in userStore.roles" :key="r" color="primary" size="sm" data-testid="role-tag">{{ r }}</FcTag>
        </div>
      </div>
      <div v-if="platformTotal !== null" class="dash-session-stat">
        <div class="stat-value">{{ platformTotal }}</div>
        <div class="stat-label">{{ t('iam.dashboard-platform-total') }}</div>
      </div>
    </FcSection>

    <FcSection>
      <div class="dash-grid">
        <router-link v-for="item in navItems" :key="item.path" :to="item.path" class="dash-card" :data-testid="item.testid">
          <div class="dash-card-icon">
            <i :class="`ri-${item.icon}`" />
          </div>
          <div class="dash-card-info">
            <h3>{{ item.title }}</h3>
            <p>{{ item.desc }}</p>
          </div>
        </router-link>
      </div>
    </FcSection>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref, computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { FcSectionHeader, FcSection, FcTag } from '@/components/sdk'
import { useUserStore } from '@/store/user'
import { adminListPlatforms } from '@/api/platform'

defineOptions({ name: 'ConsoleDashboard' })

const { t } = useI18n()
const userStore = useUserStore()

// 平台总数是真实端点 (PLAT-003 分页 total); 仅 PLATFORM_ADMIN 可见, 其余角色不请求
const platformTotal = ref<number | null>(null)

const navItems = computed(() => {
  const items = [
    { path: '/console/app/users', testid: 'dashboard-go-users', icon: 'group-line', title: t('router.console-users'), desc: t('iam.dashboard-users-desc') },
    { path: '/console/app/accounts', testid: 'dashboard-go-accounts', icon: 'wallet-3-line', title: t('router.console-accounts'), desc: t('iam.dashboard-accounts-desc') },
    { path: '/console/app/realname', testid: 'dashboard-go-realname', icon: 'shield-user-line', title: t('router.console-realname'), desc: t('iam.dashboard-realname-desc') },
  ]
  if (userStore.can('PLATFORM_ADMIN')) {
    items.push({
      path: '/console/app/platforms', testid: 'dashboard-go-platforms', icon: 'links-line',
      title: t('router.console-platforms'), desc: t('iam.dashboard-platforms-desc'),
    })
  }
  return items
})

onMounted(async () => {
  if (!userStore.can('PLATFORM_ADMIN')) return
  try {
    const vo = await adminListPlatforms(1, 1)
    platformTotal.value = Number(vo?.total ?? 0)
  } catch {
    // 静默: 概览数字缺失不阻塞工作台
  }
})
</script>

<style scoped lang="scss">
.dashboard-page {
  display: flex;
  flex-direction: column;
  gap: var(--app-block-mb);
  min-width: 0;
}

.dash-session {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.dash-session-hello {
  font-size: 18px;
  font-weight: 600;
  color: var(--app-text);
  margin-bottom: 8px;
}

.dash-session-roles {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.dash-session-stat {
  text-align: center;
  min-width: 88px;
}

.stat-value {
  font-size: 28px;
  font-weight: 700;
  color: var(--app-color-primary);
  font-variant-numeric: tabular-nums;
}

.stat-label {
  font-size: 12px;
  color: var(--app-text-tertiary);
}

.dash-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 14px;
}

.dash-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px 16px;
  border: 1px solid var(--app-separator);
  border-radius: 10px;
  text-decoration: none;
  color: inherit;
  transition: all 0.15s;
  cursor: pointer;
  background: var(--app-bg-card);

  &:hover {
    border-color: var(--app-color-primary);
    transform: translateY(-1px);
    box-shadow: 0 4px 14px rgba(0, 0, 0, 0.06);
  }
}

.dash-card-icon {
  width: 46px;
  height: 46px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  background: color-mix(in srgb, var(--app-color-primary) 12%, transparent);
  color: var(--app-color-primary);
  flex-shrink: 0;

  i { font-size: 24px; }
}

.dash-card-info {
  min-width: 0;

  h3 {
    margin: 0 0 4px;
    font-size: 15px;
    font-weight: 600;
    color: var(--app-text);
  }

  p {
    margin: 0;
    font-size: 12px;
    color: var(--app-text-tertiary);
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}
</style>

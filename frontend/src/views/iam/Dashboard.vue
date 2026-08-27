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

    <!-- 数据概览: 核心实体计数 + 待办（SUPER_ADMIN/PLATFORM_ADMIN 且统计端点可用时显示） -->
    <FcSection v-if="stats" class="dash-kpi-section">
      <template #header><span class="section-title">{{ t('iam.dashboard-overview') }}</span></template>
      <div class="kpi-row" data-testid="dashboard-kpis">
        <div v-for="kpi in kpiCards" :key="kpi.label" class="kpi-card">
          <div class="kpi-label">{{ kpi.label }}</div>
          <div class="kpi-value">{{ kpi.value.toLocaleString() }}</div>
        </div>
      </div>
      <div class="chart-row" data-testid="dash-charts">
        <div class="chart-block">
          <div class="chart-title">{{ t('iam.dashboard-chart-growth') }}</div>
          <v-chart :option="growthChartOption" autoresize style="height: 260px" />
        </div>
        <div class="chart-block">
          <div class="chart-title">{{ t('iam.dashboard-chart-type') }}</div>
          <v-chart :option="typeChartOption" autoresize style="height: 260px" />
        </div>
      </div>
      <div class="chart-block top-accounts">
        <div class="chart-title">{{ t('iam.dashboard-chart-top') }}</div>
        <v-chart v-if="stats.top_accounts_by_members.length" :option="topAccountsOption" autoresize style="height: 220px" />
        <FcEmpty v-else />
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
import VChart from 'vue-echarts'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent } from 'echarts/components'
import { FcSectionHeader, FcSection, FcTag, FcEmpty } from '@/components/sdk'
import { useUserStore } from '@/store/user'
import { adminListPlatforms } from '@/api/platform'
import { getConsoleStats, type ConsoleStatsVo } from '@/api/stats'
// 图表用法 COPY 自 /dev/statistics demo（基座能力复用）
use([CanvasRenderer, LineChart, BarChart, PieChart, GridComponent, TooltipComponent, LegendComponent])

defineOptions({ name: 'ConsoleDashboard' })

const { t } = useI18n()
const userStore = useUserStore()

// 平台总数是真实端点 (PLAT-003 分页 total); 仅 PLATFORM_ADMIN 可见, 其余角色不请求
const platformTotal = ref<number | null>(null)

// 聚合统计（GET /v1/stats/console）；ACCOUNT_ADMIN 无跨域权限 → 不请求，区块整体隐藏
const stats = ref<ConsoleStatsVo | null>(null)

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
    items.push({
      path: '/console/app/audit', testid: 'dashboard-go-audit', icon: 'file-list-2-line',
      title: t('router.console-audit'), desc: t('iam.dashboard-audit-desc'),
    })
  }
  return items
})

const kpiCards = computed(() => stats.value ? [
  { label: t('iam.dashboard-kpi-users'), value: stats.value.totals.users },
  { label: t('iam.dashboard-kpi-accounts'), value: stats.value.totals.accounts },
  { label: t('iam.dashboard-kpi-memberships'), value: stats.value.totals.memberships },
  { label: t('iam.dashboard-kpi-pending'), value: stats.value.totals.pending_real_name_changes },
] : [])

const growthChartOption = computed(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 40, right: 20, top: 16, bottom: 28 },
  xAxis: { type: 'category', data: stats.value?.users_created_daily.map((d) => d.date.slice(5)) ?? [], axisLabel: { fontSize: 10 } },
  yAxis: { type: 'value', minInterval: 1, axisLabel: { fontSize: 10 } },
  series: [{
    name: t('iam.dashboard-kpi-users'),
    type: 'line',
    data: stats.value?.users_created_daily.map((d) => d.count) ?? [],
    smooth: true,
    areaStyle: { opacity: 0.12 },
    itemStyle: { color: '#409eff' },
  }],
}))

const typeChartOption = computed(() => {
  const palette = ['#409eff', '#67c23a']
  return {
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, textStyle: { fontSize: 11 } },
    series: [{
      type: 'pie',
      radius: ['42%', '68%'],
      center: ['50%', '44%'],
      label: { formatter: '{b}\n{c}', fontSize: 11 },
      data: (stats.value?.account_type_distribution ?? []).map((d, i) => ({
        name: d.type === 'PERSONAL' ? t('iam.dashboard-type-personal')
          : d.type === 'ENTERPRISE' ? t('iam.dashboard-type-enterprise') : d.type,
        value: d.count,
        itemStyle: { color: palette[i % palette.length] },
      })),
    }],
  }
})

const topAccountsOption = computed(() => {
  const rows = [...(stats.value?.top_accounts_by_members ?? [])]
    .sort((a, b) => a.member_count - b.member_count)
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: 120, right: 24, top: 10, bottom: 20 },
    xAxis: { type: 'value', minInterval: 1, axisLabel: { fontSize: 10 } },
    yAxis: { type: 'category', data: rows.map((r) => r.name), axisLabel: { fontSize: 10 } },
    series: [{
      type: 'bar',
      data: rows.map((r) => r.member_count),
      itemStyle: { color: '#007aff', borderRadius: [0, 4, 4, 0] },
      barMaxWidth: 22,
    }],
  }
})

onMounted(async () => {
  if (!userStore.can('PLATFORM_ADMIN')) return
  try {
    const vo = await adminListPlatforms(1, 1)
    platformTotal.value = Number(vo?.total ?? 0)
  } catch {
    // 静默: 概览数字缺失不阻塞工作台
  }
  try {
    // 静默: 统计端点异常不阻塞工作台（迁移未执行/旧后端兼容）
    stats.value = await getConsoleStats()
  } catch {
    /* 区块保持隐藏 */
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

.section-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--app-text);
}

.kpi-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
  margin-bottom: 16px;

  @media (max-width: 768px) { grid-template-columns: repeat(2, 1fr); }
}

.kpi-card {
  background: var(--app-bg-card);
  border: 1px solid var(--app-separator);
  border-radius: var(--app-radius-md, 10px);
  padding: 14px 18px;
}

.kpi-label {
  font-size: 12px;
  color: var(--app-text-tertiary);
  margin-bottom: 6px;
}

.kpi-value {
  font-size: 26px;
  font-weight: 700;
  color: var(--app-text);
  font-variant-numeric: tabular-nums;
}

.chart-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  margin-bottom: 16px;

  @media (max-width: 1024px) { grid-template-columns: 1fr; }
}

.chart-block {
  min-width: 0;
}

.chart-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--app-text-secondary);
  margin-bottom: 4px;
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

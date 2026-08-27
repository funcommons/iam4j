<template>
  <div class="app-page realname-page" data-testid="realname-page">
    <FcSectionHeader :title="t('iam.realname-title')" :subtitle="t('iam.realname-subtitle')" />

    <FcFilterBar>
      <el-form :inline="true" class="filter-form" @submit.prevent>
        <el-form-item class="fc-form-item">
          <FcSelect
            v-model="mode"
            data-testid="realname-mode"
            :options="modeOptions"
            style="width: 190px"
          />
        </el-form-item>
        <el-form-item class="fc-form-item">
          <el-input
            class="fc-input"
            v-model="queryId"
            data-testid="realname-query-id"
            :placeholder="mode === 'account' ? t('iam.accounts-id-placeholder') : t('iam.users-id-placeholder')"
            clearable
            style="width: 260px"
            @keyup.enter="load"
          />
        </el-form-item>
        <el-form-item class="fc-form-item">
          <FcButton type="primary" data-testid="realname-search" :loading="loading" @click="load">
            <i class="ri-search-line" /> {{ t('common.search') }}
          </FcButton>
        </el-form-item>
      </el-form>
    </FcFilterBar>

    <!-- 企业实名（按 account_id）: 主体 + 变更单审批 + 日志 -->
    <template v-if="mode === 'account'">
      <FcSection v-loading="loading">
        <template v-if="accountId">
          <RealNamePanel :account-id="accountId" />
        </template>
        <FcEmpty v-else :description="t('iam.realname-empty-account')" />
      </FcSection>
    </template>

    <!-- 个人实名（按 user_id）: 只读详情 + 日志 -->
    <template v-else>
      <FcSection v-loading="loading">
        <el-alert v-if="error" type="error" :closable="false">{{ error.message }}</el-alert>
        <template v-if="personal">
          <el-descriptions :column="isMobile ? 1 : 2" border data-testid="realname-detail">
            <el-descriptions-item :label="t('iam.realname-type')">{{ personal.realname_type ?? '-' }}</el-descriptions-item>
            <el-descriptions-item :label="t('iam.users-status')">
              <FcTag :color="personal.status === 'APPROVED' ? 'success' : 'warning'" size="sm">
                {{ personal.status ?? '-' }}
              </FcTag>
            </el-descriptions-item>
            <el-descriptions-item :label="t('iam.realname-real-name')">{{ personal.real_name ?? '-' }}</el-descriptions-item>
            <el-descriptions-item :label="t('iam.realname-id-no')">{{ personal.id_no_masked ?? '-' }}</el-descriptions-item>
            <el-descriptions-item :label="t('iam.realname-submitted-at')">
              {{ formatDate(personal.submitted_at) }}
            </el-descriptions-item>
          </el-descriptions>

          <div class="logs-block">
            <div class="logs-title">{{ t('iam.realname-logs') }}</div>
            <el-table class="fc-table" :data="personalLogs" size="small" border>
              <el-table-column prop="action" label="action" width="130" />
              <el-table-column prop="status" :label="t('iam.users-status')" width="110" />
              <el-table-column prop="operator_id" label="operator" width="100" />
              <el-table-column prop="created_at" :label="t('iam.realname-submitted-at')" min-width="150">
                <template #default="{ row }">{{ formatDate(row.created_at) }}</template>
              </el-table-column>
              <template #empty><FcEmpty /></template>
            </el-table>
          </div>
        </template>
        <FcEmpty v-else-if="!loading" :description="t('iam.realname-empty-user')" />
      </FcSection>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  FcSectionHeader, FcSection, FcFilterBar, FcButton, FcSelect, FcTag, FcEmpty, toast,
} from '@/components/sdk'
import { useResponsive } from '@/composables'
import { getPersonalRealName, listPersonalRealNameLogs } from '@/api/realName'
import type { RealNameLogVo, UserRealNameDetailDto } from '@/api/types'
import RealNamePanel from './components/RealNamePanel.vue'

defineOptions({ name: 'ConsoleRealName' })

const { t } = useI18n()
const { isMobile } = useResponsive()

const mode = ref<'personal' | 'account'>('account')
const queryId = ref('')
const loading = ref(false)
const error = ref<Error | null>(null)

const personal = ref<UserRealNameDetailDto | null>(null)
const personalLogs = ref<RealNameLogVo[]>([])

const accountId = computed(() => (mode.value === 'account' && queryId.value.trim() ? queryId.value.trim() : ''))

const modeOptions = computed(() => [
  { label: t('iam.realname-mode-account'), value: 'account' },
  { label: t('iam.realname-mode-personal'), value: 'personal' },
])

const formatDate = (iso?: string | number) => (iso ? new Date(iso).toLocaleString() : '-')

async function load() {
  const id = queryId.value.trim()
  if (!id) {
    toast.warning(mode.value === 'account' ? t('iam.accounts-id-required') : t('iam.users-id-required'))
    return
  }
  loading.value = true
  error.value = null
  personal.value = null
  personalLogs.value = []
  if (mode.value === 'personal') {
    try {
      personal.value = await getPersonalRealName(id)
      try {
        const vo = await listPersonalRealNameLogs(id, 1, 50)
        personalLogs.value = vo?.records ?? []
      } catch { /* 日志缺失不阻塞 */ }
    } catch (e: unknown) {
      error.value = e instanceof Error ? e : new Error(String(e))
    } finally {
      loading.value = false
    }
  } else {
    // 企业模式由 RealNamePanel 自行加载
    loading.value = false
  }
}
</script>

<style scoped lang="scss">
.realname-page {
  display: flex;
  flex-direction: column;
  gap: var(--app-block-mb);
  min-width: 0;
}
.filter-form {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  :deep(.el-form-item) { margin-bottom: 8px; margin-right: 12px; }
}
.logs-block {
  margin-top: 18px;
}
.logs-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--app-text);
  margin-bottom: 8px;
}
</style>

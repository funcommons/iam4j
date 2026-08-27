<template>
  <div class="realname-panel" data-testid="realname-panel">
    <!-- 企业实名主体信息 -->
    <div class="panel-block">
      <div class="panel-block-title">{{ t('iam.realname-subject') }}</div>
      <el-table class="fc-table" :data="subjectRows" size="small" border v-loading="subjectLoading">
        <el-table-column prop="label" :label="t('iam.realname-field')" width="170" />
        <el-table-column prop="value" :label="t('iam.realname-value')" min-width="220" />
        <template #empty><FcEmpty :description="t('iam.realname-no-subject')" /></template>
      </el-table>
    </div>

    <!-- 变更单列表 + 审批操作 -->
    <div class="panel-block">
      <div class="panel-block-title">{{ t('iam.realname-changes') }}</div>
      <el-table class="fc-table" :data="changes" size="small" border v-loading="changesLoading" data-testid="realname-changes-table">
        <el-table-column prop="change_id" label="change_id" width="120">
          <template #default="{ row }"><code class="cell-id">{{ row.change_id }}</code></template>
        </el-table-column>
        <el-table-column :label="t('iam.realname-change-from')" min-width="140">
          <template #default="{ row }">{{ snapshotName(row.from_snapshot) }}</template>
        </el-table-column>
        <el-table-column :label="t('iam.realname-change-to')" min-width="140">
          <template #default="{ row }">{{ snapshotName(row.to_snapshot) }}</template>
        </el-table-column>
        <el-table-column :label="t('iam.users-status')" width="110">
          <template #default="{ row }">
            <FcTag :color="changeStatusColor(row.status)" size="sm">{{ row.status }}</FcTag>
          </template>
        </el-table-column>
        <el-table-column prop="reject_reason" :label="t('iam.realname-reject-reason')" min-width="120" show-overflow-tooltip />
        <el-table-column :label="t('iam.realname-submitted-at')" min-width="150">
          <template #default="{ row }">{{ formatDate(row.created_at) }}</template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" width="180" fixed="right">
          <template #default="{ row }">
            <FcButton v-if="row.status === 'PENDING'" link type="primary" @click="confirmChange(row)">
              {{ t('iam.realname-confirm') }}
            </FcButton>
            <FcButton v-if="row.status === 'CONFIRMED' && canApprove" link type="success" @click="approveChange(row)">
              {{ t('iam.realname-approve') }}
            </FcButton>
            <FcButton v-if="row.status === 'CONFIRMED' && canApprove" link type="danger" @click="rejectChange(row)">
              {{ t('iam.realname-reject') }}
            </FcButton>
          </template>
        </el-table-column>
        <template #empty><FcEmpty :description="t('iam.realname-no-changes')" /></template>
      </el-table>
    </div>

    <!-- 实名日志 -->
    <div class="panel-block">
      <div class="panel-block-title">{{ t('iam.realname-logs') }}</div>
      <el-table class="fc-table" :data="logs" size="small" border v-loading="logsLoading">
        <el-table-column prop="action" label="action" width="130" />
        <el-table-column prop="status" :label="t('iam.users-status')" width="110" />
        <el-table-column prop="operator_id" label="operator" width="100" />
        <el-table-column prop="created_at" :label="t('iam.realname-submitted-at')" min-width="150">
          <template #default="{ row }">{{ formatDate(row.created_at) }}</template>
        </el-table-column>
        <template #empty><FcEmpty /></template>
      </el-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessageBox } from 'element-plus'
import { FcButton, FcTag, FcEmpty, toast } from '@/components/sdk'
import { useUserStore } from '@/store/user'
import {
  approveRealNameChange,
  getAccountRealName,
  listAccountRealNameLogs,
  listRealNameChanges,
  rejectRealNameChange,
  confirmRealNameChange,
} from '@/api/realName'
import type { AccountRealNameDto, RealNameChangeDto, RealNameLogVo } from '@/api/types'

/**
 * 企业实名工作面板: 主体信息 + 变更单审批（REALNAME-006~010）+ 日志。
 * RealName.vue（独立审核页）与 AccountDetail.vue（实名 Tab）共用。
 */
defineOptions({ name: 'RealNamePanel' })

const props = defineProps<{ accountId: string }>()

const { t } = useI18n()
const userStore = useUserStore()

const canApprove = computed(() => userStore.can('PLATFORM_ADMIN'))

const subject = ref<AccountRealNameDto | null>(null)
const subjectLoading = ref(false)
const changes = ref<RealNameChangeDto[]>([])
const changesLoading = ref(false)
const logs = ref<RealNameLogVo[]>([])
const logsLoading = ref(false)

const formatDate = (iso?: string | number) => (iso ? new Date(iso).toLocaleString() : '-')

const subjectRows = computed(() => {
  if (!subject.value) return []
  const s = subject.value
  return [
    { label: t('iam.realname-type'), value: s.realname_type ?? '-' },
    { label: t('iam.users-status'), value: s.status ?? '-' },
    { label: t('iam.realname-enterprise-name'), value: s.enterprise_name ?? '-' },
    { label: t('iam.realname-license'), value: s.license_no_masked ?? '-' },
    { label: t('iam.realname-legal-person'), value: s.legal_person_name ?? '-' },
  ]
})

const snapshotName = (snap?: Record<string, unknown>) => {
  const name = snap?.enterprise_name ?? snap?.real_name
  return typeof name === 'string' && name ? name : '-'
}

const changeStatusColor = (s?: string) => {
  switch (s) {
    case 'APPROVED': return 'success'
    case 'REJECTED': return 'danger'
    case 'CONFIRMED': return 'primary'
    case 'PENDING': return 'warning'
    default: return 'gray'
  }
}

async function loadAll() {
  const id = props.accountId
  if (!id) return
  subjectLoading.value = true
  changesLoading.value = true
  logsLoading.value = true
  try {
    subject.value = await getAccountRealName(id)
  } catch {
    subject.value = null
  } finally {
    subjectLoading.value = false
  }
  try {
    const vo = await listRealNameChanges(id, 1, 50)
    changes.value = vo?.records ?? []
  } catch {
    changes.value = []
  } finally {
    changesLoading.value = false
  }
  try {
    const vo = await listAccountRealNameLogs(id, 1, 50)
    logs.value = vo?.records ?? []
  } catch {
    logs.value = []
  } finally {
    logsLoading.value = false
  }
}

watch(() => props.accountId, (id) => {
  if (id) void loadAll()
}, { immediate: true })

async function confirmChange(row: RealNameChangeDto) {
  try {
    await confirmRealNameChange(props.accountId, row.change_id!)
    toast.success(t('iam.realname-confirmed'))
    void loadAll()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  }
}

async function approveChange(row: RealNameChangeDto) {
  // P2-4 敏感操作二次确认（审批通过企业实名变更不可逆）
  try {
    await ElMessageBox.confirm(
      t('iam.realname-approve-confirm'),
      t('iam.realname-approve'),
      { confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel'), type: 'warning' },
    )
  } catch {
    return
  }
  try {
    await approveRealNameChange(props.accountId, row.change_id!)
    toast.success(t('iam.realname-approved'))
    void loadAll()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  }
}

async function rejectChange(row: RealNameChangeDto) {
  let reason = ''
  try {
    const { value } = await ElMessageBox.prompt(t('iam.realname-reject-prompt'), t('iam.realname-reject'), {
      confirmButtonText: t('common.confirm'),
      cancelButtonText: t('common.cancel'),
      inputValidator: (v: string) => (v && v.trim() ? true : t('iam.realname-reject-reason-required')),
    })
    reason = value.trim()
  } catch {
    return
  }
  try {
    await rejectRealNameChange(props.accountId, row.change_id!, reason)
    toast.success(t('iam.realname-rejected'))
    void loadAll()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  }
}
</script>

<style scoped lang="scss">
.realname-panel {
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.panel-block-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--app-text);
  margin-bottom: 8px;
}
.cell-id {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
  padding: 1px 6px;
  background: var(--app-bg-muted, #f5f5f7);
  border-radius: 4px;
  color: var(--app-text);
}
</style>

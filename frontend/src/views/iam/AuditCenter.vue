<template>
  <div class="app-page audit-page" data-testid="audit-page">
    <FcSectionHeader :title="t('iam.audit-title')" :subtitle="t('iam.audit-subtitle')" />

    <FcFilterBar>
      <el-form :inline="true" class="filter-form" @submit.prevent>
        <el-form-item class="fc-form-item">
          <FcSelect
            v-model="source"
            data-testid="audit-source"
            :options="sourceOptions"
            :placeholder="t('iam.audit-source-placeholder')"
            clearable
            style="width: 180px"
          />
        </el-form-item>
        <el-form-item class="fc-form-item">
          <el-input
            class="fc-input"
            v-model="action"
            data-testid="audit-keyword"
            :placeholder="t('iam.audit-action-placeholder')"
            clearable
            style="width: 200px"
            @keyup.enter="search"
          />
        </el-form-item>
        <el-form-item class="fc-form-item">
          <el-date-picker
            v-model="range"
            data-testid="audit-range"
            type="daterange"
            value-format="x"
            :start-placeholder="t('iam.audit-from')"
            :end-placeholder="t('iam.audit-to')"
            style="width: 260px"
          />
        </el-form-item>
        <el-form-item class="fc-form-item">
          <FcButton type="primary" data-testid="audit-search" :loading="loading" @click="search">
            <i class="ri-search-line" /> {{ t('common.search') }}
          </FcButton>
          <FcButton data-testid="audit-reload" @click="reload(true)">
            <i class="ri-refresh-line" /> {{ t('common.reset') }}
          </FcButton>
          <FcButton plain data-testid="audit-export" :loading="exporting" @click="exportCsv">
            <i class="ri-download-line" /> {{ t('iam.audit-export') }}
          </FcButton>
        </el-form-item>
      </el-form>
    </FcFilterBar>

    <FcSection>
      <el-table class="fc-table" v-loading="loading" :data="rows" data-testid="audit-table" stripe :max-height="560">
        <el-table-column :label="t('iam.audit-time')" min-width="170">
          <template #default="{ row }">{{ formatDateTime(row.created_at) }}</template>
        </el-table-column>
        <el-table-column :label="t('iam.audit-source')" width="130" align="center">
          <template #default="{ row }">
            <FcTag :color="SOURCE_COLORS[row.source as AuditSource] ?? 'gray'" size="sm">{{ row.source }}</FcTag>
          </template>
        </el-table-column>
        <el-table-column prop="action" label="action" min-width="140">
          <template #default="{ row }"><code class="cell-id">{{ row.action }}</code></template>
        </el-table-column>
        <el-table-column prop="target_id" :label="t('iam.audit-target')" width="150">
          <template #default="{ row }"><FcCopyable :value="row.target_id || '-'" /></template>
        </el-table-column>
        <el-table-column prop="actor_id" :label="t('iam.audit-actor')" width="110">
          <template #default="{ row }"><code class="cell-id">{{ row.actor_id || '-' }}</code></template>
        </el-table-column>
        <el-table-column prop="summary" :label="t('iam.audit-summary')" min-width="200" show-overflow-tooltip />
        <el-table-column prop="trace_id" :label="'trace_id'" min-width="150" show-overflow-tooltip>
          <template #default="{ row }"><code class="cell-id">{{ row.trace_id || '-' }}</code></template>
        </el-table-column>
        <template #empty><FcEmpty /></template>
      </el-table>
      <FcPagination
        v-model:current-page="pagination.page"
        v-model:page-size="pagination.size"
        :total="total"
        @current-change="(p: number) => onPage(p)"
      />
    </FcSection>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, computed } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  FcSectionHeader, FcSection, FcFilterBar, FcButton, FcTag, FcEmpty, FcCopyable,
  FcSelect, FcPagination, toast,
} from '@/components/sdk'
import { listAuditLogs, type AuditSource, type AuditLogVo } from '@/api/audit'
import { formatDateTime } from '@/utils/date'

defineOptions({ name: 'ConsoleAuditCenter' })

const { t } = useI18n()

// 页面骨架 COPY 自 Platforms.vue（审计中心为同一形态：过滤条 + 表格 + 分页）
const rows = ref<AuditLogVo[]>([])
const total = ref(0)
const loading = ref(false)
const exporting = ref(false)

const source = ref('')
const action = ref('')
// el-date-picker value-format="x" → [startMs, endMs]
const range = ref<[number, number] | null>(null)
const pagination = reactive({ page: 1, size: 20 })

// FcTag 颜色取值见 display/FcTag.vue 的 TagColor 联合类型
const SOURCE_COLORS = {
  ACCOUNT: 'primary',
  REALNAME: 'warning',
  MEMBERSHIP: 'success',
  PLATFORM: 'brand',
  CONSOLE: 'gray',
} as const satisfies Record<AuditSource, string>

const sourceOptions = computed(() => [
  { label: t('iam.audit-source-account'), value: 'ACCOUNT' },
  { label: t('iam.audit-source-realname'), value: 'REALNAME' },
  { label: t('iam.audit-source-membership'), value: 'MEMBERSHIP' },
  { label: t('iam.audit-source-platform'), value: 'PLATFORM' },
  { label: t('iam.audit-source-console'), value: 'CONSOLE' },
])

function buildParams() {
  return {
    source: source.value || undefined,
    action: action.value.trim() || undefined,
    from: range.value ? new Date(range.value[0]).toISOString() : undefined,
    to: range.value ? new Date(range.value[1]).toISOString() : undefined,
    page: pagination.page,
    size: pagination.size,
  }
}

async function reload(reset?: boolean) {
  if (reset) {
    source.value = ''
    action.value = ''
    range.value = null
    pagination.page = 1
  }
  loading.value = true
  try {
    const vo = await listAuditLogs(buildParams())
    rows.value = vo?.records ?? []
    total.value = Number(vo?.total ?? 0)
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    loading.value = false
  }
}

onMounted(() => void reload())

function search() {
  pagination.page = 1
  void reload()
}

function onPage(p: number) {
  pagination.page = p
  void reload()
}

/**
 * 导出当前过滤条件的全量记录（翻页循环拉取，上限 10000 行）。
 * 走查询接口客户端拼 CSV，避免为导出另开文件流端点。
 */
async function exportCsv() {
  exporting.value = true
  try {
    const size = 500
    const collected: AuditLogVo[] = []
    for (let page = 1; page <= 20 && collected.length < 10000; page++) {
      const vo = await listAuditLogs({ ...buildParams(), page, size })
      const batch = vo?.records ?? []
      collected.push(...batch)
      if (!vo?.records?.length || collected.length >= Number(vo?.total ?? 0)) break
    }
    if (!collected.length) {
      toast.warning(t('common.no-data'))
      return
    }
    const header = `created_at,source,action,target_id,actor_id,trace_id,summary\n`
    const escape = (v: unknown) => `"${String(v ?? '').split('"').join('""')}"`
    const body = collected.map((r) =>
      [r.created_at, r.source, r.action, r.target_id, r.actor_id, r.trace_id, r.summary].map(escape).join(','),
    ).join('\n')
    // \ufeff BOM 让 Excel 正确识别 UTF-8 中文
    const blob = new Blob(['\ufeff' + header + body], { type: 'text/csv;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `audit_logs_${new Date().toISOString().slice(0, 10)}.csv`
    a.click()
    URL.revokeObjectURL(url)
    toast.success(`${t('iam.audit-exported')}: ${collected.length}`)
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    exporting.value = false
  }
}
</script>

<style scoped lang="scss">
.audit-page {
  display: flex;
  flex-direction: column;
  gap: var(--app-block-mb);
  min-width: 0;
}

.filter-form {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.cell-id {
  font-size: 12px;
  color: var(--app-text-secondary);
}
</style>

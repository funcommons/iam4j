<template>
  <div class="changelogs-tab" data-testid="changelogs-tab">
    <el-table class="fc-table" :data="rows" v-loading="loading" stripe>
      <el-table-column prop="log_id" label="log_id" width="140">
        <template #default="{ row }"><code class="cell-id">{{ row.log_id }}</code></template>
      </el-table-column>
      <el-table-column prop="action" label="action" width="160" />
      <el-table-column prop="operator_id" label="operator" width="100" />
      <el-table-column prop="detail" :label="t('iam.logs-detail')" min-width="200" show-overflow-tooltip />
      <el-table-column prop="created_at" :label="t('iam.accounts-created-at')" min-width="160">
        <template #default="{ row }">{{ formatDate(row.created_at) }}</template>
      </el-table-column>
      <template #empty><FcEmpty :description="t('iam.logs-empty')" /></template>
    </el-table>

    <div class="pager-bar">
      <FcPagination
        v-model:current-page="pagination.page"
        v-model:page-size="pagination.size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, prev, pager, next"
        @current-change="onPage"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { FcEmpty, FcPagination, toast } from '@/components/sdk'
import { listAccountChangeLogs } from '@/api/account'
import type { AccountChangeLogDto } from '@/api/types'

/** 账户变更日志（ACCT-005，只读）。 */
defineOptions({ name: 'ChangeLogsTab' })

const props = defineProps<{ accountId: string }>()

const { t } = useI18n()

const rows = ref<AccountChangeLogDto[]>([])
const total = ref(0)
const loading = ref(false)
const pagination = reactive({ page: 1, size: 20 })

const formatDate = (iso?: string | number) => (iso ? new Date(iso).toLocaleString() : '-')

async function reload() {
  loading.value = true
  try {
    const vo = await listAccountChangeLogs(props.accountId, pagination.page, pagination.size)
    rows.value = vo?.records ?? []
    total.value = Number(vo?.total ?? 0)
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    loading.value = false
  }
}

onMounted(() => void reload())

function onPage(p: number) {
  pagination.page = p
  void reload()
}
</script>

<style scoped lang="scss">
.changelogs-tab {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.cell-id {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
  padding: 1px 6px;
  background: var(--app-bg-muted, #f5f5f7);
  border-radius: 4px;
  color: var(--app-text);
}
.pager-bar {
  display: flex;
  justify-content: flex-end;
  padding: 4px 0 0;
}
</style>

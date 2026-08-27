<template>
  <div class="members-tab" data-testid="members-tab">
    <FcFilterBar>
      <el-form :inline="true" class="filter-form" @submit.prevent>
        <el-form-item class="fc-form-item">
          <FcSelect
            v-model="statusFilter"
            :options="statusOptions"
            :placeholder="t('iam.members-status-filter')"
            clearable
            style="width: 140px"
            @change="reload"
          />
        </el-form-item>
        <el-form-item class="fc-form-item">
          <FcSelect
            v-model="roleFilter"
            :options="roleOptions"
            :placeholder="t('iam.members-role-filter')"
            clearable
            style="width: 150px"
            @change="reload"
          />
        </el-form-item>
        <el-form-item class="fc-form-item">
          <FcButton type="primary" plain data-testid="members-invite" :disabled="!canWrite" @click="inviteVisible = true">
            <i class="ri-user-add-line" /> {{ t('iam.members-invite') }}
          </FcButton>
          <FcButton plain data-testid="members-batch-import" :disabled="!canWrite" @click="importVisible = true">
            <i class="ri-upload-2-line" /> {{ t('iam.members-batch-import') }}
          </FcButton>
          <FcButton
            v-if="selection.length > 0"
            type="danger"
            plain
            data-testid="members-batch-remove"
            @click="batchRemove"
          >
            {{ t('iam.members-batch-remove') }} ({{ selection.length }})
          </FcButton>
        </el-form-item>
      </el-form>
    </FcFilterBar>

    <el-table
      class="fc-table"
      :data="rows"
      v-loading="loading"
      data-testid="members-table"
      stripe
      row-key="user_id"
      :max-height="560"
      @selection-change="onSelectionChange"
    >
      <el-table-column v-if="canWrite" type="selection" width="44" />
      <el-table-column prop="user_id" label="user_id" width="140">
        <template #default="{ row }"><code class="cell-id">{{ row.user_id }}</code></template>
      </el-table-column>
      <el-table-column prop="nickname" :label="t('iam.users-nickname')" min-width="120">
        <template #default="{ row }">{{ row.nickname ?? '-' }}</template>
      </el-table-column>
      <el-table-column :label="t('iam.members-role')" width="170">
        <template #default="{ row }">
          <FcSelect
            v-if="canWrite && row.status !== 'REMOVED'"
            :model-value="row.role_id"
            :options="roleOptions"
            size="small"
            style="width: 130px"
            @change="(v: string) => changeRole(row, v)"
          />
          <span v-else>{{ row.role_name ?? row.role_id }}</span>
        </template>
      </el-table-column>
      <el-table-column :label="t('iam.users-status')" width="110">
        <template #default="{ row }">
          <FcTag :color="memberStatusColor(row.status)" size="sm">{{ row.status }}</FcTag>
        </template>
      </el-table-column>
      <el-table-column prop="remark" :label="t('iam.members-remark')" min-width="110" show-overflow-tooltip />
      <el-table-column :label="t('iam.members-joined-at')" min-width="150">
        <template #default="{ row }">{{ formatDate(row.joined_at) }}</template>
      </el-table-column>
      <el-table-column :label="t('common.actions')" width="200" fixed="right">
        <template #default="{ row }">
          <FcButton
            v-if="canWrite && row.status === 'ACTIVE'"
            link
            type="warning"
            @click="changeStatus(row, 'SUSPENDED')"
          >
            {{ t('iam.members-suspend') }}
          </FcButton>
          <FcButton
            v-if="canWrite && row.status === 'SUSPENDED'"
            link
            type="success"
            @click="changeStatus(row, 'ACTIVE')"
          >
            {{ t('iam.members-activate') }}
          </FcButton>
          <FcButton link type="primary" @click="openAudit(row)">{{ t('iam.members-audit') }}</FcButton>
          <FcButton
            v-if="canWrite && row.status !== 'REMOVED'"
            link
            type="danger"
            data-testid="members-remove"
            @click="onRemoveMember(row)"
          >
            {{ t('iam.members-remove') }}
          </FcButton>
        </template>
      </el-table-column>
      <template #empty><FcEmpty :description="t('iam.members-empty')" /></template>
    </el-table>

    <div class="pager-bar">
      <FcPagination
        v-model:current-page="pagination.page"
        v-model:page-size="pagination.size"
        :total="total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="onSize"
        @current-change="onPage"
      />
    </div>

    <!-- 邀请成员 -->
    <FcDialog v-model:open="inviteVisible" :title="t('iam.members-invite')" width="440px">
      <el-form :model="inviteForm" label-width="80px" @submit.prevent>
        <el-form-item class="fc-form-item" label="user_id" required>
          <el-input class="fc-input" v-model="inviteForm.userId" data-testid="members-invite-user" @keyup.enter="doInvite" />
        </el-form-item>
        <el-form-item class="fc-form-item" :label="t('iam.members-role')" required>
          <FcSelect v-model="inviteForm.roleId" :options="roleOptions" data-testid="members-invite-role" />
        </el-form-item>
        <el-form-item class="fc-form-item" :label="t('iam.members-remark')">
          <el-input class="fc-input" v-model="inviteForm.remark" maxlength="100" />
        </el-form-item>
      </el-form>
      <template #footer>
        <FcButton @click="inviteVisible = false">{{ t('common.cancel') }}</FcButton>
        <FcButton type="primary" data-testid="members-invite-submit" :loading="inviting" @click="doInvite">
          {{ t('common.confirm') }}
        </FcButton>
      </template>
    </FcDialog>

    <!-- 批量导入（部分成功语义） -->
    <FcDialog v-model:open="importVisible" :title="t('iam.members-batch-import')" width="520px">
      <p class="import-hint">{{ t('iam.members-import-hint') }}</p>
      <el-input class="fc-input"
        v-model="importText"
        type="textarea"
        :rows="6"
        data-testid="members-import-text"
        :placeholder="`1001,11\n1002,12`"
      />
      <template #footer>
        <FcButton @click="importVisible = false">{{ t('common.cancel') }}</FcButton>
        <FcButton type="primary" data-testid="members-import-submit" :loading="importing" @click="doImport">
          {{ t('common.confirm') }}
        </FcButton>
      </template>
    </FcDialog>

    <!-- 成员审计抽屉 -->
    <FcDrawer v-model:open="auditVisible" :title="t('iam.members-audit-title')" direction="rtl" size="480px">
      <div v-if="auditUser" class="audit-user">user_id: <code class="cell-id">{{ auditUser }}</code></div>
      <el-table class="fc-table" :data="auditLogs" size="small" border v-loading="auditLoading">
        <el-table-column prop="action" label="action" width="150" />
        <el-table-column prop="operator_id" label="operator" width="100" />
        <el-table-column prop="created_at" :label="t('iam.realname-submitted-at')" min-width="150">
          <template #default="{ row }">{{ formatDate(row.created_at) }}</template>
        </el-table-column>
        <template #empty><FcEmpty /></template>
      </el-table>
    </FcDrawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessageBox } from 'element-plus'
import {
  FcFilterBar, FcButton, FcSelect, FcTag, FcEmpty, FcDialog, FcDrawer, FcPagination, toast,
} from '@/components/sdk'
import { useUserStore } from '@/store/user'
import {
  batchImportMembers,
  batchRemoveMembers,
  changeMemberRole,
  changeMemberStatus,
  inviteMember,
  listMemberAuditLogs,
  listRoles,
  pageMembers,
  removeMember,
} from '@/api/membership'
import type { MembershipAuditLogDto, MembershipDto, RoleDto } from '@/api/types'

/**
 * 账户成员管理: 分页/筛选 + 邀请 + 角色变更 + 停用恢复 + 批量导入/移除（部分成功）+ 审计。
 */
defineOptions({ name: 'MembersTab' })

const props = defineProps<{ accountId: string }>()

const { t } = useI18n()
const userStore = useUserStore()

const canWrite = computed(() => userStore.can('ACCOUNT_ADMIN'))

const rows = ref<MembershipDto[]>([])
const roles = ref<RoleDto[]>([])
const total = ref(0)
const loading = ref(false)
const pagination = reactive({ page: 1, size: 20 })
const statusFilter = ref('')
const roleFilter = ref('')
const selection = ref<MembershipDto[]>([])

const inviteVisible = ref(false)
const inviting = ref(false)
const inviteForm = reactive({ userId: '', roleId: '', remark: '' })

const importVisible = ref(false)
const importing = ref(false)
const importText = ref('')

const auditVisible = ref(false)
const auditLoading = ref(false)
const auditLogs = ref<MembershipAuditLogDto[]>([])
const auditUser = ref('')

const formatDate = (iso?: string) => (iso ? new Date(iso).toLocaleString() : '-')

const roleOptions = computed(() => roles.value.map((r) => ({
  label: r.display_name || r.name,
  value: r.role_id,
})))

const statusOptions = computed(() => [
  { label: t('iam.members-st.ACTIVE'), value: 'ACTIVE' },
  { label: t('iam.members-st.PENDING'), value: 'PENDING' },
  { label: t('iam.members-st.SUSPENDED'), value: 'SUSPENDED' },
  { label: t('iam.members-st.REMOVED'), value: 'REMOVED' },
])

const memberStatusColor = (s?: string) => {
  switch (s) {
    case 'ACTIVE': return 'success'
    case 'PENDING': return 'warning'
    case 'SUSPENDED': return 'danger'
    default: return 'gray'
  }
}

async function reload() {
  loading.value = true
  try {
    const vo = await pageMembers(props.accountId, {
      page: pagination.page,
      size: pagination.size,
      status: statusFilter.value || undefined,
      role_id: roleFilter.value || undefined,
    })
    rows.value = vo?.records ?? []
    total.value = Number(vo?.total ?? 0)
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    loading.value = false
  }
}

async function loadRoles() {
  try {
    roles.value = await listRoles(props.accountId)
    if (!inviteForm.roleId && roles.value.length > 0) {
      inviteForm.roleId = roles.value[0]!.role_id
    }
  } catch {
    roles.value = []
  }
}

onMounted(() => {
  void reload()
  void loadRoles()
})

function onPage(p: number) {
  pagination.page = p
  void reload()
}

function onSize(s: number) {
  pagination.size = s
  pagination.page = 1
  void reload()
}

function onSelectionChange(sel: MembershipDto[]) {
  selection.value = sel
}

async function doInvite() {
  if (!inviteForm.userId.trim() || !inviteForm.roleId) {
    toast.warning(t('iam.members-invite-invalid'))
    return
  }
  inviting.value = true
  try {
    await inviteMember(props.accountId, inviteForm.userId.trim(), inviteForm.roleId, inviteForm.remark.trim() || undefined)
    toast.success(t('iam.members-invited'))
    inviteVisible.value = false
    inviteForm.userId = ''
    inviteForm.remark = ''
    void reload()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    inviting.value = false
  }
}

async function doImport() {
  const items = importText.value
    .split('\n')
    .map((line) => line.trim())
    .filter(Boolean)
    .map((line): { user_id: string; role_id: string; remark?: string } => {
      const [user_id, role_id, ...rest] = line.split(',').map((x) => x.trim())
      return { user_id: user_id ?? '', role_id: role_id ?? '', remark: rest.join(',') || undefined }
    })
    .filter((x) => x.user_id && x.role_id)
  if (items.length === 0) {
    toast.warning(t('iam.members-import-invalid'))
    return
  }
  importing.value = true
  try {
    const res = await batchImportMembers(props.accountId, items)
    const failed = res?.failed?.length ?? 0
    if (failed > 0) {
      toast.warning(`${t('iam.members-import-partial')}: ${res?.succeeded ?? 0}/${items.length}, ${failed} ${t('iam.members-import-failed')}`)
    } else {
      toast.success(`${t('iam.members-imported')}: ${res?.succeeded ?? items.length}`)
    }
    importVisible.value = false
    importText.value = ''
    void reload()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    importing.value = false
  }
}

async function batchRemove() {
  const userIds = selection.value.map((m) => m.user_id)
  try {
    await ElMessageBox.confirm(
      `${t('iam.members-batch-remove-confirm')} (${userIds.join(', ')})`,
      t('iam.members-batch-remove'),
      { confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel'), type: 'warning' },
    )
  } catch {
    return
  }
  try {
    const res = await batchRemoveMembers(props.accountId, userIds)
    toast.success(`${t('iam.members-removed')}: ${res?.succeeded ?? 0}/${userIds.length}`)
    void reload()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  }
}

async function changeRole(row: MembershipDto, roleId: string) {
  if (roleId === row.role_id) return
  try {
    await changeMemberRole(props.accountId, row.user_id, roleId)
    toast.success(t('iam.members-role-changed'))
    void reload()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  }
}

async function changeStatus(row: MembershipDto, status: 'SUSPENDED' | 'ACTIVE') {
  try {
    await changeMemberStatus(props.accountId, row.user_id, status)
    toast.success(t('iam.members-status-changed'))
    void reload()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  }
}

async function onRemoveMember(row: MembershipDto) {
  try {
    await ElMessageBox.confirm(
      `${t('iam.members-remove-confirm')} user_id=${row.user_id}`,
      t('iam.members-remove'),
      { confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel'), type: 'warning' },
    )
  } catch {
    return
  }
  try {
    await removeMember(props.accountId, row.user_id)
    toast.success(t('iam.members-removed-one'))
    void reload()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  }
}

async function openAudit(row: MembershipDto) {
  auditUser.value = row.user_id
  auditVisible.value = true
  auditLoading.value = true
  auditLogs.value = []
  try {
    const vo = await listMemberAuditLogs(props.accountId, row.user_id, 1, 50)
    auditLogs.value = vo?.records ?? []
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    auditLoading.value = false
  }
}
</script>

<style scoped lang="scss">
.members-tab {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.filter-form {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  :deep(.el-form-item) { margin-bottom: 8px; margin-right: 12px; }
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
.import-hint {
  margin: 0 0 10px;
  font-size: 13px;
  color: var(--app-text-tertiary);
}
.audit-user {
  font-size: 14px;
  margin-bottom: 10px;
  color: var(--app-text);
}
</style>

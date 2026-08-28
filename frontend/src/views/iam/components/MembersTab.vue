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
          <FcButton plain data-testid="members-invitations" @click="openInvitations">
            <i class="ri-mail-send-line" /> {{ t('iam.members-invitations') }}
          </FcButton>
          <FcButton
            v-if="selection.length > 0"
            type="warning"
            plain
            data-testid="members-batch-role"
            @click="batchRoleVisible = true"
          >
            {{ t('iam.members-batch-role') }} ({{ selection.length }})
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
        <template #default="{ row }"><FcCopyable :value="row.user_id" /></template>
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
    <FcDialog :close-on-click-modal="false" v-model:open="inviteVisible" :title="t('iam.members-invite')" width="440px">
      <el-form ref="inviteFormRef" :model="inviteForm" :rules="inviteRules" label-width="80px" @submit.prevent>
        <el-form-item class="fc-form-item" label="user_id" prop="userId">
          <el-input class="fc-input" v-model="inviteForm.userId" data-testid="members-invite-user"
            :placeholder="t('iam.members-invite-user-ph')" @keyup.enter="doInvite" />
        </el-form-item>
        <el-form-item class="fc-form-item" :label="t('iam.members-role')" prop="roleId">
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

    <!-- 批量导入（部分成功语义；P2-2：文件上传 + 解析预览 + 失败行下载） -->
    <FcDialog :close-on-click-modal="false" v-model:open="importVisible" :title="t('iam.members-batch-import')" width="640px">
      <p class="import-hint">{{ t('iam.members-import-hint') }}</p>
      <div class="import-toolbar">
        <el-upload
          :auto-upload="false"
          :show-file-list="false"
          accept=".csv,.txt"
          :on-change="onImportFileChange"
          data-testid="members-import-file"
        >
          <FcButton plain>
            <i class="ri-folder-upload-line" /> {{ t('iam.members-import-choose-file') }}
          </FcButton>
        </el-upload>
        <FcButton link type="primary" data-testid="members-import-template" @click="downloadTemplate">
          <i class="ri-download-line" /> {{ t('iam.members-import-template') }}
        </FcButton>
      </div>
      <div class="import-default-role">
        <span class="import-default-label">{{ t('iam.members-import-default-role') }}</span>
        <div data-testid="members-import-default-role">
          <FcSelect
            v-model="importDefaultRoleId"
            :options="roleOptions"
            clearable
            :placeholder="t('iam.members-import-default-role-ph')"
            style="width: 240px"
          />
        </div>
      </div>
      <el-input class="fc-input"
        v-model="importText"
        type="textarea"
        :rows="6"
        data-testid="members-import-text"
        :placeholder="`13800000001,管理员\n13900000002,12,备注`"
        @input="importFailures = null"
      />

      <!-- 解析预览：合法/非法行实时标红 -->
      <div v-if="previewRows.length" class="import-preview" data-testid="members-import-preview">
        <div class="preview-summary" :class="{ warn: invalidCount > 0 }" data-testid="members-import-summary">
          <i :class="invalidCount > 0 ? 'ri-error-warning-line' : 'ri-checkbox-circle-line'" />
          {{ t('iam.members-import-valid-n', { n: validCount }) }}
          <template v-if="invalidCount > 0"> · {{ t('iam.members-import-invalid-n', { n: invalidCount }) }}</template>
        </div>
        <el-table class="fc-table" :data="previewRows" size="small" :max-height="200"
          :row-class-name="previewRowClass">
          <el-table-column prop="line" label="#" width="48" />
          <el-table-column prop="phone" :label="t('iam.members-import-col-phone')" min-width="130" />
          <el-table-column prop="roleId" label="role_id" min-width="90" />
          <el-table-column prop="remark" :label="t('iam.platforms-remark')" min-width="110" show-overflow-tooltip />
          <el-table-column :label="t('iam.members-import-col-status')" width="140">
            <template #default="{ row }">
              <FcTag v-if="row.valid" color="success" size="sm">{{ t('iam.members-import-row-ok') }}</FcTag>
              <span v-else class="cell-error">{{ row.error === 'phone' ? t('iam.members-import-error-phone') : t('iam.members-import-error-role') }}</span>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <!-- 部分失败明细（提交后展示，可下载） -->
      <div v-if="importFailures && importFailures.length" class="import-failures" data-testid="members-import-failures">
        <div class="preview-summary warn">
          <i class="ri-close-circle-line" />
          {{ t('iam.members-import-failures', { n: importFailures.length }) }}
        </div>
        <el-table class="fc-table" :data="importFailures" size="small" :max-height="160">
          <el-table-column prop="key" :label="t('iam.members-import-col-phone')" min-width="130" />
          <el-table-column prop="error_code" label="code" width="80" />
          <el-table-column prop="message" :label="t('common.error')" min-width="180" show-overflow-tooltip />
        </el-table>
        <FcButton link type="primary" data-testid="members-import-download-failures" @click="downloadFailures">
          <i class="ri-download-line" /> {{ t('iam.members-import-download-failures') }}
        </FcButton>
      </div>

      <template #footer>
        <FcButton @click="importVisible = false">{{ t('common.cancel') }}</FcButton>
        <FcButton type="primary" data-testid="members-import-submit" :loading="importing"
          :disabled="validCount === 0 && previewRows.length > 0" @click="doImport">
          {{ t('common.confirm') }}<template v-if="validCount > 0">&nbsp;({{ validCount }})</template>
        </FcButton>
      </template>
    </FcDialog>

    <!-- 批量改角色（MEMB-021） -->
    <FcDialog :close-on-click-modal="false" v-model:open="batchRoleVisible" :title="t('iam.members-batch-role')" width="420px">
      <p class="import-hint">{{ t('iam.members-batch-role-hint', { n: selection.length }) }}</p>
      <FcSelect v-model="batchRoleId" :options="roleOptions" data-testid="members-batch-role-select" />
      <template #footer>
        <FcButton @click="batchRoleVisible = false">{{ t('common.cancel') }}</FcButton>
        <FcButton type="primary" data-testid="members-batch-role-submit" :loading="batchRoleSaving" @click="doBatchRole">
          {{ t('common.confirm') }}
        </FcButton>
      </template>
    </FcDialog>

    <!-- 邀请记录抽屉（MEMB-007） -->
    <FcDrawer v-model:open="invitationsVisible" :title="t('iam.members-invitations')" direction="rtl" size="520px">
      <el-table class="fc-table" :data="invitations" size="small" border v-loading="invitationsLoading" data-testid="invitations-table">
        <el-table-column prop="invitation_id" label="invitation_id" width="150">
          <template #default="{ row }"><FcCopyable :value="row.invitation_id" /></template>
        </el-table-column>
        <el-table-column prop="user_id" label="user_id" width="120" />
        <el-table-column :label="t('iam.members-role')" min-width="110">
          <template #default="{ row }">{{ roleName(row.role_id) }}</template>
        </el-table-column>
        <el-table-column :label="t('iam.users-status')" width="100">
          <template #default="{ row }">
            <FcTag :color="row.status === 'PENDING' ? 'warning' : 'gray'" size="sm">{{ row.status }}</FcTag>
          </template>
        </el-table-column>
        <el-table-column prop="created_at" :label="t('iam.members-joined-at')" min-width="150">
          <template #default="{ row }">{{ formatDate(row.created_at) }}</template>
        </el-table-column>
        <template #empty><FcEmpty :description="t('iam.members-invitations-empty')" /></template>
      </el-table>
    </FcDrawer>

    <!-- 成员审计抽屉 -->
    <FcDrawer v-model:open="auditVisible" :title="t('iam.members-audit-title')" direction="rtl" size="480px">
      <div v-if="auditUser" class="audit-user">user_id: <FcCopyable :value="auditUser" /></div>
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
  FcFilterBar, FcButton, FcSelect, FcTag, FcEmpty, FcDialog, FcDrawer, FcPagination, FcCopyable, toast,
} from '@/components/sdk'
import { useUserStore } from '@/store/user'
import { resolveUserByPhone } from '@/api/user'
import { parseImportLines, toImportPayload, type ImportRow } from '@/utils/import-parser'
import {
  batchChangeMemberRole,
  batchImportMembers,
  batchRemoveMembers,
  changeMemberRole,
  changeMemberStatus,
  inviteMember,
  listInvitations,
  listMemberAuditLogs,
  listRoles,
  pageMembers,
  removeMember,
} from '@/api/membership'
import type { FormInstance, FormRules } from 'element-plus'
import type { InvitationDto, MembershipAuditLogDto, MembershipDto, RoleDto } from '@/api/types'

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
const inviteFormRef = ref<FormInstance>()
const inviteRules: FormRules = {
  userId: [{ required: true, message: t('iam.members-user-required'), trigger: 'blur' }],
  roleId: [{ required: true, message: t('iam.members-role-required'), trigger: 'change' }],
}

const importVisible = ref(false)
const importing = ref(false)
const importText = ref('')
/** 行内未指定角色时使用的默认角色（P1 人性化） */
const importDefaultRoleId = ref('')
/** 上次提交的失败行（部分成功时保留在对话框里展示，可下载）— 字段对齐 BatchMembersResponse.Failure 可选语义 */
const importFailures = ref<{ key?: string; error_code?: number; message?: string }[] | null>(null)

/** 角色别名表：display_name / name → role_id（导入行内可直接写角色名） */
const roleAlias = computed<Record<string, string>>(() => {
  const map: Record<string, string> = {}
  for (const r of roles.value) {
    if (r.display_name) map[r.display_name] = r.role_id
    if (r.name) map[r.name] = r.role_id
  }
  return map
})

/** 解析预览（P2-2/P1：粘贴与文件上传共用，含角色名解析与默认角色兜底） */
const previewRows = computed(() => parseImportLines(importText.value, {
  roleAlias: roleAlias.value,
  defaultRoleId: importDefaultRoleId.value,
}))
const validCount = computed(() => previewRows.value.filter((r) => r.valid).length)
const invalidCount = computed(() => previewRows.value.length - validCount.value)

/** 非法行标红（模板表达式不支持 TS 注解，具名函数） */
function previewRowClass({ row }: { row: ImportRow }) {
  return row.valid ? '' : 'row-invalid'
}

const auditVisible = ref(false)
const auditLoading = ref(false)
const auditLogs = ref<MembershipAuditLogDto[]>([])
const auditUser = ref('')

const batchRoleVisible = ref(false)
const batchRoleSaving = ref(false)
const batchRoleId = ref('')

const invitationsVisible = ref(false)
const invitationsLoading = ref(false)
const invitations = ref<InvitationDto[]>([])

const roleName = (roleId: string) =>
  roles.value.find((r) => r.role_id === roleId)?.display_name || roleId

const formatDate = (iso?: string | number) => (iso ? new Date(iso).toLocaleString() : '-')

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
  const valid = await inviteFormRef.value?.validate().then(() => true).catch(() => false)
  if (!valid) return

  // P1 人性化：输入手机号 → 先解析为 user_id（未注册则引导走批量导入自动建用户）
  let targetUserId = inviteForm.userId.trim()
  if (/^1[3-9]\d{9}$/.test(targetUserId)) {
    inviting.value = true
    try {
      const resolved = await resolveUserByPhone(targetUserId)
      if (!resolved) {
        toast.warning(t('iam.members-invite-user-notfound'))
        return
      }
      targetUserId = String(resolved.user_id)
      inviteForm.userId = targetUserId
    } catch (e: unknown) {
      toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
      return
    } finally {
      inviting.value = false
    }
  }

  inviting.value = true
  try {
    await inviteMember(props.accountId, targetUserId, inviteForm.roleId, inviteForm.remark.trim() || undefined)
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
  // 后端按手机号导入（不存在自动建用户）: { members: [{ phone, role_id, remark }] }
  const members = toImportPayload(previewRows.value)
  if (members.length === 0) {
    toast.warning(t('iam.members-import-invalid'))
    return
  }
  importing.value = true
  try {
    const res = await batchImportMembers(props.accountId, members)
    const okCount = res?.success_count ?? 0
    const failCount = res?.failure_count ?? 0
    if (failCount > 0) {
      const firstReason = res?.failures?.[0]?.message ?? ''
      toast.warning(`${t('iam.members-import-partial')}: ${okCount}/${members.length}, ${failCount} ${t('iam.members-import-failed')}${firstReason ? ` — ${firstReason}` : ''}`)
      // 部分失败：不关对话框，明细表 + 失败行下载（P2-2）
      importFailures.value = res?.failures ?? []
      void reload()
      return
    }
    importFailures.value = null
    importVisible.value = false
    importText.value = ''
    void reload()
    toast.success(`${t('iam.members-imported')}: ${okCount}`)
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    importing.value = false
  }
}

/** CSV/TXT 选择后读入同一 textarea（on-change auto-upload=false 不发请求） */
function onImportFileChange(file: { raw?: File | null }) {
  const f = file?.raw
  if (!f) return
  void f.text().then((txt) => {
    importText.value = txt
    importFailures.value = null
  })
}

function downloadCsvFile(filename: string, header: string, lines: string[]) {
  // \ufeff BOM 让 Excel 正确识别 UTF-8 中文
  const blob = new Blob(['\ufeff' + header + lines.join('\n')], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  a.click()
  URL.revokeObjectURL(url)
}

const escapeCsvCell = (v: unknown) => `"${String(v ?? '').split('"').join('""')}"`

function downloadTemplate() {
  downloadCsvFile('members_import_template.csv', 'phone,role_id,remark\n',
    ['13800000001,11,可选备注', '13900000002,12,'])
}

function downloadFailures() {
  if (!importFailures.value?.length) return
  downloadCsvFile('members_import_failures.csv', 'phone,error_code,message\n',
    importFailures.value.map((f) => [f.key ?? '', f.error_code ?? '', escapeCsvCell(f.message)].join(',')))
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
    toast.success(`${t('iam.members-removed')}: ${res?.success_count ?? 0}/${userIds.length}`)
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

async function doBatchRole() {
  if (!batchRoleId.value || selection.value.length === 0) {
    toast.warning(t('iam.members-batch-role-required'))
    return
  }
  batchRoleSaving.value = true
  try {
    const res = await batchChangeMemberRole(props.accountId, selection.value.map((m) => m.user_id), batchRoleId.value)
    toast.success(`${t('iam.members-role-changed')}: ${res?.success_count ?? 0}/${selection.value.length}`)
    batchRoleVisible.value = false
    void reload()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    batchRoleSaving.value = false
  }
}

async function openInvitations() {
  invitationsVisible.value = true
  invitationsLoading.value = true
  invitations.value = []
  try {
    invitations.value = await listInvitations(props.accountId)
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    invitationsLoading.value = false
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
.import-toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 10px;
}
.import-default-role {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}
.import-default-label {
  font-size: 13px;
  color: var(--app-text-secondary);
}
.import-preview,
.import-failures {
  margin-top: 12px;
}
.preview-summary {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 8px;
  font-size: 13px;
  color: var(--el-color-success);

  &.warn {
    color: var(--el-color-warning);
  }
}
.import-preview :deep(.row-invalid) {
  --el-table-tr-bg-color: var(--el-color-danger-light-9);
}
.cell-error {
  font-size: 12px;
  color: var(--el-color-danger);
}
.audit-user {
  font-size: 14px;
  margin-bottom: 10px;
  color: var(--app-text);
}
</style>

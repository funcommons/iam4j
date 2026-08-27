<template>
  <div class="app-page platforms-page" data-testid="platforms-page">
    <FcSectionHeader :title="t('iam.platforms-title')" :subtitle="t('iam.platforms-subtitle')" />

    <FcFilterBar>
      <el-form :inline="true" class="filter-form" @submit.prevent>
        <el-form-item class="fc-form-item">
          <el-input
            class="fc-input"
            v-model="keyword"
            data-testid="platforms-keyword"
            :placeholder="t('iam.platforms-keyword-placeholder')"
            clearable
            style="width: 220px"
            @keyup.enter="search"
          />
        </el-form-item>
        <el-form-item class="fc-form-item">
          <FcButton type="primary" data-testid="platforms-search" :loading="loading" @click="search">
            <i class="ri-search-line" /> {{ t('common.search') }}
          </FcButton>
          <FcButton data-testid="platforms-reload" @click="reload">
            <i class="ri-refresh-line" /> {{ t('common.reset') }}
          </FcButton>
          <FcButton type="primary" plain data-testid="platforms-create" @click="createVisible = true">
            <i class="ri-add-line" /> {{ t('iam.platforms-create') }}
          </FcButton>
        </el-form-item>
      </el-form>
    </FcFilterBar>

    <FcSection>
      <el-table class="fc-table" v-loading="loading" :data="rows" data-testid="platforms-table" stripe :max-height="560">
        <el-table-column prop="platform_id" label="platform_id" width="200">
          <template #default="{ row }"><FcCopyable :value="row.platform_id" /></template>
        </el-table-column>
        <el-table-column prop="platform_type" label="type" width="150" />
        <el-table-column prop="platform_name" :label="t('iam.platforms-name')" min-width="140" />
        <el-table-column :label="t('iam.platforms-active')" width="100" align="center">
          <template #default="{ row }">
            <FcTag :color="row.is_active ? 'success' : 'gray'" size="sm">
              {{ row.is_active ? t('iam.platforms-enabled') : t('iam.platforms-disabled') }}
            </FcTag>
          </template>
        </el-table-column>
        <el-table-column prop="bind_count_limit" :label="t('iam.platforms-bind-limit')" width="100" align="center" />
        <el-table-column prop="remark" :label="t('iam.platforms-remark')" min-width="120" show-overflow-tooltip />
        <el-table-column :label="t('iam.platforms-created-at')" min-width="160">
          <template #default="{ row }">{{ formatDate(row.created_at) }}</template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" width="220" fixed="right">
          <template #default="{ row }">
            <FcButton link type="primary" @click="toggle(row)">
              {{ row.is_active ? t('iam.platforms-disable') : t('iam.platforms-enable') }}
            </FcButton>
            <FcButton link type="primary" @click="openAudit(row)">{{ t('iam.platforms-audit') }}</FcButton>
            <FcButton link type="primary" data-testid="platforms-cred-btn" @click="openCredentials(row)">
              {{ t('iam.platcred-btn') }}
            </FcButton>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty-cta">
            <FcEmpty :description="t('iam.platforms-empty')" />
            <FcButton type="primary" plain data-testid="platforms-empty-create" @click="createVisible = true">
              <i class="ri-add-line" /> {{ t('iam.platforms-create') }}
            </FcButton>
          </div>
        </template>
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
    </FcSection>

    <!-- 新建平台 -->
    <FcDialog :close-on-click-modal="false" v-model:open="createVisible" :title="t('iam.platforms-create')" width="480px">
      <el-form ref="createFormRef" :model="form" :rules="createRules" label-width="110px">
        <el-form-item class="fc-form-item" label="platform_type" prop="platformType">
          <el-input class="fc-input" v-model="form.platformType" data-testid="platforms-create-type" :placeholder="t('iam.platforms-type-rule')" />
        </el-form-item>
        <el-form-item class="fc-form-item" :label="t('iam.platforms-name')" prop="platformName">
          <el-input class="fc-input" v-model="form.platformName" data-testid="platforms-create-name" maxlength="100" />
        </el-form-item>
        <el-form-item class="fc-form-item" :label="t('iam.platforms-bind-limit')">
          <el-input-number class="fc-input" v-model="form.bindCountLimit" :min="1" :max="99" />
        </el-form-item>
        <el-form-item class="fc-form-item" :label="t('iam.platforms-remark')">
          <el-input class="fc-input" v-model="form.remark" type="textarea" :rows="2" maxlength="200" />
        </el-form-item>
      </el-form>
      <template #footer>
        <FcButton @click="createVisible = false">{{ t('common.cancel') }}</FcButton>
        <FcButton type="primary" data-testid="platforms-create-submit" :loading="creating" @click="doCreate">
          {{ t('common.confirm') }}
        </FcButton>
      </template>
    </FcDialog>

    <!-- 审计日志抽屉 -->
    <FcDrawer v-model:open="auditVisible" :title="t('iam.platforms-audit-title')" direction="rtl" size="480px">
      <div v-if="auditPlatform" class="audit-platform">
        {{ auditPlatform.platform_name }}（{{ auditPlatform.platform_type }}）
      </div>
      <el-table class="fc-table" :data="auditLogs" size="small" border v-loading="auditLoading">
        <el-table-column prop="action" label="action" width="130" />
        <el-table-column prop="operator_id" label="operator" width="100" />
        <el-table-column prop="created_at" :label="t('iam.platforms-created-at')" min-width="150">
          <template #default="{ row }">{{ formatDate(row.created_at) }}</template>
        </el-table-column>
        <template #empty><FcEmpty /></template>
      </el-table>
    </FcDrawer>

    <!-- 接入凭证抽屉（P1-3：签发/轮换/吊销，secret 仅展示一次；P0：未保存时拦截关闭） -->
    <FcDrawer v-model:open="credVisible" :title="t('iam.platcred-title')" direction="rtl" size="560px"
      :before-close="guardSecretClose">
      <div v-if="credPlatform" class="audit-platform">
        {{ credPlatform.platform_name }}（{{ credPlatform.platform_type }}）
      </div>

      <!-- 一次性 secret 展示 -->
      <el-alert v-if="issuedSecret" type="warning" :closable="false" class="cred-secret-alert">
        <template #title>{{ t('iam.platcred-secret-once') }}</template>
        <div class="cred-secret" data-testid="cred-secret">
          <code>{{ issuedSecret.access_key }}</code>
          <code class="cred-secret-value">{{ issuedSecret.secret }}</code>
          <FcButton link type="primary" data-testid="cred-copy-secret" @click="copySecret">
            <i class="ri-file-copy-line" /> {{ t('common.copy') }}
          </FcButton>
        </div>
      </el-alert>

      <!-- 签发表单 -->
      <div class="cred-issue">
        <div class="cred-section-title">{{ t('iam.platcred-issue-title') }}</div>
        <el-checkbox-group v-model="credScopes" data-testid="cred-scopes" :disabled="!!activeCred">
          <el-checkbox value="read">read</el-checkbox>
          <el-checkbox value="user:write">user:write</el-checkbox>
          <el-checkbox value="account:write">account:write</el-checkbox>
          <el-checkbox value="membership:write">membership:write</el-checkbox>
        </el-checkbox-group>
        <el-input
          class="fc-input"
          v-model="credCallback"
          data-testid="cred-callback"
          :placeholder="t('iam.platcred-callback-placeholder')"
          :disabled="!!activeCred"
          style="margin-top: 8px"
        />
        <div class="cred-issue-actions">
          <FcButton
            type="primary"
            plain
            data-testid="cred-issue"
            :loading="credBusy"
            :disabled="!!activeCred || credScopes.length === 0"
            @click="doIssueCredential"
          >
            <i class="ri-key-2-line" /> {{ t('iam.platcred-issue') }}
          </FcButton>
          <span v-if="activeCred" class="cred-active-hint">{{ t('iam.platcred-active-exists') }}</span>
        </div>
      </div>

      <!-- 凭证列表 -->
      <el-table class="fc-table" :data="credentials" size="small" border v-loading="credLoading" data-testid="cred-table">
        <el-table-column prop="access_key" label="access_key" min-width="150">
          <template #default="{ row }"><FcCopyable :value="row.access_key" /></template>
        </el-table-column>
        <el-table-column prop="scopes" label="scopes" min-width="130" show-overflow-tooltip />
        <el-table-column :label="t('iam.platcred-status')" width="90" align="center">
          <template #default="{ row }">
            <FcTag :color="row.status === 'ACTIVE' ? 'success' : 'gray'" size="sm">{{ row.status }}</FcTag>
          </template>
        </el-table-column>
        <el-table-column :label="t('iam.platforms-created-at')" min-width="140">
          <template #default="{ row }">{{ formatDate(row.created_at) }}</template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" width="130" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'ACTIVE'">
              <FcButton link type="primary" data-testid="cred-rotate" @click="doRotate(row)">
                {{ t('iam.platcred-rotate') }}
              </FcButton>
              <FcButton link type="danger" data-testid="cred-revoke" @click="doRevoke(row)">
                {{ t('iam.platcred-revoke') }}
              </FcButton>
            </template>
          </template>
        </el-table-column>
        <template #empty><FcEmpty /></template>
      </el-table>
    </FcDrawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessageBox } from 'element-plus'
import { useClipboard } from '@/composables'
import type { FormInstance, FormRules } from 'element-plus'
import {
  FcSectionHeader, FcSection, FcFilterBar, FcButton, FcTag, FcEmpty,
  FcDialog, FcDrawer, FcPagination, FcCopyable, toast,
} from '@/components/sdk'
import { adminListPlatforms, createPlatform, listPlatformAuditLogs, togglePlatform } from '@/api/platform'
import {
  listPlatformCredentials, issuePlatformCredential,
  rotatePlatformCredential, revokePlatformCredential,
  type PlatformCredentialVo,
} from '@/api/platform-credential'
import type { PlatformAdminDto, PlatformAuditLogDto } from '@/api/types'

defineOptions({ name: 'ConsolePlatforms' })

const { t } = useI18n()
const clipboard = useClipboard()

const rows = ref<PlatformAdminDto[]>([])
const total = ref(0)
const loading = ref(false)
const keyword = ref('')
const pagination = reactive({ page: 1, size: 20 })

const createVisible = ref(false)
const creating = ref(false)
const form = reactive({ platformType: '', platformName: '', bindCountLimit: 1, remark: '' })
const createFormRef = ref<FormInstance>()
const createRules: FormRules = {
  platformType: [
    { required: true, message: t('iam.platforms-type-required'), trigger: 'blur' },
    { pattern: /^[a-z][a-z0-9_]{1,49}$/, message: t('iam.platforms-type-rule'), trigger: 'blur' },
  ],
  platformName: [{ required: true, message: t('iam.platforms-name-required'), trigger: 'blur' }],
}

const auditVisible = ref(false)
const auditLoading = ref(false)
const auditLogs = ref<PlatformAuditLogDto[]>([])
const auditPlatform = ref<PlatformAdminDto | null>(null)

// ---- 接入凭证（P1-3）----
const credVisible = ref(false)
const credLoading = ref(false)
const credBusy = ref(false)
const credPlatform = ref<PlatformAdminDto | null>(null)
const credentials = ref<PlatformCredentialVo[]>([])
const credScopes = ref<string[]>(['read'])
const credCallback = ref('')
/** 签发/轮换后的一次性 secret 展示（关闭抽屉即销毁） */
const issuedSecret = ref<PlatformCredentialVo | null>(null)

const activeCred = computed(() => credentials.value.find((c) => c.status === 'ACTIVE') ?? null)

const formatDate = (iso?: string | number) => (iso ? new Date(iso).toLocaleString() : '-')

async function reload() {
  loading.value = true
  try {
    const vo = await adminListPlatforms(pagination.page, pagination.size, keyword.value.trim() || undefined)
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

function onSize(s: number) {
  pagination.size = s
  pagination.page = 1
  void reload()
}

async function doCreate() {
  const valid = await createFormRef.value?.validate().then(() => true).catch(() => false)
  if (!valid) return
  creating.value = true
  try {
    const p = await createPlatform({
      platform_type: form.platformType,
      platform_name: form.platformName.trim(),
      bind_count_limit: form.bindCountLimit,
      remark: form.remark.trim() || undefined,
    })
    toast.success(`${t('iam.platforms-created')}: ${p.platform_id}`)
    createVisible.value = false
    form.platformType = ''
    form.platformName = ''
    form.remark = ''
    void reload()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.platforms-create-failed'))
  } finally {
    creating.value = false
  }
}

async function toggle(row: PlatformAdminDto) {
  try {
    await togglePlatform(row.platform_id, !row.is_active)
    toast.success(row.is_active ? t('iam.platforms-disabled-toast') : t('iam.platforms-enabled-toast'))
    void reload()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  }
}

async function openAudit(row: PlatformAdminDto) {
  auditPlatform.value = row
  auditVisible.value = true
  auditLoading.value = true
  auditLogs.value = []
  try {
    const vo = await listPlatformAuditLogs(1, 50, row.platform_id)
    auditLogs.value = vo?.records ?? []
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    auditLoading.value = false
  }
}

// ============ 接入凭证（P1-3）============

async function reloadCredentials() {
  if (!credPlatform.value) return
  credLoading.value = true
  try {
    credentials.value = await listPlatformCredentials(credPlatform.value.platform_id) ?? []
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    credLoading.value = false
  }
}

function openCredentials(row: PlatformAdminDto) {
  credPlatform.value = row
  credVisible.value = true
  issuedSecret.value = null
  credentials.value = []
  void reloadCredentials()
}

async function doIssueCredential() {
  if (!credPlatform.value) return
  credBusy.value = true
  try {
    const vo = await issuePlatformCredential(credPlatform.value.platform_id, {
      scopes: credScopes.value.join(','),
      callback_domains: credCallback.value.trim(),
    })
    issuedSecret.value = vo
    toast.success(t('iam.platcred-issued'))
    await reloadCredentials()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    credBusy.value = false
  }
}

async function doRotate(row: PlatformCredentialVo) {
  try {
    await ElMessageBox.confirm(
      t('iam.platcred-rotate-confirm'),
      t('iam.platcred-rotate'),
      { confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel'), type: 'warning' },
    )
  } catch {
    return
  }
  credBusy.value = true
  try {
    const vo = await rotatePlatformCredential(row.id)
    issuedSecret.value = vo
    toast.success(t('iam.platcred-rotated'))
    await reloadCredentials()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    credBusy.value = false
  }
}

async function doRevoke(row: PlatformCredentialVo) {
  try {
    await ElMessageBox.confirm(
      t('iam.platcred-revoke-confirm'),
      t('iam.platcred-revoke'),
      { confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel'), type: 'warning' },
    )
  } catch {
    return
  }
  credBusy.value = true
  try {
    await revokePlatformCredential(row.id)
    issuedSecret.value = null
    toast.success(t('iam.platcred-revoked'))
    await reloadCredentials()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    credBusy.value = false
  }
}

async function copySecret() {
  const secret = issuedSecret.value?.secret
  if (!secret) return
  // useClipboard 自带 HTTPS/localhost 之外的 execCommand 降级与 toast 反馈
  await clipboard.copy(secret)
}

/**
 * P0 防误触：一次性 secret 尚未确认保存时，拦截抽屉关闭（X/ESC/遮罩统一入口）。
 */
async function guardSecretClose() {
  if (!issuedSecret.value) return true
  try {
    await ElMessageBox.confirm(
      t('iam.platcred-secret-unsaved'),
      t('common.tip'),
      {
        confirmButtonText: t('iam.platcred-secret-saved'),
        cancelButtonText: t('common.cancel'),
        type: 'warning',
      },
    )
    issuedSecret.value = null
    return true
  } catch {
    return false
  }
}
</script>

<style scoped lang="scss">
.platforms-page {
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
  padding: 12px 4px 0;
}
.audit-platform {
  font-size: 14px;
  font-weight: 600;
  color: var(--app-text);
  margin-bottom: 10px;
}

.cred-secret-alert {
  margin-bottom: 14px;
}

.cred-secret {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 4px;

  code {
    font-size: 13px;
    word-break: break-all;
  }

  .cred-secret-value {
    font-weight: 700;
    color: var(--el-color-warning-dark-2, #b45309);
  }
}

.cred-section-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--app-text-secondary);
  margin-bottom: 8px;
}

.cred-issue-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 10px;
}

.cred-active-hint {
  font-size: 12px;
  color: var(--app-text-tertiary);
}
.empty-cta {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 24px 0;
}
</style>

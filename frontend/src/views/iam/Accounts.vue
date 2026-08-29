<template>
  <div class="app-page accounts-page" data-testid="accounts-page">
    <FcSectionHeader :title="t('iam.accounts-title')" :subtitle="t('iam.accounts-subtitle')" />

    <FcFilterBar>
      <div v-if="recentList.length" class="recent-ids" data-testid="accounts-recent-ids">
        <span class="recent-label">{{ t('iam.recent-queries') }}</span>
        <FcTag v-for="r in recentList" :key="r.id" color="gray" size="sm"
          data-testid="accounts-recent-item" @click="applyRecent(r.id)">
          {{ r.label }}
        </FcTag>
      </div>
      <el-form :inline="true" class="filter-form" @submit.prevent>
        <el-form-item class="fc-form-item">
          <el-input
            class="fc-input"
            v-model="queryId"
            data-testid="accounts-query-id"
            :placeholder="t('iam.accounts-id-placeholder')"
            clearable
            style="width: 260px"
            @keyup.enter="load"
          />
        </el-form-item>
        <el-form-item class="fc-form-item">
          <FcButton type="primary" data-testid="accounts-search" @click="load">
            <i class="ri-search-line" /> {{ t('common.search') }}
          </FcButton>
          <FcButton type="primary" plain data-testid="accounts-create" @click="createVisible = true">
            <i class="ri-add-line" /> {{ t('iam.accounts-create') }}
          </FcButton>
        </el-form-item>
      </el-form>
    </FcFilterBar>

    <FcSection v-loading="loading">
      <el-alert v-if="error" type="error" :closable="false">{{ error.message }}</el-alert>

      <template v-if="data">
        <el-descriptions :column="isMobile ? 1 : 2" border data-testid="accounts-detail">
          <el-descriptions-item label="account_id">
            <FcCopyable :value="data.account_id" />
          </el-descriptions-item>
          <el-descriptions-item :label="t('iam.accounts-name')">{{ data.name }}</el-descriptions-item>
          <el-descriptions-item :label="t('iam.accounts-type')">
            <FcTag :color="data.type === 'ENTERPRISE' ? 'primary' : 'gray'" size="sm">{{ data.type }}</FcTag>
          </el-descriptions-item>
          <el-descriptions-item :label="t('iam.accounts-status')">
            <FcTag :color="data.status === 'ACTIVE' ? 'success' : 'warning'" size="sm">{{ data.status }}</FcTag>
          </el-descriptions-item>
          <el-descriptions-item v-if="data.owner_user_id" :label="t('iam.accounts-owner')">
            <FcCopyable :value="data.owner_user_id" />
          </el-descriptions-item>
          <el-descriptions-item v-if="data.created_at" :label="t('iam.accounts-created-at')">
            {{ formatDate(data.created_at) }}
          </el-descriptions-item>
        </el-descriptions>

        <div class="row-actions">
          <FcButton type="primary" data-testid="accounts-goto-detail" @click="goDetail">
            <i class="ri-team-line" /> {{ t('iam.accounts-goto-detail') }}
          </FcButton>
          <FcButton
            v-if="data.type === 'PERSONAL' && userStore.can('ACCOUNT_ADMIN')"
            @click="upgrade"
          >
            <i class="ri-arrow-up-double-line" /> {{ t('iam.accounts-upgrade') }}
          </FcButton>
          <FcButton
            v-if="userStore.can('PLATFORM_ADMIN')"
            :type="data.status === 'ACTIVE' ? 'danger' : 'success'"
            plain
            data-testid="accounts-toggle-status"
            @click="toggleStatus"
          >
            {{ data.status === 'ACTIVE' ? t('iam.accounts-freeze') : t('iam.accounts-activate') }}
          </FcButton>
        </div>
      </template>
      <div v-else-if="!loading" class="empty-cta">
        <FcEmpty :description="t('iam.accounts-empty')" />
        <FcButton type="primary" plain data-testid="accounts-empty-create" @click="createVisible = true">
          <i class="ri-add-line" /> {{ t('iam.accounts-create') }}
        </FcButton>
      </div>
    </FcSection>

    <!-- 新建企业账户 -->
    <FcDialog :close-on-click-modal="false" v-model:open="createVisible" :title="t('iam.accounts-create')" width="440px">
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="80px" @submit.prevent>
        <el-form-item class="fc-form-item" :label="t('iam.accounts-name')" prop="name">
          <el-input class="fc-input" v-model="createForm.name" data-testid="accounts-create-name" maxlength="100" @keyup.enter="doCreate" />
        </el-form-item>
      </el-form>
      <template #footer>
        <FcButton @click="createVisible = false">{{ t('common.cancel') }}</FcButton>
        <FcButton type="primary" data-testid="accounts-create-submit" :loading="creating" @click="doCreate">
          {{ t('common.confirm') }}
        </FcButton>
      </template>
    </FcDialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  FcSectionHeader, FcSection, FcFilterBar, FcButton, FcTag, FcEmpty, FcDialog, FcCopyable, toast,
} from '@/components/sdk'
import { useResponsive, useRecentList } from '@/composables'
import { useUserStore } from '@/store/user'
import { changeAccountStatus, createAccount, getAccount, upgradeToEnterprise } from '@/api/account'
import type { AccountAdminDto } from '@/api/types'

defineOptions({ name: 'ConsoleAccounts' })

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const { isMobile } = useResponsive()
const userStore = useUserStore()

const queryId = ref('')
const createVisible = ref(false)
const creating = ref(false)
const createForm = reactive({ name: '' })
const createFormRef = ref<FormInstance>()
const createRules: FormRules = {
  name: [{ required: true, message: t('iam.accounts-name-required'), trigger: 'blur' }],
}
const loading = ref(false)
const error = ref<Error | null>(null)
const data = ref<AccountAdminDto | null>(null)

const formatDate = (iso?: string | number) => (iso ? new Date(iso).toLocaleString() : '-')

// 最近查询（P3 人性化：一键回填，最多 5 条，localStorage 持久化）
const { list: recentList, pick: recentPick } = useRecentList<{ id: string; label: string }>({
  key: 'accounts-query', max: 5, idKey: 'id', labelKey: 'label', prefix: 'iam4j',
})

function applyRecent(id: string) {
  queryId.value = id
  void load()
}

async function load() {
  const id = queryId.value.trim()
  if (!id) {
    toast.warning(t('iam.accounts-id-required'))
    return
  }
  loading.value = true
  error.value = null
  try {
    data.value = await getAccount(id)
    recentPick({ id, label: `${data.value.name} · ${id}` })
  } catch (e: unknown) {
    data.value = null
    error.value = e instanceof Error ? e : new Error(String(e))
  } finally {
    loading.value = false
  }
}

// 从成员页/详情页返回时带回 account_id 预填
onMounted(() => {
  const preset = (route.query.account_id as string) || ''
  if (preset) {
    queryId.value = preset
    void load()
  }
})

watch(queryId, () => {
  if (!queryId.value) {
    data.value = null
    error.value = null
  }
})

async function doCreate() {
  const valid = await createFormRef.value?.validate().then(() => true).catch(() => false)
  if (!valid) return
  creating.value = true
  try {
    const acc = await createAccount(createForm.name.trim())
    toast.success(`${t('iam.accounts-created')}: ${acc.account_id}`)
    createVisible.value = false
    createForm.name = ''
    queryId.value = acc.account_id
    await load()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.accounts-create-failed'))
  } finally {
    creating.value = false
  }
}

async function upgrade() {
  if (!data.value) return
  try {
    await upgradeToEnterprise(data.value.account_id)
    toast.success(t('iam.accounts-upgraded'))
    await load()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  }
}

async function toggleStatus() {
  if (!data.value) return
  // P2-4 敏感操作二次确认（启停影响该账户下全部成员的可用性）
  const freezing = data.value.status === 'ACTIVE'
  try {
    await ElMessageBox.confirm(
      t(freezing ? 'iam.accounts-freeze-confirm' : 'iam.accounts-unfreeze-confirm'),
      t('iam.accounts-toggle-status'),
      { confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel'), type: 'warning' },
    )
  } catch {
    return
  }
  try {
    // 后端 ChangeAccountStatusRequest: { status: ACTIVE|FROZEN|CANCELLED, reason }
    await changeAccountStatus(data.value.account_id, freezing ? 'FROZEN' : 'ACTIVE')
    toast.success(t('iam.accounts-status-changed'))
    await load()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  }
}

function goDetail() {
  if (!data.value) return
  router.push(`/console/app/accounts/${encodeURIComponent(data.value.account_id)}`)
}
</script>

<style scoped lang="scss">
.accounts-page {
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
.row-actions {
  display: flex;
  gap: 8px;
  margin-top: 14px;
  flex-wrap: wrap;
}
.empty-cta {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 24px 0;
}
.recent-ids {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 8px;
}

.recent-label {
  font-size: 12px;
  color: var(--app-text-tertiary);
}

.recent-ids :deep(.fc-tag),
.recent-ids .fc-tag {
  cursor: pointer;
}
</style>

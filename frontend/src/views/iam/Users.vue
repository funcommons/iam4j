<template>
  <div class="app-page users-page" data-testid="users-page">
    <FcSectionHeader :title="t('iam.users-title')" :subtitle="t('iam.users-subtitle')" />

    <FcFilterBar>
      <div v-if="recentList.length" class="recent-ids" data-testid="users-recent-ids">
        <span class="recent-label">{{ t('iam.recent-queries') }}</span>
        <FcTag v-for="r in recentList" :key="r.id" color="gray" size="sm"
          data-testid="users-recent-item" @click="applyRecent(r.id)">
          {{ r.label }}
        </FcTag>
      </div>
      <el-form :inline="true" class="filter-form" @submit.prevent>
        <el-form-item class="fc-form-item">
          <el-input
            class="fc-input"
            v-model="queryId"
            data-testid="users-query-id"
            :placeholder="t('iam.users-id-placeholder')"
            clearable
            style="width: 260px"
            @keyup.enter="load"
          />
        </el-form-item>
        <el-form-item class="fc-form-item">
          <FcButton type="primary" data-testid="users-search" @click="load">
            <i class="ri-search-line" /> {{ t('common.search') }}
          </FcButton>
          <FcButton data-testid="users-create" @click="createVisible = true">
            <i class="ri-user-add-line" /> {{ t('iam.users-create') }}
          </FcButton>
        </el-form-item>
      </el-form>
    </FcFilterBar>

    <FcSection v-loading="loading">
      <el-alert v-if="error" type="error" :closable="false">{{ error.message }}</el-alert>

      <template v-if="data">
        <el-descriptions :column="isMobile ? 1 : 2" border data-testid="users-detail">
          <el-descriptions-item label="user_id">
            <FcCopyable :value="data.user_id" />
          </el-descriptions-item>
          <el-descriptions-item :label="t('iam.users-nickname')">{{ data.nickname }}</el-descriptions-item>
          <el-descriptions-item :label="t('iam.users-phone')">{{ data.phone_masked }}</el-descriptions-item>
          <el-descriptions-item :label="t('iam.users-status')">
            <FcTag :color="data.status === 'ACTIVE' ? 'success' : 'danger'" size="sm">{{ data.status }}</FcTag>
          </el-descriptions-item>
          <el-descriptions-item v-if="data.default_account_id" :label="t('iam.users-default-account')">
            <FcCopyable :value="data.default_account_id" />
          </el-descriptions-item>
          <el-descriptions-item v-if="data.created_at" :label="t('iam.users-created-at')">
            {{ formatDate(data.created_at) }}
          </el-descriptions-item>
        </el-descriptions>

        <div class="row-actions">
          <FcButton v-if="data.status === 'ACTIVE'" data-testid="users-freeze" @click="freeze('freeze')">
            <i class="ri-snowflake-line" /> {{ t('iam.users-freeze') }}
          </FcButton>
          <FcButton v-else-if="data.status === 'FROZEN'" type="primary" data-testid="users-unfreeze" @click="freeze('unfreeze')">
            <i class="ri-sun-line" /> {{ t('iam.users-unfreeze') }}
          </FcButton>
        </div>

        <!-- 三方绑定（USER-008） -->
        <div class="binds-block">
          <div class="binds-title">{{ t('iam.users-binds') }}</div>
          <el-table class="fc-table" :data="binds" size="small" border :empty-text="t('iam.users-no-binds')">
            <el-table-column prop="platform_type" label="platform_type" min-width="140" />
            <el-table-column prop="open_id" label="open_id" min-width="180">
              <template #default="{ row }"><FcCopyable :value="row.open_id" /></template>
            </el-table-column>
            <el-table-column prop="bound_at" :label="t('iam.users-bound-at')" min-width="160">
              <template #default="{ row }">{{ formatDate(row.bound_at) }}</template>
            </el-table-column>
          </el-table>
        </div>
      </template>
      <div v-else-if="!loading" class="empty-cta">
        <FcEmpty :description="t('iam.users-empty')" />
        <FcButton type="primary" plain data-testid="users-empty-create" @click="createVisible = true">
          <i class="ri-user-add-line" /> {{ t('iam.users-create') }}
        </FcButton>
      </div>
    </FcSection>

    <!-- 新建用户 -->
    <FcDialog :close-on-click-modal="false" v-model:open="createVisible" :title="t('iam.users-create')" width="440px">
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="80px">
        <el-form-item class="fc-form-item" :label="t('iam.users-nickname')" prop="nickname">
          <el-input class="fc-input" v-model="createForm.nickname" data-testid="users-create-nickname" maxlength="30" />
        </el-form-item>
        <el-form-item class="fc-form-item" :label="t('iam.users-phone')" prop="phone">
          <el-input class="fc-input" v-model="createForm.phone" data-testid="users-create-phone" :placeholder="t('iam.users-phone-rule')" />
        </el-form-item>
      </el-form>
      <template #footer>
        <FcButton @click="createVisible = false">{{ t('common.cancel') }}</FcButton>
        <FcButton type="primary" data-testid="users-create-submit" :loading="creating" @click="doCreate">
          {{ t('common.confirm') }}
        </FcButton>
      </template>
    </FcDialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  FcSectionHeader, FcSection, FcFilterBar, FcButton, FcTag, FcEmpty, FcDialog, FcCopyable, toast,
} from '@/components/sdk'
import { useResponsive, useRecentList } from '@/composables'
import { changeUserStatus, createUser, getUser, listThirdPartyBinds } from '@/api/user'
import type { UserDto, UserThirdPartyBindDto } from '@/api/types'

defineOptions({ name: 'ConsoleUsers' })

const { t } = useI18n()
const route = useRoute()
const { isMobile } = useResponsive()

const queryId = ref('')
const createVisible = ref(false)
const creating = ref(false)
const createForm = reactive({ nickname: '', phone: '' })
const createFormRef = ref<FormInstance>()
const createRules: FormRules = {
  nickname: [{ required: true, message: t('iam.users-nickname-required'), trigger: 'blur' }],
  phone: [
    { required: true, message: t('iam.users-phone-required'), trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: t('iam.users-phone-rule'), trigger: 'blur' },
  ],
}
const loading = ref(false)
const error = ref<Error | null>(null)
const data = ref<UserDto | null>(null)
const binds = ref<UserThirdPartyBindDto[]>([])

const formatDate = (iso?: string | number) => (iso ? new Date(iso).toLocaleString() : '-')

// 最近查询（P3 人性化：一键回填，最多 5 条，localStorage 持久化）
const { list: recentList, pick: recentPick } = useRecentList<{ id: string; label: string }>({
  key: 'users-query', max: 5, idKey: 'id', labelKey: 'label', prefix: 'iam4j',
})

function applyRecent(id: string) {
  queryId.value = id
  void load()
}

async function load() {
  const id = queryId.value.trim()
  if (!id) {
    toast.warning(t('iam.users-id-required'))
    return
  }
  loading.value = true
  error.value = null
  try {
    data.value = await getUser(id)
    recentPick({ id, label: `${data.value.nickname} · ${id}` })
    // 三方绑定是独立端点, 失败不阻塞主信息
    try {
      binds.value = await listThirdPartyBinds(id)
    } catch {
      binds.value = []
    }
  } catch (e: unknown) {
    data.value = null
    binds.value = []
    error.value = e instanceof Error ? e : new Error(String(e))
  } finally {
    loading.value = false
  }
}

// 路由带 ?user_id= 预填（账户详情跳转等场景）
onMounted(() => {
  const preset = (route.query.user_id as string) || ''
  if (preset) {
    queryId.value = preset
    void load()
  }
})

watch(queryId, () => {
  if (!queryId.value) {
    data.value = null
    binds.value = []
    error.value = null
  }
})

async function doCreate() {
  // P1 行内校验：错误就地提示（原为 toast 概括）
  const valid = await createFormRef.value?.validate().then(() => true).catch(() => false)
  if (!valid) return
  creating.value = true
  try {
    const u = await createUser({ nickname: createForm.nickname.trim(), phone: createForm.phone })
    toast.success(`${t('iam.users-created')}: ${u.user_id}`)
    createVisible.value = false
    createForm.nickname = ''
    createForm.phone = ''
    queryId.value = u.user_id
    await load()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.users-create-failed'))
  } finally {
    creating.value = false
  }
}

async function freeze(action: 'freeze' | 'unfreeze') {
  if (!data.value) return
  // P2-4 敏感操作二次确认
  try {
    await ElMessageBox.confirm(
      t(action === 'freeze' ? 'iam.users-freeze-confirm' : 'iam.users-unfreeze-confirm'),
      t(action === 'freeze' ? 'iam.users-freeze' : 'iam.users-unfreeze'),
      { confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel'), type: 'warning' },
    )
  } catch {
    return
  }
  try {
    await changeUserStatus(data.value.user_id, action)
    toast.success(action === 'freeze' ? t('iam.users-frozen') : t('iam.users-unfrozen'))
    await load()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  }
}
</script>

<style scoped lang="scss">
.users-page {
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
}
.binds-block {
  margin-top: 18px;
}
.binds-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--app-text);
  margin-bottom: 8px;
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

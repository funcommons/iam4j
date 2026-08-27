<template>
  <div class="app-page account-detail" data-testid="account-detail-page">
    <FcSectionHeader :title="t('iam.account-detail-title', { id: accountId })">
      <template #actions>
        <FcButton @click="router.push({ path: '/console/app/accounts', query: { account_id: accountId } })">
          <i class="ri-arrow-left-line" /> {{ t('common.back') }}
        </FcButton>
      </template>
    </FcSectionHeader>

    <FcSection v-loading="loading">
      <el-alert v-if="error" type="error" :closable="false">{{ error.message }}</el-alert>
      <el-descriptions v-if="data" :column="isMobile ? 1 : 3" border>
        <el-descriptions-item label="account_id">
          <code class="cell-id">{{ data.account_id }}</code>
        </el-descriptions-item>
        <el-descriptions-item :label="t('iam.accounts-name')">{{ data.name }}</el-descriptions-item>
        <el-descriptions-item :label="t('iam.accounts-type')">
          <FcTag :color="data.type === 'ENTERPRISE' ? 'primary' : 'gray'" size="sm">{{ data.type }}</FcTag>
        </el-descriptions-item>
        <el-descriptions-item :label="t('iam.accounts-status')">
          <FcTag :color="data.status === 'ACTIVE' ? 'success' : 'warning'" size="sm">{{ data.status }}</FcTag>
        </el-descriptions-item>
        <el-descriptions-item :label="t('iam.accounts-owner')">
          <code class="cell-id">{{ data.owner_user_id ?? '-' }}</code>
        </el-descriptions-item>
        <el-descriptions-item :label="t('iam.accounts-created-at')">{{ formatDate(data.created_at) }}</el-descriptions-item>
      </el-descriptions>
    </FcSection>

    <FcSection>
      <FcTabsPanel v-model="activeTab" :tabs="tabItems" card>
        <template #tab-members>
          <MembersTab v-if="accountId" :account-id="accountId" />
        </template>
        <template #tab-roles>
          <RolesTab v-if="accountId" :account-id="accountId" />
        </template>
        <template #tab-realname>
          <RealNamePanel v-if="accountId" :account-id="accountId" />
        </template>
        <template #tab-addresses>
          <AddressesTab v-if="accountId" :account-id="accountId" />
        </template>
        <template #tab-tags>
          <TagsTab v-if="accountId" :account-id="accountId" />
        </template>
        <template #tab-changelogs>
          <ChangeLogsTab v-if="accountId" :account-id="accountId" />
        </template>
      </FcTabsPanel>
    </FcSection>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { FcSectionHeader, FcSection, FcButton, FcTag, FcTabsPanel, toast } from '@/components/sdk'
import { useResponsive } from '@/composables'
import { getAccount } from '@/api/account'
import type { AccountAdminDto } from '@/api/types'
import MembersTab from './components/MembersTab.vue'
import RolesTab from './components/RolesTab.vue'
import RealNamePanel from './components/RealNamePanel.vue'
import AddressesTab from './components/AddressesTab.vue'
import TagsTab from './components/TagsTab.vue'
import ChangeLogsTab from './components/ChangeLogsTab.vue'

defineOptions({ name: 'ConsoleAccountDetail' })

const route = useRoute()
const router = useRouter()
const { t } = useI18n()
const { isMobile } = useResponsive()

const accountId = ref('')
const data = ref<AccountAdminDto | null>(null)
const loading = ref(false)
const error = ref<Error | null>(null)
const activeTab = ref('members')
const tabItems = computed(() => [
  { value: 'members', label: t('iam.tab-members'), icon: 'ri-team-line' },
  { value: 'roles', label: t('iam.tab-roles'), icon: 'ri-key-2-line' },
  { value: 'realname', label: t('iam.tab-realname'), icon: 'ri-shield-user-line' },
  { value: 'addresses', label: t('iam.tab-addresses'), icon: 'ri-map-pin-line' },
  { value: 'tags', label: t('iam.tab-tags'), icon: 'ri-price-tag-3-line' },
  { value: 'changelogs', label: t('iam.tab-changelogs'), icon: 'ri-file-list-3-line' },
])

const formatDate = (iso?: string | number) => (iso ? new Date(iso).toLocaleString() : '-')

async function load() {
  if (!accountId.value) return
  loading.value = true
  error.value = null
  try {
    data.value = await getAccount(accountId.value)
  } catch (e: unknown) {
    data.value = null
    error.value = e instanceof Error ? e : new Error(String(e))
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  accountId.value = String(route.params.accountId ?? '')
  if (!accountId.value) {
    toast.warning(t('iam.accounts-id-required'))
    router.replace('/console/app/accounts')
    return
  }
  void load()
})

watch(() => route.params.accountId, (id) => {
  const next = String(id ?? '')
  if (next && next !== accountId.value) {
    accountId.value = next
    void load()
  }
})
</script>

<style scoped lang="scss">
.account-detail {
  display: flex;
  flex-direction: column;
  gap: var(--app-block-mb);
  min-width: 0;
}
.cell-id {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
  padding: 1px 6px;
  background: var(--app-bg-muted, #f5f5f7);
  border-radius: 4px;
  color: var(--app-text);
}</style>

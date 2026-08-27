<template>
  <div class="addresses-tab" data-testid="addresses-tab">
    <div class="tab-toolbar">
      <FcButton type="primary" plain data-testid="addresses-add" :disabled="!canWrite" @click="openCreate">
        <i class="ri-map-pin-add-line" /> {{ t('iam.addresses-add') }}
      </FcButton>
    </div>

    <el-table class="fc-table" :data="rows" v-loading="loading" data-testid="addresses-table" stripe>
      <el-table-column prop="address_id" label="address_id" width="130">
        <template #default="{ row }"><code class="cell-id">{{ row.address_id }}</code></template>
      </el-table-column>
      <el-table-column prop="recipient" :label="t('iam.addresses-contact')" min-width="110" />
      <el-table-column prop="contact_phone" :label="t('iam.users-phone')" min-width="130">
        <template #default="{ row }">{{ row.contact_phone || '-' }}</template>
      </el-table-column>
      <el-table-column :label="t('iam.addresses-region')" min-width="150">
        <template #default="{ row }">{{ regionText(row) }}</template>
      </el-table-column>
      <el-table-column prop="street" :label="t('iam.addresses-street')" min-width="110">
        <template #default="{ row }">{{ row.street || '-' }}</template>
      </el-table-column>
      <el-table-column prop="detail" :label="t('iam.addresses-detail')" min-width="150" show-overflow-tooltip />
      <el-table-column :label="t('iam.addresses-default')" width="90" align="center">
        <template #default="{ row }">
          <FcTag v-if="row.is_default" color="success" size="sm">{{ t('common.yes') }}</FcTag>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column :label="t('common.actions')" width="150" fixed="right">
        <template #default="{ row }">
          <FcButton link type="primary" :disabled="!canWrite" @click="openEdit(row)">{{ t('common.edit') }}</FcButton>
          <FcButton link type="danger" :disabled="!canWrite" @click="doDelete(row)">{{ t('common.delete') }}</FcButton>
        </template>
      </el-table-column>
      <template #empty><FcEmpty :description="t('iam.addresses-empty')" /></template>
    </el-table>

    <FcDialog :close-on-click-modal="false" v-model:open="dialogVisible" :title="editing ? t('iam.addresses-edit') : t('iam.addresses-add')" width="520px">
      <el-form :model="form" label-width="90px" @submit.prevent>
        <el-form-item class="fc-form-item" :label="t('iam.addresses-contact')" required>
          <el-input class="fc-input" v-model="form.recipient" data-testid="addresses-form-contact" maxlength="50" />
        </el-form-item>
        <el-form-item class="fc-form-item" :label="t('iam.users-phone')" required>
          <el-input class="fc-input" v-model="form.contactPhone" data-testid="addresses-form-phone" maxlength="20" />
        </el-form-item>
        <el-form-item class="fc-form-item" :label="t('iam.addresses-province')">
          <el-input class="fc-input" v-model="form.province" maxlength="50" :placeholder="t('iam.addresses-region-ph')" />
        </el-form-item>
        <el-form-item class="fc-form-item" :label="t('iam.addresses-city')">
          <el-input class="fc-input" v-model="form.city" maxlength="50" />
        </el-form-item>
        <el-form-item class="fc-form-item" :label="t('iam.addresses-district')">
          <el-input class="fc-input" v-model="form.district" maxlength="50" />
        </el-form-item>
        <el-form-item class="fc-form-item" :label="t('iam.addresses-street')">
          <el-input class="fc-input" v-model="form.street" maxlength="100" />
        </el-form-item>
        <el-form-item class="fc-form-item" :label="t('iam.addresses-detail')">
          <el-input class="fc-input" v-model="form.detail" type="textarea" :rows="2" maxlength="255" />
        </el-form-item>
        <el-form-item class="fc-form-item" :label="t('iam.addresses-default')">
          <FcSwitch v-model="form.isDefault" />
        </el-form-item>
      </el-form>
      <template #footer>
        <FcButton @click="dialogVisible = false">{{ t('common.cancel') }}</FcButton>
        <FcButton type="primary" data-testid="addresses-form-submit" :loading="saving" @click="doSave">
          {{ t('common.confirm') }}
        </FcButton>
      </template>
    </FcDialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessageBox } from 'element-plus'
import { FcButton, FcTag, FcEmpty, FcDialog, FcSwitch, toast } from '@/components/sdk'
import { useUserStore } from '@/store/user'
import { addAddress, deleteAddress, listAddresses, updateAddress } from '@/api/account'
import type { AccountAddressDto } from '@/api/types'

/**
 * 账户地址簿（ACCT-009~012）。
 * 字段与后端 CreateAddressRequest 对齐（实测）: recipient/province/city/district/street/detail/contact_phone。
 */
defineOptions({ name: 'AddressesTab' })

const props = defineProps<{ accountId: string }>()

const { t } = useI18n()
const userStore = useUserStore()

const canWrite = computed(() => userStore.can('ACCOUNT_ADMIN'))

const rows = ref<AccountAddressDto[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const editing = ref<AccountAddressDto | null>(null)
const form = reactive({
  recipient: '', contactPhone: '', province: '', city: '', district: '', street: '', detail: '', isDefault: false,
})

const regionText = (row: AccountAddressDto) =>
  [row.province, row.city, row.district].filter(Boolean).join(' / ') || '-'

async function reload() {
  loading.value = true
  try {
    rows.value = await listAddresses(props.accountId)
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    loading.value = false
  }
}

onMounted(() => void reload())

function openCreate() {
  editing.value = null
  Object.assign(form, { recipient: '', contactPhone: '', province: '', city: '', district: '', street: '', detail: '', isDefault: false })
  dialogVisible.value = true
}

function openEdit(row: AccountAddressDto) {
  editing.value = row
  Object.assign(form, {
    recipient: row.recipient ?? '',
    contactPhone: row.contact_phone ?? '',
    province: row.province ?? '',
    city: row.city ?? '',
    district: row.district ?? '',
    street: row.street ?? '',
    detail: row.detail ?? '',
    isDefault: !!row.is_default,
  })
  dialogVisible.value = true
}

async function doSave() {
  if (!form.recipient.trim() || !form.contactPhone.trim()) {
    toast.warning(t('iam.addresses-invalid'))
    return
  }
  saving.value = true
  try {
    const payload = {
      recipient: form.recipient.trim(),
      contact_phone: form.contactPhone.trim(),
      province: form.province.trim() || undefined,
      city: form.city.trim() || undefined,
      district: form.district.trim() || undefined,
      street: form.street.trim() || undefined,
      detail: form.detail.trim() || undefined,
      is_default: form.isDefault,
    }
    if (editing.value?.address_id) {
      await updateAddress(props.accountId, editing.value.address_id, payload)
      toast.success(t('iam.addresses-saved'))
    } else {
      await addAddress(props.accountId, payload)
      toast.success(t('iam.addresses-added'))
    }
    dialogVisible.value = false
    void reload()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    saving.value = false
  }
}

async function doDelete(row: AccountAddressDto) {
  if (!row.address_id) return
  try {
    await ElMessageBox.confirm(
      `${t('iam.addresses-delete-confirm')} ${row.recipient ?? row.address_id}`,
      t('common.delete'),
      { confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel'), type: 'warning' },
    )
  } catch {
    return
  }
  try {
    await deleteAddress(props.accountId, row.address_id)
    toast.success(t('iam.addresses-deleted'))
    void reload()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  }
}
</script>

<style scoped lang="scss">
.addresses-tab {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.tab-toolbar {
  display: flex;
  gap: 8px;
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

<template>
  <div class="roles-tab" data-testid="roles-tab">
    <div class="tab-toolbar">
      <FcButton type="primary" plain data-testid="roles-create" :disabled="!canWrite" @click="openCreate">
        <i class="ri-add-line" /> {{ t('iam.roles-create') }}
      </FcButton>
    </div>

    <el-table class="fc-table" :data="roles" v-loading="loading" data-testid="roles-table" size="default" stripe>
      <el-table-column prop="role_id" label="role_id" width="140">
        <template #default="{ row }"><code class="cell-id">{{ row.role_id }}</code></template>
      </el-table-column>
      <el-table-column prop="name" label="name" min-width="140" />
      <el-table-column prop="display_name" :label="t('iam.roles-display-name')" min-width="140" />
      <el-table-column :label="t('iam.roles-system')" width="100" align="center">
        <template #default="{ row }">
          <FcTag :color="row.is_system ? 'brand' : 'gray'" size="sm">
            {{ row.is_system ? t('common.yes') : t('common.no') }}
          </FcTag>
        </template>
      </el-table-column>
      <el-table-column prop="sort_order" :label="t('iam.roles-sort')" width="90" align="center" />
      <el-table-column :label="t('common.actions')" width="150" fixed="right">
        <template #default="{ row }">
          <FcButton link type="primary" :disabled="!canWrite || row.is_system" @click="openEdit(row)">
            {{ t('common.edit') }}
          </FcButton>
          <FcButton link type="danger" :disabled="!canWrite || row.is_system" @click="doDelete(row)">
            {{ t('common.delete') }}
          </FcButton>
        </template>
      </el-table-column>
      <template #empty><FcEmpty :description="t('iam.roles-empty')" /></template>
    </el-table>

    <FcDialog :close-on-click-modal="false" v-model:open="dialogVisible" :title="editing ? t('iam.roles-edit') : t('iam.roles-create')" width="440px">
      <el-form :model="form" label-width="100px" @submit.prevent>
        <el-form-item class="fc-form-item" label="name" required>
          <el-input class="fc-input" v-model="form.name" data-testid="roles-form-name" maxlength="50" />
        </el-form-item>
        <el-form-item class="fc-form-item" :label="t('iam.roles-display-name')">
          <el-input class="fc-input" v-model="form.displayName" data-testid="roles-form-display-name" maxlength="50" />
        </el-form-item>
      </el-form>
      <template #footer>
        <FcButton @click="dialogVisible = false">{{ t('common.cancel') }}</FcButton>
        <FcButton type="primary" data-testid="roles-form-submit" :loading="saving" @click="doSave">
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
import { FcButton, FcTag, FcEmpty, FcDialog, toast } from '@/components/sdk'
import { useUserStore } from '@/store/user'
import { createRole, deleteRole, listRoles, updateRole } from '@/api/membership'
import type { RoleDto } from '@/api/types'

/** 账户角色管理（MEMB-001~004）。系统角色不可改删。 */
defineOptions({ name: 'RolesTab' })

const props = defineProps<{ accountId: string }>()

const { t } = useI18n()
const userStore = useUserStore()

const canWrite = computed(() => userStore.can('ACCOUNT_ADMIN'))

const roles = ref<RoleDto[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const editing = ref<RoleDto | null>(null)
const form = reactive({ name: '', displayName: '' })

async function reload() {
  loading.value = true
  try {
    roles.value = await listRoles(props.accountId)
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    loading.value = false
  }
}

onMounted(() => void reload())

function openCreate() {
  editing.value = null
  form.name = ''
  form.displayName = ''
  dialogVisible.value = true
}

function openEdit(row: RoleDto) {
  editing.value = row
  form.name = row.name
  form.displayName = row.display_name ?? ''
  dialogVisible.value = true
}

async function doSave() {
  if (!form.name.trim()) {
    toast.warning(t('iam.roles-name-required'))
    return
  }
  saving.value = true
  try {
    if (editing.value) {
      // 后端 UpdateRoleRequest 仅 displayName/sortOrder — name 不可改
      await updateRole(props.accountId, editing.value.role_id, {
        display_name: form.displayName.trim() || form.name.trim(),
      })
      toast.success(t('iam.roles-saved'))
    } else {
      await createRole(props.accountId, form.name.trim(), form.displayName.trim() || form.name.trim())
      toast.success(t('iam.roles-created'))
    }
    dialogVisible.value = false
    void reload()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    saving.value = false
  }
}

async function doDelete(row: RoleDto) {
  try {
    await ElMessageBox.confirm(
      `${t('iam.roles-delete-confirm')} ${row.name} (role_id=${row.role_id})`,
      t('common.delete'),
      { confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel'), type: 'warning' },
    )
  } catch {
    return
  }
  try {
    await deleteRole(props.accountId, row.role_id)
    toast.success(t('iam.roles-deleted'))
    void reload()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  }
}
</script>

<style scoped lang="scss">
.roles-tab {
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

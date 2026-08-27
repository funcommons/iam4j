<template>
  <div class="page-card" data-testid="accounts-page">
    <h2>账户管理</h2>
    <div class="toolbar">
      <el-input
        v-model="queryId"
        data-testid="accounts-query-id"
        placeholder="输入 account_id 查询"
        style="width: 280px"
        clearable
        @keyup.enter="load"
      />
      <el-button type="primary" data-testid="accounts-search" @click="load">查询</el-button>
      <el-button data-testid="accounts-create" @click="createVisible = true">新建企业账户</el-button>
    </div>

    <el-alert v-if="error" type="error" :closable="false">{{ friendlyError(error) }}</el-alert>

    <el-descriptions v-if="data" :column="2" border data-testid="accounts-detail">
      <el-descriptions-item label="account_id">{{ data.account_id }}</el-descriptions-item>
      <el-descriptions-item label="名称">{{ data.name }}</el-descriptions-item>
      <el-descriptions-item label="类型">
        <el-tag>{{ data.type }}</el-tag>
      </el-descriptions-item>
      <el-descriptions-item label="状态">{{ data.status }}</el-descriptions-item>
    </el-descriptions>
    <div v-if="data" style="margin-top: 12px">
      <el-button type="primary" data-testid="accounts-goto-members" @click="goMembers">管理成员</el-button>
    </div>
    <el-empty v-else-if="!loading" description="输入 account_id 查询，或新建企业账户" />

    <el-dialog v-model="createVisible" title="新建企业账户" width="420px">
      <el-form>
        <el-form-item label="账户名" required>
          <el-input v-model="createName" data-testid="accounts-create-name" maxlength="100" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" data-testid="accounts-create-submit" :loading="creating" @click="doCreate">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import { createEnterpriseAccount, getAccount } from '@/api/account'
import type { AccountAdminDto } from '@/api/types'
import { useAsyncState } from '@/composables/useAsyncState'
import { ApiError, messageForCode } from '@/api/errorCodes'
import { friendlyError } from '@/utils/errors'

const router = useRouter()
const queryId = ref('')
const createVisible = ref(false)
const creating = ref(false)
const createName = ref('')

const { data, loading, error, reload } = useAsyncState<AccountAdminDto | null>(async () => {
  const id = queryId.value.trim()
  if (!id) return null
  return getAccount(id)
}, null)

async function load() {
  await reload()
}

async function doCreate() {
  if (!createName.value.trim()) {
    ElMessage.warning('请填写账户名')
    return
  }
  creating.value = true
  try {
    const acc = await createEnterpriseAccount(createName.value.trim())
    ElMessage.success(`创建成功：${acc.account_id}`)
    createVisible.value = false
    createName.value = ''
    queryId.value = acc.account_id
    await load()
  } catch (e) {
    const api = e instanceof ApiError ? e : null
    ElMessage.error(api ? messageForCode(api.code, api.message) : '创建失败')
  } finally {
    creating.value = false
  }
}

function goMembers() {
  if (data.value) router.push({ name: 'Members', params: { accountId: data.value.account_id } })
}
</script>

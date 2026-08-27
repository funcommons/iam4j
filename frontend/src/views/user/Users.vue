<template>
  <div class="page-card" data-testid="users-page">
    <h2>用户管理</h2>
    <div class="toolbar">
      <el-input
        v-model="queryId"
        data-testid="users-query-id"
        placeholder="输入 user_id 查询"
        style="width: 280px"
        clearable
        @keyup.enter="load"
      />
      <el-button type="primary" data-testid="users-search" @click="load">查询</el-button>
      <el-button data-testid="users-create" @click="createVisible = true">新建用户</el-button>
    </div>

    <el-alert v-if="error" type="error" :closable="false">{{ friendlyError(error) }}</el-alert>

    <template v-if="data">
      <el-descriptions :column="2" border data-testid="users-detail">
        <el-descriptions-item label="user_id">{{ data.user_id }}</el-descriptions-item>
        <el-descriptions-item label="昵称">{{ data.nickname }}</el-descriptions-item>
        <el-descriptions-item label="手机号">{{ data.phone_masked }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="data.status === 'ACTIVE' ? 'success' : 'danger'">{{ data.status }}</el-tag>
        </el-descriptions-item>
      </el-descriptions>
      <div style="margin-top: 12px">
        <el-button v-if="data.status === 'ACTIVE'" data-testid="users-freeze" @click="freeze('freeze')">冻结</el-button>
        <el-button v-else-if="data.status === 'FROZEN'" data-testid="users-unfreeze" @click="freeze('unfreeze')">解冻</el-button>
      </div>
    </template>
    <el-empty v-else-if="!loading" description="输入 user_id 查询，或新建用户" />

    <el-dialog v-model="createVisible" title="新建用户" width="420px">
      <el-form :model="createForm">
        <el-form-item label="昵称" required>
          <el-input v-model="createForm.nickname" data-testid="users-create-nickname" maxlength="30" />
        </el-form-item>
        <el-form-item label="手机号" required>
          <el-input v-model="createForm.phone" data-testid="users-create-phone" placeholder="1[3-9] 开头 11 位" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" data-testid="users-create-submit" :loading="creating" @click="doCreate">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { changeUserStatus, createUser, getUser } from '@/api/user'
import type { UserDto } from '@/api/types'
import { useAsyncState } from '@/composables/useAsyncState'
import { ApiError, messageForCode } from '@/api/errorCodes'
import { friendlyError } from '@/utils/errors'

const queryId = ref('')
const createVisible = ref(false)
const creating = ref(false)
const createForm = reactive({ nickname: '', phone: '' })

const { data, loading, error, reload } = useAsyncState<UserDto | null>(async () => {
  const id = queryId.value.trim()
  if (!id) return null
  return getUser(id)
}, null)

async function load() {
  await reload()
}

async function doCreate() {
  if (!createForm.nickname || !/^1[3-9]\d{9}$/.test(createForm.phone)) {
    ElMessage.warning('请填写合法昵称与手机号')
    return
  }
  creating.value = true
  try {
    const u = await createUser({ nickname: createForm.nickname, phone: createForm.phone })
    ElMessage.success(`创建成功：${u.user_id}`)
    queryId.value = u.user_id
    createVisible.value = false
    createForm.nickname = ''
    createForm.phone = ''
    await load()
  } catch (e) {
    const api = e instanceof ApiError ? e : null
    ElMessage.error(api ? messageForCode(api.code, api.message) : '创建失败')
  } finally {
    creating.value = false
  }
}

async function freeze(action: 'freeze' | 'unfreeze') {
  if (!data.value) return
  try {
    await changeUserStatus(data.value.user_id, action)
    ElMessage.success(action === 'freeze' ? '已冻结' : '已解冻')
    await load()
  } catch (e) {
    const api = e instanceof ApiError ? e : null
    ElMessage.error(api ? messageForCode(api.code, api.message) : '操作失败')
  }
}
</script>

<template>
  <div class="page-card" data-testid="members-page">
    <h2>成员关系 — 账户 {{ accountId }}</h2>
    <div class="toolbar">
      <el-input
        v-model="localAccountId"
        data-testid="members-account-input"
        placeholder="输入 account_id"
        style="width: 260px"
        @keyup.enter="switchAccount"
      />
      <el-button type="primary" data-testid="members-load" @click="switchAccount">加载成员</el-button>
      <el-button data-testid="members-invite" @click="inviteVisible = true">邀请成员</el-button>
    </div>

    <el-alert v-if="error" type="error" :closable="false">{{ friendlyError(error) }}</el-alert>

    <el-table v-if="accountId" v-loading="loading" :data="rows" data-testid="members-table" size="default">
      <el-table-column prop="membership_id" label="membership_id" width="220" />
      <el-table-column prop="user_id" label="user_id" width="200" />
      <el-table-column prop="role_id" label="role_id" width="200" />
      <el-table-column prop="status" label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'info'">{{ row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="remark" label="备注" />
    </el-table>

    <el-pagination
      v-if="accountId"
      data-testid="members-pagination"
      style="margin-top: 12px"
      layout="total, prev, pager, next, sizes"
      :total="pagination.page.total"
      :current-page="pagination.page.current"
      :page-size="pagination.page.size"
      :page-sizes="[10, 20, 50, 100]"
      @current-change="onPage"
      @size-change="onSize"
    />
    <el-empty v-if="!accountId" description="输入 account_id 加载成员列表" />
    <el-empty v-if="accountId && !loading && rows.length === 0" description="该账户暂无成员" />

    <el-dialog v-model="inviteVisible" title="邀请成员" width="420px">
      <el-form>
        <el-form-item label="user_id" required>
          <el-input v-model="inviteForm.userId" data-testid="members-invite-user" />
        </el-form-item>
        <el-form-item label="role_id" required>
          <el-input v-model="inviteForm.roleId" data-testid="members-invite-role" placeholder="角色 ID（见角色列表接口）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="inviteVisible = false">取消</el-button>
        <el-button type="primary" data-testid="members-invite-submit" :loading="inviting" @click="doInvite">邀请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { inviteMember, pageMembers } from '@/api/membership'
import type { MembershipDto } from '@/api/types'
import { useAsyncState, usePagination } from '@/composables'
import { ApiError, messageForCode } from '@/api/errorCodes'
import { friendlyError } from '@/utils/errors'

const route = useRoute()
const localAccountId = ref<string>((route.params.accountId as string) || '')
const accountId = ref<string>((route.params.accountId as string) || '')
const rows = ref<MembershipDto[]>([])
const inviteVisible = ref(false)
const inviting = ref(false)
const inviteForm = reactive({ userId: '', roleId: '' })

const pagination = usePagination(20)

// fetcher 只取数不做副作用；rows/分页在 data watch 中应用（useAsyncState 序号守卫
// 只保护 data，fetcher 内直接赋值会绕过守卫导致乱序覆盖）
const { data, loading, error, reload } = useAsyncState(async () => {
  if (!accountId.value) return null
  return pageMembers(accountId.value, {
    page: pagination.page.current,
    size: pagination.page.size,
  })
}, null)

watch(data, (vo) => {
  if (!vo) return
  rows.value = vo.records ?? []
  pagination.applyPage(vo)
})

function switchAccount() {
  const next = localAccountId.value.trim()
  // watcher 触发 reload；值未变时（回车重查同账户）手动刷一次
  if (accountId.value === next) {
    void reload()
  } else {
    accountId.value = next
  }
}

function onPage(p: number) {
  pagination.onPageChange(p)
  void reload()
}

function onSize(s: number) {
  pagination.onSizeChange(s)
  void reload()
}

async function doInvite() {
  if (!inviteForm.userId || !inviteForm.roleId) {
    ElMessage.warning('请填写 user_id 与 role_id')
    return
  }
  inviting.value = true
  try {
    await inviteMember(accountId.value, inviteForm.userId, inviteForm.roleId)
    ElMessage.success('邀请已创建（PENDING）')
    inviteVisible.value = false
    inviteForm.userId = ''
    inviteForm.roleId = ''
    void reload()
  } catch (e) {
    const api = e instanceof ApiError ? e : null
    ElMessage.error(api ? messageForCode(api.code, api.message) : '邀请失败')
  } finally {
    inviting.value = false
  }
}

// P0 修复：进入页面（含从账户页跳转/深链）即加载，不等手动点击
watch(accountId, () => {
  pagination.page.current = 1
  void reload()
}, { immediate: true })

// P2 修复：同组件路由参数变化（/accounts/a1/members → /accounts/a2/members）时同步
watch(() => route.params.accountId, (v) => {
  const next = (v as string) || ''
  if (next && next !== localAccountId.value) {
    localAccountId.value = next
    accountId.value = next
  }
})
</script>

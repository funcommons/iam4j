<template>
  <div class="page-card" data-testid="realname-page">
    <h2>实名信息</h2>
    <div class="toolbar">
      <el-select v-model="mode" style="width: 140px" data-testid="realname-mode">
        <el-option label="个人（按 user_id）" value="personal" />
        <el-option label="企业（按 account_id）" value="account" />
      </el-select>
      <el-input
        v-model="queryId"
        data-testid="realname-query-id"
        placeholder="输入 user_id 或 account_id"
        style="width: 280px"
        clearable
        @keyup.enter="load"
      />
      <el-button type="primary" data-testid="realname-search" @click="load">查询</el-button>
    </div>

    <el-alert v-if="error" type="error" :closable="false">{{ friendlyError(error) }}</el-alert>

    <el-descriptions v-if="data" :column="2" border data-testid="realname-detail">
      <el-descriptions-item label="类型">{{ data.realname_type ?? '-' }}</el-descriptions-item>
      <el-descriptions-item label="状态">
        <el-tag>{{ data.status ?? '-' }}</el-tag>
      </el-descriptions-item>
      <el-descriptions-item label="姓名">{{ data.real_name ?? '-' }}</el-descriptions-item>
      <el-descriptions-item label="证件号">{{ data.id_no_masked ?? '-' }}</el-descriptions-item>
    </el-descriptions>
    <el-empty v-else-if="!loading" description="输入 ID 查询实名信息" />
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { getAccountRealName, getPersonalRealName } from '@/api/realName'
import type { RealNameDto } from '@/api/types'
import { useAsyncState } from '@/composables/useAsyncState'
import { friendlyError } from '@/utils/errors'

const mode = ref<'personal' | 'account'>('personal')
const queryId = ref('')

const { data, loading, error, reload } = useAsyncState<RealNameDto | null>(async () => {
  const id = queryId.value.trim()
  if (!id) return null
  return mode.value === 'personal' ? getPersonalRealName(id) : getAccountRealName(id)
}, null)

async function load() {
  await reload()
}
</script>

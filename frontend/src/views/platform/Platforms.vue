<template>
  <div class="page-card" data-testid="platforms-page">
    <h2>三方平台管理</h2>
    <div class="toolbar">
      <el-input
        v-model="keyword"
        data-testid="platforms-keyword"
        placeholder="按 type / 名称搜索"
        style="width: 240px"
        clearable
        @keyup.enter="search"
      />
      <el-button data-testid="platforms-search" @click="search">查询</el-button>
      <el-button data-testid="platforms-reload" @click="reload">刷新</el-button>
      <el-button type="primary" data-testid="platforms-create" @click="createVisible = true">新建平台</el-button>
    </div>

    <el-alert v-if="error" type="error" :closable="false">{{ friendlyError(error) }}</el-alert>

    <el-table v-loading="loading" :data="rows" data-testid="platforms-table">
      <el-table-column prop="platform_id" label="platform_id" width="210" />
      <el-table-column prop="platform_type" label="type" width="160" />
      <el-table-column prop="platform_name" label="名称" />
      <el-table-column prop="is_active" label="启用" width="90">
        <template #default="{ row }">
          <el-tag :type="row.is_active ? 'success' : 'info'">{{ row.is_active ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="bind_count_limit" label="绑定上限" width="100" />
      <el-table-column label="操作" width="120">
        <template #default="{ row }">
          <el-button link type="primary" @click="toggle(row)">{{ row.is_active ? '停用' : '启用' }}</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      style="margin-top: 12px"
      layout="total, prev, pager, next"
      :total="pagination.page.total"
      :current-page="pagination.page.current"
      :page-size="pagination.page.size"
      @current-change="onPage"
    />

    <el-dialog v-model="createVisible" title="新建平台" width="480px">
      <el-form>
        <el-form-item label="platform_type" required>
          <el-input v-model="form.platformType" data-testid="platforms-create-type" placeholder="小写字母/数字/下划线 2-50 字符" />
        </el-form-item>
        <el-form-item label="名称" required>
          <el-input v-model="form.platformName" data-testid="platforms-create-name" maxlength="100" />
        </el-form-item>
        <el-form-item label="绑定上限">
          <el-input-number v-model="form.bindCountLimit" :min="1" :max="99" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" data-testid="platforms-create-submit" :loading="creating" @click="doCreate">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { adminListPlatforms, createPlatform, togglePlatform } from '@/api/platform'
import type { PlatformAdminDto } from '@/api/types'
import { useAsyncState, usePagination } from '@/composables'
import { ApiError, messageForCode } from '@/api/errorCodes'
import { friendlyError } from '@/utils/errors'

const rows = ref<PlatformAdminDto[]>([])
const createVisible = ref(false)
const creating = ref(false)
const form = reactive({ platformType: '', platformName: '', bindCountLimit: 1 })
const keyword = ref('')
const pagination = usePagination(20)

// 同 Members：fetcher 无副作用，data watch 应用（序号守卫内）
const { data, loading, error, reload } = useAsyncState(async () => {
  return adminListPlatforms(pagination.page.current, pagination.page.size, keyword.value.trim() || undefined)
}, null)

watch(data, (vo) => {
  if (!vo) return
  rows.value = vo.records ?? []
  pagination.applyPage(vo)
})

// P2 修复：进入页面即加载
onMounted(() => void reload())

function search() {
  pagination.page.current = 1
  void reload()
}

function onPage(p: number) {
  pagination.onPageChange(p)
  void reload()
}

async function doCreate() {
  if (!/^[a-z][a-z0-9_]{1,49}$/.test(form.platformType) || !form.platformName.trim()) {
    ElMessage.warning('请检查 platform_type 格式与名称')
    return
  }
  creating.value = true
  try {
    const p = await createPlatform({
      platform_type: form.platformType,
      platform_name: form.platformName.trim(),
      bind_count_limit: form.bindCountLimit,
    })
    ElMessage.success(`创建成功：${p.platform_id}`)
    createVisible.value = false
    form.platformType = ''
    form.platformName = ''
    void reload()
  } catch (e) {
    const api = e instanceof ApiError ? e : null
    ElMessage.error(api ? messageForCode(api.code, api.message) : '创建失败')
  } finally {
    creating.value = false
  }
}

async function toggle(row: PlatformAdminDto) {
  try {
    await togglePlatform(row.platform_id, !row.is_active)
    ElMessage.success(row.is_active ? '已停用' : '已启用')
    void reload()
  } catch (e) {
    const api = e instanceof ApiError ? e : null
    ElMessage.error(api ? messageForCode(api.code, api.message) : '操作失败')
  }
}
</script>

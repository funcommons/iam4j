<template>
  <div class="login-wrap" data-testid="login-page">
    <el-card class="login-card">
      <h2 class="title"><i class="ri-shield-keyhole-line" /> iam4j 管理控制台</h2>
      <el-form :model="form" @submit.prevent="doLogin">
        <el-form-item>
          <el-input
            v-model="form.operatorKey"
            data-testid="login-key"
            placeholder="操作员密钥（IAM4J_OPERATOR_KEY）"
            type="password"
            show-password
            size="large"
          />
        </el-form-item>
        <el-form-item>
          <el-select v-model="form.role" data-testid="login-role" size="large" style="width: 100%">
            <el-option label="平台管理员（PLATFORM_ADMIN）" value="PLATFORM_ADMIN" />
            <el-option label="账户管理员（ACCOUNT_ADMIN）" value="ACCOUNT_ADMIN" />
            <el-option label="超级管理员（SUPER_ADMIN）" value="SUPER_ADMIN" />
          </el-select>
        </el-form-item>
        <el-button
          type="primary"
          size="large"
          style="width: 100%"
          data-testid="login-submit"
          :loading="loading"
          native-type="submit"
        >
          登 录
        </el-button>
      </el-form>
      <p v-if="errorMsg" class="error" data-testid="login-error">{{ errorMsg }}</p>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { ApiError } from '@/api/errorCodes'
import { messageForCode } from '@/api/errorCodes'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const form = reactive({ operatorKey: '', role: 'PLATFORM_ADMIN' })
const loading = ref(false)
const errorMsg = ref('')

async function doLogin() {
  if (!form.operatorKey) {
    errorMsg.value = '请输入操作员密钥'
    return
  }
  loading.value = true
  errorMsg.value = ''
  try {
    // operator key 仅在登录成功后由 store 记住（失败不落存储）
    await userStore.login({ operator_key: form.operatorKey, roles: [form.role] })
    const redirect = (route.query.redirect as string) || '/'
    router.push(redirect)
  } catch (e) {
    const api = e instanceof ApiError ? e : null
    errorMsg.value = api ? messageForCode(api.code, api.message) : '网络异常，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-wrap {
  height: 100vh; display: flex; align-items: center; justify-content: center;
  background: linear-gradient(135deg, #001529 0%, #003a70 100%);
}
.login-card { width: 380px; }
.title { display: flex; align-items: center; gap: 8px; justify-content: center; }
.error { color: #f56c6c; font-size: 13px; }
</style>

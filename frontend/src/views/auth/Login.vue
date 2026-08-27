<template>
  <div class="login-page" data-testid="login-page" :style="loginPageStyle">
    <div class="login-card">
      <div class="brand-area">
        <h1 class="brand-title">{{ oemTitle }}</h1>
        <p class="brand-subtitle">{{ oemSubtitle }}</p>
      </div>

      <div class="form-area">
        <h2 class="form-title">{{ t('auth.welcome-back') }}</h2>
        <p class="form-subtitle">{{ t('auth.login-to-continue') }}</p>

        <el-form ref="formRef" :model="form" :rules="rules" @submit.prevent="handleLogin">
          <el-form-item class="fc-form-item" prop="operatorKey">
            <el-input class="fc-input"
              v-model="form.operatorKey"
              data-testid="login-key"
              type="password"
              show-password
              :placeholder="t('auth.operator-key-placeholder')"
              :prefix-icon="Key"
              size="large"
              @keyup.enter="handleLogin"
            />
          </el-form-item>

          <el-form-item class="fc-form-item" prop="role">
            <FcSelect
              v-model="form.role"
              data-testid="login-role"
              :options="roleOptions"
              :placeholder="t('auth.role-placeholder')"
              size="large"
            />
          </el-form-item>

          <div v-if="mockEnabled" class="mock-hint">
            <i class="ri-information-line" />
            <span>{{ t('auth.mock-hint') }}</span>
          </div>

          <el-form-item class="fc-form-item">
            <FcButton
              type="primary"
              size="large"
              :loading="loading"
              class="submit-btn"
              data-testid="login-submit"
              @click="handleLogin"
            >
              {{ t('auth.login-btn') }}
            </FcButton>
          </el-form-item>
        </el-form>

        <p v-if="errorMsg" class="login-error" data-testid="login-error">{{ errorMsg }}</p>
      </div>

      <div v-if="oemFooter" class="footer">{{ oemFooter }}</div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { FcButton, FcSelect } from '@/components/sdk'
import type { FormInstance, FormRules } from 'element-plus'
import { Key } from '@element-plus/icons-vue'
import { useUserStore, OPERATOR_ROLES } from '@/store/user'
import { useOemStore } from '@/store/oem'
import { ApiError } from '@/api/errorCodes'

defineOptions({ name: 'LoginPage' })

const { t } = useI18n()
const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const oem = useOemStore()

const oemTitle = computed(() => oem.config.title || 'iam4j')
const oemSubtitle = computed(() => oem.config.subtitle || t('auth.default-subtitle'))
const oemFooter = computed(() => oem.config.footerText || '')
const loginPageStyle = computed(() => {
  if (oem.config.loginBgUrl) {
    return {
      backgroundImage: `url(${oem.config.loginBgUrl})`,
      backgroundSize: 'cover',
      backgroundPosition: 'center',
    }
  }
  return {}
})

const formRef = ref<FormInstance>()
const loading = ref(false)
const errorMsg = ref('')
// dev mock 开关 (?devmock=1 引导写入) — 提示文案用
const mockEnabled = ref(
  typeof localStorage !== 'undefined' && localStorage.getItem('iam4j:dev-mock') === '1',
)

const form = reactive({
  operatorKey: '',
  role: 'PLATFORM_ADMIN' as string,
})

const roleOptions = computed(() => [
  { label: t('auth.role.PLATFORM_ADMIN'), value: 'PLATFORM_ADMIN' },
  { label: t('auth.role.ACCOUNT_ADMIN'), value: 'ACCOUNT_ADMIN' },
  { label: t('auth.role.SUPER_ADMIN'), value: 'SUPER_ADMIN' },
])

const rules: FormRules = {
  operatorKey: [
    { required: true, message: t('auth.operator-key-required'), trigger: 'blur' },
  ],
}

async function handleLogin() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  if (!(OPERATOR_ROLES as readonly string[]).includes(form.role)) {
    errorMsg.value = t('auth.role-placeholder')
    return
  }

  loading.value = true
  errorMsg.value = ''
  try {
    // 密钥只在登录成功后进入会话态；失败不落任何存储
    await userStore.login({ operator_key: form.operatorKey, roles: [form.role] })
    const redirect = (route.query.redirect as string) || '/console/app/dashboard'
    router.replace(redirect)
  } catch (e) {
    errorMsg.value = e instanceof ApiError && e.message ? e.message : t('auth.login-failed')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped lang="scss">
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #e0f2fe 0%, #f0fdfa 100%);
  padding: 20px;
}

.login-card {
  width: 420px;
  max-width: 100%;
  background: #ffffff;
  border-radius: 16px;
  padding: 40px 36px 28px;
  box-shadow: 0 10px 40px rgba(15, 23, 42, 0.08);
}

.brand-area {
  text-align: center;
  margin-bottom: 32px;
}

.brand-title {
  margin: 0 0 6px;
  font-size: 22px;
  font-weight: 700;
  color: var(--el-color-primary);
  letter-spacing: 0.5px;
}

.brand-subtitle {
  margin: 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.form-area { margin-bottom: 16px; }

.form-title {
  margin: 0 0 4px;
  font-size: 20px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.form-subtitle {
  margin: 0 0 24px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

:deep(.el-input__wrapper) {
  border-radius: 8px;
  padding-left: 12px;
}
:deep(.el-input--large .el-input__wrapper) {
  padding: 4px 12px;
}

.login-error {
  margin: 0 0 8px;
  font-size: 13px;
  color: var(--el-color-danger);
  text-align: center;
}

.submit-btn {
  width: 100%;
  border-radius: 8px;
  font-weight: 600;
  letter-spacing: 2px;
}

.mock-hint {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: -4px 0 16px;
  padding: 8px 12px;
  background: #fef3c7;
  border-radius: 6px;
  font-size: 12px;
  color: #92400e;
  i { font-size: 14px; }
}

.footer {
  margin-top: 12px;
  text-align: center;
  font-size: 12px;
  color: var(--el-text-color-placeholder);
}

@media (max-width: 480px) {
  .login-card {
    padding: 32px 24px 20px;
    border-radius: 12px;
  }
  .brand-title { font-size: 20px; }
  .form-title { font-size: 18px; }
}
</style>

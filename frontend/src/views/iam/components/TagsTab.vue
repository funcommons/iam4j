<template>
  <div class="tags-tab" data-testid="tags-tab">
    <div class="tags-current">
      <div class="tags-current-title">{{ t('iam.tags-current') }}</div>
      <div v-if="tags.length > 0" class="tags-current-list" data-testid="tags-list">
        <FcTag v-for="tg in tags" :key="tg.tag" color="primary" size="sm">
          {{ tg.tag }}{{ tg.name ? ` · ${tg.name}` : '' }}
        </FcTag>
      </div>
      <FcEmpty v-else :description="t('iam.tags-empty')" />
    </div>

    <div class="tags-editor">
      <div class="tags-current-title">{{ t('iam.tags-set') }}</div>
      <p class="tags-hint">{{ t('iam.tags-hint') }}</p>
      <div class="tags-input-row">
        <el-input class="fc-input"
          v-model="tagInput"
          data-testid="tags-input"
          :placeholder="t('iam.tags-input-ph')"
          style="width: 320px"
          clearable
          @keyup.enter="doSet"
        />
        <FcButton type="primary" data-testid="tags-submit" :loading="saving" :disabled="!canWrite" @click="doSet">
          {{ t('common.confirm') }}
        </FcButton>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { FcTag, FcEmpty, FcButton, toast } from '@/components/sdk'
import { useUserStore } from '@/store/user'
import { listAccountTags, setAccountTags } from '@/api/account'
import type { AccountTagDto } from '@/api/types'

/** 账户标签（ACCT-013/014）：整组覆盖设置。 */
defineOptions({ name: 'TagsTab' })

const props = defineProps<{ accountId: string }>()

const { t } = useI18n()
const userStore = useUserStore()

const canWrite = computed(() => userStore.can('ACCOUNT_ADMIN'))

const tags = ref<AccountTagDto[]>([])
const tagInput = ref('')
const saving = ref(false)

async function reload() {
  try {
    tags.value = await listAccountTags(props.accountId)
    tagInput.value = tags.value.map((x) => x.tag).filter((x) => x != null).join(',')
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  }
}

onMounted(() => void reload())

async function doSet() {
  const parsed = tagInput.value
    .split(/[,，\s]+/)
    .map((x) => Number.parseInt(x, 10))
    .filter((x) => Number.isInteger(x))
  saving.value = true
  try {
    await setAccountTags(props.accountId, parsed)
    toast.success(t('iam.tags-set-done'))
    void reload()
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  } finally {
    saving.value = false
  }
}
</script>

<style scoped lang="scss">
.tags-tab {
  display: flex;
  flex-direction: column;
  gap: 20px;
}
.tags-current-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--app-text);
  margin-bottom: 8px;
}
.tags-current-list {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}
.tags-hint {
  margin: 0 0 10px;
  font-size: 12px;
  color: var(--app-text-tertiary);
}
.tags-input-row {
  display: flex;
  gap: 8px;
}
</style>

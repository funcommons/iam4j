<template>
  <div class="tags-tab" data-testid="tags-tab">
    <div class="tags-current">
      <div class="tags-current-title">{{ t('iam.tags-current') }}</div>
      <div v-if="tags.length > 0" class="tags-current-list" data-testid="tags-list">
        <FcTag v-for="tg in tags" :key="tg.tag_id" color="primary" size="sm">
          {{ tg.label || tg.tag_value || tg.tag_id }}<span v-if="tg.category" class="tag-cat"> · {{ tg.category }}</span>
        </FcTag>
      </div>
      <FcEmpty v-else :description="t('iam.tags-empty')" />
    </div>

    <div class="tags-editor">
      <div class="tags-current-title">{{ t('iam.tags-set') }}</div>
      <p class="tags-hint">{{ t('iam.tags-hint') }}</p>
      <div class="tags-input-row">
        <el-input
          v-model="tagInput"
          class="fc-input"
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

/**
 * 账户标签（ACCT-013/014）。
 * 后端 SetAccountTagsRequest: { tagIds } 字典标签 id 全量覆盖（实测核对）。
 */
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
    tagInput.value = tags.value.map((x) => x.tag_id).filter((x) => x != null).join(',')
  } catch (e: unknown) {
    toast.error(e instanceof Error ? e.message : t('iam.action-failed'))
  }
}

onMounted(() => void reload())

async function doSet() {
  const tagIds = tagInput.value
    .split(/[,，\s]+/)
    .map((x) => Number.parseInt(x, 10))
    .filter((x) => Number.isInteger(x))
  saving.value = true
  try {
    const applied = await setAccountTags(props.accountId, tagIds)
    // 后端返回实际生效的标签（不存在的字典 id 会被忽略）→ 回显真实态
    tags.value = Array.isArray(applied) ? applied : []
    tagInput.value = tags.value.map((x) => x.tag_id).filter((x) => x != null).join(',')
    toast.success(t('iam.tags-set-done'))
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
.tag-cat {
  opacity: 0.65;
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

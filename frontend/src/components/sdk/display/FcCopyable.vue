<script setup lang="ts">
defineOptions({ name: 'FcCopyable' })
/**
 * FcCopyable — 可点击复制的等宽文本 (SDK).
 *
 * 人性化基座能力复用: 点击整块文本即复制 (useClipboard 自带降级 + toast 反馈),
 * 悬停浮出复制 icon 提示可点。用于雪花 ID / access_key 等需要转抄的长串。
 *
 * 用法:
 *   <FcCopyable :value="row.user_id" />
 *   <FcCopyable :value="cred.secret" :mask="true" />  (展示打码, 复制原文)
 */
import { computed } from 'vue'
import { useClipboard } from '@/composables'

const props = withDefaults(defineProps<{
  /** 实际复制的内容 */
  value: string | number | null | undefined
  /** 展示文本, 缺省用 value */
  display?: string
  /** 展示打码 (中段 *), 复制仍为原文 */
  mask?: boolean
}>(), {
  display: '',
  mask: false,
})

const clipboard = useClipboard()

const shown = computed(() => {
  const raw = props.display || String(props.value ?? '')
  if (!props.mask || raw.length <= 8) return raw
  return raw.slice(0, 4) + '****' + raw.slice(-4)
})

function onCopy() {
  const v = props.value
  if (v === null || v === undefined || v === '') return
  void clipboard.copy(String(v))
}
</script>

<template>
  <span class="fc-copyable" role="button" tabindex="0" title=""
    @click="onCopy" @keydown.enter.prevent="onCopy">
    <code class="fc-copyable-text">{{ shown }}</code>
    <i class="ri-file-copy-line fc-copyable-icon" aria-hidden="true" />
  </span>
</template>

<style scoped lang="scss">
.fc-copyable {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  max-width: 100%;
  cursor: pointer;
  vertical-align: middle;
}

.fc-copyable-text {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
  padding: 1px 6px;
  background: var(--app-bg-muted, #f5f5f7);
  border-radius: 4px;
  color: var(--app-text);
  word-break: break-all;
}

.fc-copyable-icon {
  font-size: 13px;
  color: var(--app-text-quaternary, #bbb);
  opacity: 0;
  transition: opacity 0.12s;
}

.fc-copyable:hover .fc-copyable-icon,
.fc-copyable:focus-visible .fc-copyable-icon {
  opacity: 1;
  color: var(--app-color-primary);
}
</style>

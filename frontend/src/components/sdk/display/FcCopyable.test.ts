import { describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import FcCopyable from './FcCopyable.vue'

// FcCopyable — 点击复制长 ID（人性化基座能力复用 useClipboard）
const copySpy = vi.fn().mockResolvedValue(true)
vi.mock('@/composables', () => ({
  useClipboard: () => ({ copy: copySpy }),
}))

describe('FcCopyable', () => {
  it('渲染 value，hover 图标存在', () => {
    const w = mount(FcCopyable, { props: { value: '351239648992911360' } })
    expect(w.text()).toContain('351239648992911360')
    expect(w.find('.fc-copyable-icon').exists()).toBe(true)
  })

  it('点击 → copy(value) 且 toast 由 useClipboard 负责', async () => {
    const w = mount(FcCopyable, { props: { value: 'abc-123' } })
    await w.find('.fc-copyable').trigger('click')
    expect(copySpy).toHaveBeenCalledWith('abc-123')
  })

  it('空值点击不触发复制', async () => {
    copySpy.mockClear()
    const w = mount(FcCopyable, { props: { value: '' } })
    await w.find('.fc-copyable').trigger('click')
    expect(copySpy).not.toHaveBeenCalled()
  })

  it('mask=true 展示打码但复制原文', async () => {
    const w = mount(FcCopyable, { props: { value: 'sk_abcdef1234567890', mask: true } })
    expect(w.text()).not.toContain('sk_abcdef1234567890')
    expect(w.text()).toContain('****')
    await w.find('.fc-copyable').trigger('click')
    expect(copySpy).toHaveBeenCalledWith('sk_abcdef1234567890')
  })
})

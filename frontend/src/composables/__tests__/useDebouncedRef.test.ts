import { describe, expect, it, vi } from 'vitest'
import { useDebouncedRef } from '../useDebouncedRef'

describe('useDebouncedRef', () => {
  it('延迟后更新值（vi.useFakeTimers）', async () => {
    vi.useFakeTimers()
    const r = useDebouncedRef('a', 100)
    r.value = 'b'
    expect(r.value).toBe('a') // 未到延迟
    await vi.advanceTimersByTimeAsync(150)
    expect(r.value).toBe('b')
    vi.useRealTimers()
  })

  it('连续 set 合并到最后一次', async () => {
    vi.useFakeTimers()
    const r = useDebouncedRef('', 50)
    r.value = '1'
    await vi.advanceTimersByTimeAsync(20)
    r.value = '2'
    await vi.advanceTimersByTimeAsync(20)
    r.value = '3'
    await vi.advanceTimersByTimeAsync(100)
    expect(r.value).toBe('3')
    vi.useRealTimers()
  })
})

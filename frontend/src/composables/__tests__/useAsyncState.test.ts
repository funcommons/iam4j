import { describe, expect, it, vi } from 'vitest'
import { useAsyncState } from '../useAsyncState'

describe('useAsyncState', () => {
  it('成功路径：loading 三态 + data 落位', async () => {
    const fetcher = vi.fn(async () => ({ v: 1 }))
    const s = useAsyncState(fetcher)
    expect(s.data.value).toBeNull()
    const p = s.reload()
    expect(s.loading.value).toBe(true)
    await p
    expect(s.loading.value).toBe(false)
    expect(s.error.value).toBeNull()
    expect(s.data.value).toEqual({ v: 1 })
    expect(fetcher).toHaveBeenCalledTimes(1)
  })

  it('失败路径：error 捕获且不清空旧 data', async () => {
    let fail = false
    const s = useAsyncState(async () => {
      if (fail) throw new Error('boom')
      return 'ok'
    })
    await s.reload()
    expect(s.data.value).toBe('ok')

    fail = true
    await s.reload()
    expect(s.error.value).toBeInstanceOf(Error)
    expect(s.error.value!.message).toBe('boom')
    expect(s.loading.value).toBe(false)
  })

  it('loadOnce 只拉一次', async () => {
    const fetcher = vi.fn(async () => 1)
    const s = useAsyncState(fetcher)
    await s.loadOnce()
    await s.loadOnce()
    expect(fetcher).toHaveBeenCalledTimes(1)
    // reload 强制刷新
    await s.reload()
    expect(fetcher).toHaveBeenCalledTimes(2)
  })

  it('非 Error 抛出物包装为 Error', async () => {
    const s = useAsyncState(async () => {
      throw 'string-error'
    })
    await s.reload()
    expect(s.error.value).toBeInstanceOf(Error)
    expect(s.error.value!.message).toBe('string-error')
  })
})

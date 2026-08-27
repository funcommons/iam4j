import { ref, shallowRef, type Ref } from 'vue'

/**
 * 异步三态（loading/error/data）+ 手动重载。
 * 序号守卫：慢响应返回后不覆盖更新的数据（乱序竞态）。
 */
export function useAsyncState<T>(fetcher: () => Promise<T>, initial: T | null = null) {
  const data: Ref<T | null> = shallowRef(initial)
  const loading = ref(false)
  const error = ref<Error | null>(null)
  let loaded = false
  let seq = 0

  async function reload(): Promise<void> {
    const mySeq = ++seq
    loading.value = true
    error.value = null
    try {
      const result = await fetcher()
      if (mySeq !== seq) return // 已有更新的请求，丢弃过期结果
      data.value = result
      loaded = true
    } catch (e) {
      if (mySeq !== seq) return
      error.value = e instanceof Error ? e : new Error(String(e))
    } finally {
      if (mySeq === seq) loading.value = false
    }
  }

  async function loadOnce(): Promise<void> {
    if (!loaded) await reload()
  }

  return { data, loading, error, reload, loadOnce }
}

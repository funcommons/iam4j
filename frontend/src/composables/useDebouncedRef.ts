import { customRef, type Ref } from 'vue'

/** 防抖 ref — 搜索框输入场景。 */
export function useDebouncedRef<T>(value: T, delay = 300): Ref<T> {
  let timer: ReturnType<typeof setTimeout> | null = null
  return customRef<T>((track, trigger) => ({
    get() {
      track()
      return value
    },
    set(nv: T) {
      if (timer) clearTimeout(timer)
      timer = setTimeout(() => {
        value = nv
        trigger()
      }, delay)
    },
  }))
}

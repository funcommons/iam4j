import { reactive } from 'vue'

/** 分页状态（后端 IPage：current/size/total）。size 上限对齐后端 @Max(100)。 */
export function usePagination(defaultSize = 20, maxSize = 100) {
  const page = reactive({ current: 1, size: defaultSize, total: 0 })

  function clamp(v: number): number {
    return Math.min(Math.max(1, Math.floor(v || 1)), maxSize)
  }

  function onPageChange(p: number) {
    page.current = p
  }

  function onSizeChange(s: number) {
    page.size = clamp(s)
    page.current = 1
  }

  function applyPage(vo: { current?: number; size?: number; total?: number }) {
    page.current = vo.current ?? page.current
    page.size = clamp(vo.size ?? page.size)
    page.total = vo.total ?? 0
  }

  return { page, onPageChange, onSizeChange, applyPage, clamp }
}

import { describe, expect, it } from 'vitest'
import { usePagination } from '../usePagination'

describe('usePagination', () => {
  it('默认分页 1/20', () => {
    const { page } = usePagination()
    expect(page.current).toBe(1)
    expect(page.size).toBe(20)
    expect(page.total).toBe(0)
  })

  it('onSizeChange 钳制到 [1,100] 且重置到第一页', () => {
    const p = usePagination()
    p.page.current = 3
    p.onSizeChange(500)
    expect(p.page.size).toBe(100)
    expect(p.page.current).toBe(1)

    p.onSizeChange(0)
    expect(p.page.size).toBe(1)
  })

  it('applyPage 应用后端 IPage 字段', () => {
    const p = usePagination()
    p.applyPage({ current: 2, size: 50, total: 101 })
    expect(p.page.current).toBe(2)
    expect(p.page.size).toBe(50)
    expect(p.page.total).toBe(101)
  })

  it('onPageChange 记录页码', () => {
    const p = usePagination()
    p.onPageChange(7)
    expect(p.page.current).toBe(7)
  })
})

import { describe, expect, it, beforeEach } from 'vitest'
import { getOrCreateTraceId, TRACE_ID_STORAGE_KEY } from '../trace'

describe('getOrCreateTraceId', () => {
  beforeEach(() => {
    localStorage.clear()
  })

  it('生成 uuid v4 格式', () => {
    const id = getOrCreateTraceId()
    expect(id).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/)
  })

  it('同标签页内复用同一 trace id', () => {
    const a = getOrCreateTraceId()
    const b = getOrCreateTraceId()
    expect(b).toBe(a)
  })

  it('写入 localStorage 且带时间戳', () => {
    getOrCreateTraceId()
    const raw = localStorage.getItem(TRACE_ID_STORAGE_KEY)
    expect(raw).toBeTruthy()
    expect(JSON.parse(raw!).ts).toBeGreaterThan(0)
  })

  it('过期（30min 前）后滚动新 id', () => {
    getOrCreateTraceId()
    const raw = JSON.parse(localStorage.getItem(TRACE_ID_STORAGE_KEY)!)
    raw.ts = Date.now() - 31 * 60 * 1000
    localStorage.setItem(TRACE_ID_STORAGE_KEY, JSON.stringify(raw))
    const next = getOrCreateTraceId()
    expect(next).not.toBe(raw.id)
  })

  it('存储损坏数据时降级重新生成', () => {
    localStorage.setItem(TRACE_ID_STORAGE_KEY, 'not-json{')
    const id = getOrCreateTraceId()
    expect(id).toMatch(/^[0-9a-f-]{36}$/)
  })
})

/**
 * X-Trace-Id 生成与续期 — 与后端 framework4j trace 体系打通。
 * 同一标签页内复用同一 trace id（后端可串联整段操作），30 分钟滚动一次。
 */
const TRACE_ID_STORAGE_KEY = 'iam4j:trace_id'
const TRACE_TTL_MS = 30 * 60 * 1000

function randomTraceId(): string {
  // crypto.randomUUID 优先；退化到 Math.random（uuid v4 格式）
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) {
    return crypto.randomUUID()
  }
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0
    return (c === 'x' ? r : (r & 0x3) | 0x8).toString(16)
  })
}

export { TRACE_ID_STORAGE_KEY }

export function getOrCreateTraceId(storage: Storage | null = safeStorage()): string {
  if (!storage) return randomTraceId()
  try {
    const raw = storage.getItem(TRACE_ID_STORAGE_KEY)
    if (raw) {
      const { id, ts } = JSON.parse(raw) as { id: string; ts: number }
      if (id && Date.now() - ts < TRACE_TTL_MS) return id
    }
  } catch {
    // 损坏数据 → 重新生成
  }
  const next = { id: randomTraceId(), ts: Date.now() }
  try {
    storage.setItem(TRACE_ID_STORAGE_KEY, JSON.stringify(next))
  } catch {
    // 隐私模式等存储不可用 → 每次随机
  }
  return next.id
}

function safeStorage(): Storage | null {
  try {
    return typeof localStorage !== 'undefined' ? localStorage : null
  } catch {
    return null
  }
}

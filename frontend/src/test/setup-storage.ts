/**
 * vitest jsdom 环境下 localStorage/sessionStorage 缺失的兜底。
 * （Node 22.4+ 实验性 webstorage 与 vitest 全局注入冲突时 window.localStorage 会丢失。）
 * 内存实现仅用于单元测试 — trace/store 的读写语义测试足够。
 */
class MemoryStorage implements Storage {
  private map = new Map<string, string>()
  get length(): number {
    return this.map.size
  }
  clear(): void {
    this.map.clear()
  }
  getItem(key: string): string | null {
    return this.map.has(key) ? this.map.get(key)! : null
  }
  key(index: number): string | null {
    return Array.from(this.map.keys())[index] ?? null
  }
  removeItem(key: string): void {
    this.map.delete(key)
  }
  setItem(key: string, value: string): void {
    this.map.set(key, String(value))
  }
}

function ensure(name: 'localStorage' | 'sessionStorage') {
  const g = globalThis as unknown as Record<string, unknown>
  const w = (typeof window !== 'undefined' ? window : undefined) as unknown as Record<string, unknown> | undefined
  const existing = (w?.[name] ?? g[name]) as Storage | undefined
  if (existing && typeof existing.getItem === 'function') return
  const impl = new MemoryStorage()
  if (w) {
    try {
      Object.defineProperty(w, name, { value: impl, configurable: true })
    } catch {
      /* ignore */
    }
  }
  try {
    Object.defineProperty(globalThis, name, { value: impl, configurable: true, writable: true })
  } catch {
    /* ignore */
  }
}

ensure('localStorage')
ensure('sessionStorage')

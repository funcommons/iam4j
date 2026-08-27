/** 后端 timestamp（毫秒）/ OffsetDateTime 字符串 → 本地可读格式。 */
export function formatTimestamp(ms: number | string | null | undefined): string {
  if (ms === null || ms === undefined || ms === '') return '-'
  const n = typeof ms === 'string' ? Number(ms) : ms
  if (!Number.isFinite(n) || n <= 0) return '-'
  return new Date(n).toLocaleString('zh-CN', { hour12: false })
}

export function formatOffsetDateTime(s: string | null | undefined): string {
  if (!s) return '-'
  const d = new Date(s)
  return Number.isNaN(d.getTime()) ? s : d.toLocaleString('zh-CN', { hour12: false })
}

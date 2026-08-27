/** 前端日志 — 生产环境降噪，开发全量。统一前缀便于过滤。 */
const isDev = import.meta.env?.DEV ?? false

export const logger = {
  debug(...args: unknown[]) {
    if (isDev) console.debug('[iam4j]', ...args)
  },
  info(...args: unknown[]) {
    console.info('[iam4j]', ...args)
  },
  warn(...args: unknown[]) {
    console.warn('[iam4j]', ...args)
  },
  error(...args: unknown[]) {
    console.error('[iam4j]', ...args)
  },
}

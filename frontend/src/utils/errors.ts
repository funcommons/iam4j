import { ApiError, messageForCode } from '@/api/errorCodes'

/** 页面错误提示统一出口：ApiError 走文案映射，其他显示通用网络文案。 */
export function friendlyError(e: unknown, fallback = '网络异常，请稍后重试'): string {
  if (e instanceof ApiError) {
    return messageForCode(e.code, e.message)
  }
  return fallback
}

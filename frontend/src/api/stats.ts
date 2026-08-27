import { http } from './request'

/** GET /v1/stats/console 响应（IamStatsController，SNAKE_CASE） */
export interface ConsoleStatsVo {
  totals: {
    users: number
    accounts: number
    memberships: number
    pending_real_name_changes: number
    pending_invitations: number
  }
  /** 近 30 天每日新增（东八区自然日，无数据日不出现在数组中） */
  users_created_daily: { date: string; count: number }[]
  account_type_distribution: { type: string; count: number }[]
  top_accounts_by_members: { account_id: number | string; name: string; member_count: number }[]
}

/** 控制台聚合统计（SUPER_ADMIN / PLATFORM_ADMIN 可读；ACCOUNT_ADMIN 会 403） */
export function getConsoleStats(): Promise<ConsoleStatsVo> {
  return http.get('/api/v1/stats/console')
}

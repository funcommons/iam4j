package fun.commons.iam4j.identity.dto;

import java.util.List;

/**
 * 控制台 Dashboard 聚合统计（只读）— GET /v1/stats/console。
 *
 * <p>全部为非敏感聚合计数，供管理控制台首屏图表使用；
 * Jackson 全局 SNAKE_CASE 序列化。
 */
public record ConsoleStatsDto(
        Totals totals,
        List<DailyCount> usersCreatedDaily,
        List<TypeCount> accountTypeDistribution,
        List<AccountMemberCount> topAccountsByMembers
) {

    /** 核心实体计数 + 待办数 */
    public record Totals(
            long users,
            long accounts,
            long memberships,
            long pendingRealNameChanges,
            long pendingInvitations
    ) {}

    /** 单日新增用户（近 30 天，东八区自然日） */
    public record DailyCount(String date, long count) {}

    /** 账户类型分布（PERSONAL / ENTERPRISE） */
    public record TypeCount(String type, long count) {}

    /** 成员规模 Top 账户（ACTIVE 成员数，最多 5 条） */
    public record AccountMemberCount(Long accountId, String name, long memberCount) {}
}

package fun.commons.iam4j.identity.dto;

import java.time.OffsetDateTime;

/**
 * 统一审计日志条目 — 五源 UNION 后的归一化行。
 *
 * <p>source 取值：ACCOUNT（账户变更）/ REALNAME（实名变更审批）/
 * MEMBERSHIP（成员关系）/ PLATFORM（三方平台）/ CONSOLE（框架级 @Auditable，
 * hash 链防篡改）。Jackson 全局 SNAKE_CASE 序列化。
 */
public record AuditLogDto(
        String source,
        String action,
        String targetId,
        String actorId,
        String summary,
        String traceId,
        OffsetDateTime createdAt
) {
    public static final String[] SOURCES =
            {"ACCOUNT", "REALNAME", "MEMBERSHIP", "PLATFORM", "CONSOLE"};
}

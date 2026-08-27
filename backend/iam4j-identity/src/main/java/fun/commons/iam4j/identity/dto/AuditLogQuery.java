package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * 统一审计查询参数（GET /v1/audit/logs，@ModelAttribute camelCase 绑定）。
 * 全部可空 — 为 null 时该维度不过滤。
 */
public record AuditLogQuery(
        /** 数据来源：ACCOUNT / REALNAME / MEMBERSHIP / PLATFORM / CONSOLE */
        String source,
        /** 动作关键字（ILIKE 模糊，如 FREEZE / ROLE / upgrade） */
        String action,
        /** 操作人 ID（operator/actor） */
        Long actor,
        /** 起止时间（ISO-8601，含边界） */
        @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE_TIME)
        java.time.OffsetDateTime from,
        @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE_TIME)
        java.time.OffsetDateTime to,
        @Min(1) Integer page,
        @Min(1) @Max(200) Integer size
) {}

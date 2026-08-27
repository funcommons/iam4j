package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

/**
 * PLAT-007 响应 — 平台变更审计。
 * <p>beforeValue / afterValue 是行快照（{@code platform_ext} 已被替换为摘要）。
 */
public record PlatformAuditLogDto(
        @JsonProperty("log_id") String logId,
        @JsonProperty("platform_id") String platformId,
        String action,
        @JsonProperty("before_value") Map<String, Object> beforeValue,
        @JsonProperty("after_value") Map<String, Object> afterValue,
        @JsonProperty("operator_id") String operatorId,
        @JsonProperty("operator_ip") String operatorIp,
        @JsonProperty("created_at") Long createdAt
) {}

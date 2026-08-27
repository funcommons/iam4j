package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

/** MEMB-015 审计日志响应 */
public record MembershipAuditLogDto(
        @JsonProperty("log_id") String logId,
        @JsonProperty("membership_id") String membershipId,
        @JsonProperty("account_id") String accountId,
        @JsonProperty("user_id") String userId,
        String action,
        @JsonProperty("before_value") Map<String, Object> beforeValue,
        @JsonProperty("after_value") Map<String, Object> afterValue,
        @JsonProperty("operator_id") String operatorId,
        String reason,
        @JsonProperty("created_at") Long createdAt
) {}

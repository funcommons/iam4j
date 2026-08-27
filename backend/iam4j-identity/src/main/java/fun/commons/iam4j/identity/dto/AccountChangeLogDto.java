package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

/** ACCT-006 响应 */
public record AccountChangeLogDto(
        @JsonProperty("log_id") String logId,
        @JsonProperty("account_id") String accountId,
        @JsonProperty("change_type") String changeType,
        @JsonProperty("before_value") Map<String, Object> beforeValue,
        @JsonProperty("after_value") Map<String, Object> afterValue,
        @JsonProperty("operator_id") String operatorId,
        String reason,
        @JsonProperty("created_at") Long createdAt
) {}

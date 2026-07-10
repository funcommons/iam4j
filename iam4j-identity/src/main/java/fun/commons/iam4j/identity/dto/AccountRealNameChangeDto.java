package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

/**
 * REAL-008/009 响应。
 */
public record AccountRealNameChangeDto(
        @JsonProperty("change_id") String changeId,
        @JsonProperty("account_id") String accountId,
        @JsonProperty("change_type") String changeType,
        @JsonProperty("before_value") Map<String, Object> beforeValue,
        @JsonProperty("after_value") Map<String, Object> afterValue,
        @JsonProperty("operator_id") String operatorId,
        @JsonProperty("approver_id") String approverId,
        @JsonProperty("approval_status") String approvalStatus,
        @JsonProperty("approval_at") Long approvalAt,
        String reason,
        @JsonProperty("attachments") List<Map<String, Object>> attachments,
        @JsonProperty("created_at") Long createdAt
) {}

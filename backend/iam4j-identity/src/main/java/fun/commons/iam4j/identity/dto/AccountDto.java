package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * ACCT-002 业务响应 — 账户基础视图。
 */
public record AccountDto(
        @JsonProperty("account_id") String accountId,
        String name,
        String type,
        String status,
        @JsonProperty("created_at") Long createdAt,
        @JsonProperty("updated_at") Long updatedAt
) {}

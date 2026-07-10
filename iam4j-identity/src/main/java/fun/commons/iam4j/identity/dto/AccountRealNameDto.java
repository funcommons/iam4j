package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * REAL-005 响应 / 通用 DTO。
 * <p>{@code creditNo} 不暴露（明文）；{@code hasCreditNo} 仅标识是否已加密存储。
 */
public record AccountRealNameDto(
        @JsonProperty("account_id") String accountId,
        Integer version,
        @JsonProperty("legal_person_user_id") String legalPersonUserId,
        @JsonProperty("has_credit_no") Boolean hasCreditNo,
        @JsonProperty("full_name") String fullName,
        @JsonProperty("business_scope") String businessScope,
        @JsonProperty("verified_at") Long verifiedAt,
        @JsonProperty("is_current") Boolean isCurrent
) {}

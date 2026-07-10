package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * REAL-002 个人实名详情（明文 — 含敏感字段）。
 * <p>由 @Sensitive(NAME/ID_CARD) 在序列化时自动脱敏。
 */
public record UserRealNameDetailDto(
        @JsonProperty("user_id") String userId,
        @fun.commons.framework4j.sensitive.annotation.Sensitive(fun.commons.framework4j.sensitive.annotation.SensitiveRule.NAME)
        @JsonProperty("real_name") String realName,
        @JsonProperty("id_type") String idType,
        @JsonProperty("verified_at") Long verifiedAt
) {}

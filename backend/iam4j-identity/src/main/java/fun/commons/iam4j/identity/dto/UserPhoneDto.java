package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import fun.commons.framework4j.sensitive.annotation.Sensitive;
import fun.commons.framework4j.sensitive.annotation.SensitiveRule;

/**
 * {@code phoneMasked} 在 service 层是明文手机号，通过 {@link Sensitive @Sensitive(PHONE)}
 * 在 Jackson 序列化时脱敏为 {@code 138****5678}。
 */
public record UserPhoneDto(
        @JsonProperty("phone_id") String phoneId,
        @JsonProperty("user_id") String userId,
        @Sensitive(SensitiveRule.PHONE) @JsonProperty("phone_masked") String phoneMasked,
        @JsonProperty("is_primary") Boolean isPrimary,
        @JsonProperty("created_at") Long createdAt
) {}
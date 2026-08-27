package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import fun.commons.framework4j.sensitive.annotation.Sensitive;
import fun.commons.framework4j.sensitive.annotation.SensitiveRule;

import java.util.Map;

/**
 * 用户视图 DTO — 17 个用户域 API 的核心返回结构。
 * <p>
 * {@code phoneMasked} 字段值在 service 层是明文手机号（如 {@code 13812345678}），
 * 通过 {@link Sensitive @Sensitive(PHONE)} 在 Jackson 序列化时自动脱敏为 {@code 138****5678}。
 */
public record UserDto(
        @JsonProperty("user_id") String userId,
        String nickname,
        @JsonProperty("avatar_url") String avatarUrl,
        String status,
        @JsonProperty("default_account_id") String defaultAccountId,
        @Sensitive(SensitiveRule.PHONE) @JsonProperty("phone_masked") String phoneMasked,
        @Sensitive(SensitiveRule.EMAIL) String email,
        @JsonProperty("real_name_verified") Boolean realNameVerified,
        Map<String, Object> attributes,
        @JsonProperty("created_at") Long createdAt,
        @JsonProperty("updated_at") Long updatedAt
) {}
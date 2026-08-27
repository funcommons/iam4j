package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * PLAT-001/002 业务响应 — 活跃三方平台字典。
 * <p>不含 {@code platform_ext} 明文（OAuth 配置），下迭代如需可走单独的鉴权后端点。
 */
public record PlatformDto(
        @JsonProperty("platform_id") String platformId,
        @JsonProperty("platform_type") String platformType,
        @JsonProperty("platform_name") String platformName,
        @JsonProperty("icon_url") String iconUrl,
        @JsonProperty("bind_count_limit") Integer bindCountLimit,
        @JsonProperty("sort_order") Integer sortOrder,
        @JsonProperty("is_active") Boolean isActive,
        @JsonProperty("created_at") Long createdAt,
        @JsonProperty("updated_at") Long updatedAt
) {}

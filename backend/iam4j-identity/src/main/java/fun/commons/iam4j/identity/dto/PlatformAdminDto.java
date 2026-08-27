package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * PLAT-003/004/005/006 管理响应 — 含 audit 字段 + platform_ext 摘要。
 * <p>{@code hasPlatformExt} + {@code platformExtSize} 取代明文返回，防 OAuth 配置泄漏。
 */
public record PlatformAdminDto(
        @JsonProperty("platform_id") String platformId,
        @JsonProperty("platform_type") String platformType,
        @JsonProperty("platform_name") String platformName,
        @JsonProperty("icon_url") String iconUrl,
        @JsonProperty("bind_count_limit") Integer bindCountLimit,
        @JsonProperty("sort_order") Integer sortOrder,
        @JsonProperty("is_active") Boolean isActive,
        @JsonProperty("has_platform_ext") Boolean hasPlatformExt,
        @JsonProperty("platform_ext_size") Integer platformExtSize,
        String remark,
        @JsonProperty("created_by") String createdBy,
        @JsonProperty("updated_by") String updatedBy,
        @JsonProperty("created_at") Long createdAt,
        @JsonProperty("updated_at") Long updatedAt
) {}

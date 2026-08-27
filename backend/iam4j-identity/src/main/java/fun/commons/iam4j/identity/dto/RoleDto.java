package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** MEMB-001/002/003/004 角色响应 */
public record RoleDto(
        @JsonProperty("role_id") String roleId,
        @JsonProperty("account_id") String accountId,
        String name,
        @JsonProperty("display_name") String displayName,
        @JsonProperty("is_system") Boolean isSystem,
        @JsonProperty("sort_order") Integer sortOrder,
        @JsonProperty("member_count") Integer memberCount,
        @JsonProperty("created_at") Long createdAt
) {}

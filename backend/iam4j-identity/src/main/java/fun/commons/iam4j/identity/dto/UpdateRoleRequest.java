package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/** MEMB-003 更新角色 */
public record UpdateRoleRequest(
        @Size(max = 50) String displayName,
        @Min(0) Integer sortOrder
) {}

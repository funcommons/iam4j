package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** MEMB-002 创建角色 */
public record CreateRoleRequest(
        @NotBlank @Size(max = 50) String name,
        @Size(max = 50) String displayName,
        @Min(0) Integer sortOrder
) {}

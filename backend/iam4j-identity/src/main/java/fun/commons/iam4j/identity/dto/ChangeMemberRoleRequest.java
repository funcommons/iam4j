package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;

/** MEMB-011 改角色 */
public record ChangeMemberRoleRequest(
        @NotNull @JsonProperty("role_id") Long roleId
) {}

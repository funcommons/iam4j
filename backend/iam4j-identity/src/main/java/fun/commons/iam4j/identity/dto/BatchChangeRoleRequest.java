package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** MEMB-020 批量改角色 */
public record BatchChangeRoleRequest(
        @NotEmpty @Size(max = 100) @JsonProperty("user_ids") List<Long> userIds,
        @NotNull @JsonProperty("role_id") Long roleId
) {}

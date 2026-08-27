package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** MEMB-005 邀请成员 body */
public record InviteMemberRequest(
        @NotNull @JsonProperty("user_id") Long userId,
        @NotNull @JsonProperty("role_id") Long roleId,
        @Size(max = 255) String remark
) {}

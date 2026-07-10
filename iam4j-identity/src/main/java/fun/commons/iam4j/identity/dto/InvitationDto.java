package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** MEMB-005/006 邀请 */
public record InvitationDto(
        @JsonProperty("invitation_id") String invitationId,
        @JsonProperty("account_id") String accountId,
        @JsonProperty("user_id") String userId,
        @JsonProperty("nickname") String nickname,
        @JsonProperty("avatar_url") String avatarUrl,
        @JsonProperty("role_id") String roleId,
        @JsonProperty("role_name") String roleName,
        @JsonProperty("invited_by") String invitedBy,
        String remark,
        String status,
        @JsonProperty("created_at") Long createdAt
) {}

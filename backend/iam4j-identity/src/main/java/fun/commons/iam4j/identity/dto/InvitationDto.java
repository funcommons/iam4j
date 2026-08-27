package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import fun.commons.framework4j.sensitive.annotation.Sensitive;
import fun.commons.framework4j.sensitive.annotation.SensitiveRule;

/** MEMB-005/006 邀请 — {@code nickname} 按 NAME 脱敏 */
public record InvitationDto(
        @JsonProperty("invitation_id") String invitationId,
        @JsonProperty("account_id") String accountId,
        @JsonProperty("user_id") String userId,
        @Sensitive(SensitiveRule.NAME) @JsonProperty("nickname") String nickname,
        @JsonProperty("avatar_url") String avatarUrl,
        @JsonProperty("role_id") String roleId,
        @JsonProperty("role_name") String roleName,
        @JsonProperty("invited_by") String invitedBy,
        String remark,
        String status,
        @JsonProperty("created_at") Long createdAt
) {}

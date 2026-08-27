package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import fun.commons.framework4j.sensitive.annotation.Sensitive;
import fun.commons.framework4j.sensitive.annotation.SensitiveRule;

import java.util.List;
import java.util.Map;

/** MEMB-009/010 成员详情 — {@code nickname} 按 NAME 脱敏 */
public record MembershipDto(
        @JsonProperty("membership_id") String membershipId,
        @JsonProperty("account_id") String accountId,
        @JsonProperty("user_id") String userId,
        @Sensitive(SensitiveRule.NAME) String nickname,
        @JsonProperty("avatar_url") String avatarUrl,
        @JsonProperty("role_id") String roleId,
        @JsonProperty("role_name") String roleName,
        String status,
        @JsonProperty("joined_at") Long joinedAt,
        @JsonProperty("left_at") Long leftAt,
        @JsonProperty("invited_by") String invitedBy,
        String remark,
        List<TagDto> tags
) {
    public record TagDto(Integer id, String name) {}
}

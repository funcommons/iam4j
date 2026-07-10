package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

/** MEMB-009/010 成员详情 */
public record MembershipDto(
        @JsonProperty("membership_id") String membershipId,
        @JsonProperty("account_id") String accountId,
        @JsonProperty("user_id") String userId,
        String nickname,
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

package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

/** USER-008/009/010 */
public record UserThirdPartyBindDto(
        @JsonProperty("bind_id") String bindId,
        @JsonProperty("user_id") String userId,
        Platform platform,
        @JsonProperty("third_party_uid") String thirdPartyUid,
        @JsonProperty("third_party_unionid") String thirdPartyUnionid,
        String nickname,
        @JsonProperty("avatar_url") String avatarUrl,
        Map<String, Object> extra,
        @JsonProperty("bound_at") Long boundAt
) {
    public record Platform(String type, String name, @JsonProperty("icon_url") String iconUrl) {}
}
package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

import java.util.Map;

/** USER-009 — POST /v1/users/{user_id}/third-party-binds */
public record BindThirdPartyRequest(
        @NotBlank @JsonProperty("platform_type") String platformType,
        @NotBlank @JsonProperty("third_party_uid") String thirdPartyUid,
        @JsonProperty("third_party_unionid") String thirdPartyUnionid,
        String nickname,
        @JsonProperty("avatar_url") String avatarUrl,
        Map<String, Object> extra
) {}
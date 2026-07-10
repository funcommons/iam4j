package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** USER-019 */
public record RealNameStatusDto(
        @JsonProperty("user_id") String userId,
        @JsonProperty("is_verified") Boolean isVerified,
        @JsonProperty("verified_at") Long verifiedAt,
        @JsonProperty("id_type") String idType
) {}
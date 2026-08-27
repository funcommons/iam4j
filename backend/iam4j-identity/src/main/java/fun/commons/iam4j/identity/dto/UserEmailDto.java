package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UserEmailDto(
        @JsonProperty("email_id") String emailId,
        @JsonProperty("user_id") String userId,
        String email,
        @JsonProperty("is_primary") Boolean isPrimary,
        @JsonProperty("created_at") Long createdAt
) {}
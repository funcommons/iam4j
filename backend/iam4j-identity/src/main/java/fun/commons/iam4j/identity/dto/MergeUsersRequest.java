package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** USER-018 — POST /v1/users/merge */
public record MergeUsersRequest(
        @NotBlank @JsonProperty("source_user_id") String sourceUserId,
        @NotBlank @JsonProperty("target_user_id") String targetUserId,
        @Pattern(regexp = "^(SKIP|OVERWRITE)$") String conflictStrategy,
        String reason
) {}
package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

/** USER-016 — PUT /v1/users/{user_id}/default-account */
public record SetDefaultAccountRequest(
        @NotBlank @JsonProperty("account_id") String accountId
) {}
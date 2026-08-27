package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** USER-014 */
public record UserAccountDto(
        @JsonProperty("account_id") String accountId,
        String type,
        String name,
        String status,
        @JsonProperty("default_account") Boolean defaultAccount,
        @JsonProperty("joined_at") Long joinedAt,
        @JsonProperty("role_name") String roleName
) {}
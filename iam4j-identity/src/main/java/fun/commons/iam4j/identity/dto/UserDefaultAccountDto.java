package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** USER-015/016 */
public record UserDefaultAccountDto(
        @JsonProperty("user_id") String userId,
        @JsonProperty("default_account_id") String defaultAccountId,
        String type,
        String name,
        String status
) {}
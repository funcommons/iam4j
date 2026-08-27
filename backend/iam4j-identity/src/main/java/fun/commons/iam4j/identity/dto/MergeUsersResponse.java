package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

/** USER-018 响应 */
public record MergeUsersResponse(
        @JsonProperty("target_user_id") String targetUserId,
        @JsonProperty("source_user_id") String sourceUserId,
        @JsonProperty("merged_items") MergedItems mergedItems,
        @JsonProperty("skipped_conflicts") List<Map<String, Object>> skippedConflicts,
        @JsonProperty("source_status") String sourceStatus,
        @JsonProperty("merged_at") Long mergedAt
) {
    public record MergedItems(
            Integer phones,
            Integer emails,
            @JsonProperty("third_party_binds") Integer thirdPartyBinds,
            Integer memberships
    ) {}
}
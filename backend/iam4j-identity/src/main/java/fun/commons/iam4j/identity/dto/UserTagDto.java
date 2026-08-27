package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** USER-011 */
public record UserTagDto(
        @JsonProperty("tag_id") Integer tagId,
        @JsonProperty("user_id") String userId,
        String category,
        @JsonProperty("tag_value") String tagValue,
        String label,
        @JsonProperty("sort_order") Integer sortOrder
) {}
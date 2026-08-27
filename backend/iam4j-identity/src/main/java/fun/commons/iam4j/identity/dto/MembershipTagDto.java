package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** MEMB-016 成员标签 */
public record MembershipTagDto(
        @JsonProperty("tag_id") Integer tagId,
        String category,
        @JsonProperty("tag_value") String tagValue,
        String label,
        @JsonProperty("sort_order") Integer sortOrder
) {}

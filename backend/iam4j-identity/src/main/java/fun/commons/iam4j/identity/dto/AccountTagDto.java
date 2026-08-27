package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** ACCT-011/012 标签响应 */
public record AccountTagDto(
        @JsonProperty("tag_id") Integer tagId,
        String category,
        @JsonProperty("tag_value") String tagValue,
        String label,
        @JsonProperty("sort_order") Integer sortOrder
) {}

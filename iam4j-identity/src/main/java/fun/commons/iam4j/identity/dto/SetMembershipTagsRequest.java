package fun.commons.iam4j.identity.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/** MEMB-017 全量替换成员标签 */
public record SetMembershipTagsRequest(
        List<Integer> tagIds,
        @Valid List<TagItem> tags
) {
    public record TagItem(
            @NotBlank @Size(max = 50) String category,
            @NotBlank @Size(max = 100) String tagValue,
            @Size(max = 100) String label,
            Integer sortOrder
    ) {}
}

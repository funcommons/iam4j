package fun.commons.iam4j.identity.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * ACCT-012 全量替换标签。
 * <p>支持两种模式（至少一个非空，service 层校验）：
 * <ul>
 *   <li>传 {@code tagIds} — 用现有 dict 里的标签</li>
 *   <li>传 {@code tags} — on-the-fly upsert 字典</li>
 * </ul>
 */
public record SetAccountTagsRequest(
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

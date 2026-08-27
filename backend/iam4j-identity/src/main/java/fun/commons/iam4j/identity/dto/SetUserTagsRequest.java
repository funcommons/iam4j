package fun.commons.iam4j.identity.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/** USER-012 — PUT /v1/users/{user_id}/tags */
public record SetUserTagsRequest(
        @NotEmpty(message = "tags 不能为空")
        @Valid
        List<Item> tags
) {
    public record Item(
            @NotBlank String category,
            @NotBlank String value
    ) {}
}
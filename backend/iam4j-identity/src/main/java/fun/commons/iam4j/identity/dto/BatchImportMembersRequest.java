package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** MEMB-018 批量导入成员 */
public record BatchImportMembersRequest(
        @NotEmpty @Size(max = 100) @Valid List<@Valid Item> members
) {
    public record Item(
            @NotBlank @JsonProperty("phone") String phone,
            @JsonProperty("role_id") Long roleId,
            @JsonProperty("role_name") String roleName,
            String remark
    ) {}
}

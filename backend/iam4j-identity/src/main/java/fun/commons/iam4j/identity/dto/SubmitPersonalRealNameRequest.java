package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** REAL-001 提交个人实名 body */
public record SubmitPersonalRealNameRequest(
        @NotBlank @Size(max = 100) @JsonProperty("real_name") String realName,
        @NotBlank @Pattern(regexp = "^(ID_CARD|PASSPORT)$") @JsonProperty("id_type") String idType,
        @NotBlank @Size(min = 9, max = 30) @JsonProperty("id_no") String idNo
) {}

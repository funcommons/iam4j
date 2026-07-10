package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

/**
 * REAL-007 申请变更 body。
 * <p>change_type ∈ {LEGAL_PERSON, FULL_NAME, CREDIT_NO, BUSINESS_SCOPE}。
 * <p>after_value 字段含义按 change_type 动态：
 * <ul>
 *   <li>LEGAL_PERSON：{ legal_person_user_id: Long }</li>
 *   <li>FULL_NAME：{ full_name: String }</li>
 *   <li>CREDIT_NO：{ credit_no: String }</li>
 *   <li>BUSINESS_SCOPE：{ business_scope: String }</li>
 * </ul>
 */
public record ApplyChangeRequest(
        @NotBlank
        @Pattern(regexp = "^(LEGAL_PERSON|FULL_NAME|CREDIT_NO|BUSINESS_SCOPE)$",
                 message = "change_type 必须是 LEGAL_PERSON/FULL_NAME/CREDIT_NO/BUSINESS_SCOPE")
        @JsonProperty("change_type") String changeType,

        @NotNull @JsonProperty("after_value") Map<String, Object> afterValue,

        @Size(max = 255) String reason,

        @JsonProperty("attachments") List<Map<String, Object>> attachments
) {}

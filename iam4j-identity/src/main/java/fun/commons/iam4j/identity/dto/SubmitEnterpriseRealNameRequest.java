package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * REAL-004 提交企业实名。
 * <p>credit_no AES-256-GCM 加密存 BYTEA（service 层加密）。
 */
public record SubmitEnterpriseRealNameRequest(
        @NotNull @JsonProperty("legal_person_user_id") Long legalPersonUserId,
        @NotBlank @Size(min = 9, max = 30, message = "creditNo 长度需在 9-30") @JsonProperty("credit_no") String creditNo,
        @NotBlank @Size(max = 100) @JsonProperty("full_name") String fullName,
        @Size(max = 500) @JsonProperty("business_scope") String businessScope
) {}

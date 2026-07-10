package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** MEMB-012 暂停/恢复 */
public record ChangeMemberStatusRequest(
        @NotBlank @Pattern(regexp = "^(SUSPENDED|ACTIVE)$") String status,
        @Size(max = 255) String reason
) {}

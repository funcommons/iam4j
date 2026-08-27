package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** ACCT-005 改状态 */
public record ChangeAccountStatusRequest(
        @NotBlank
        @Pattern(regexp = "^(ACTIVE|FROZEN|CANCELLED)$",
                 message = "status 必须是 ACTIVE / FROZEN / CANCELLED")
        String status,

        @Size(max = 255) String reason
) {}

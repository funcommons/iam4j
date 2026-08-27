package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** PLAT-006 上下架 body */
public record ChangePlatformStatusRequest(
        @NotBlank
        @Pattern(regexp = "^(ACTIVATE|DEACTIVATE)$",
                 message = "action 必须是 ACTIVATE 或 DEACTIVATE")
        String action,

        @Size(max = 255) String reason
) {}

package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** USER-017 — PATCH /v1/users/{user_id}/status */
public record ChangeUserStatusRequest(
        @NotBlank
        @Pattern(regexp = "^(FREEZE|UNFREEZE|CANCEL)$", message = "action 必须是 FREEZE/UNFREEZE/CANCEL")
        String action,

        String reason
) {}
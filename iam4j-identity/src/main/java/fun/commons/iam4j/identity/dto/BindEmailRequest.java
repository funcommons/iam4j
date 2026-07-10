package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** USER-006 — POST /v1/users/{user_id}/emails */
public record BindEmailRequest(
        @NotBlank(message = "邮箱不能为空")
        @Email(message = "邮箱格式不正确")
        String email,

        Boolean isPrimary
) {}
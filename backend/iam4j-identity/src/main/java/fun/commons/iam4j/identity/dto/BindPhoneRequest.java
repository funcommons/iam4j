package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** USER-004 — POST /v1/users/{user_id}/phones */
public record BindPhoneRequest(
        @NotBlank(message = "手机号不能为空")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
        String phone,

        Boolean isPrimary
) {}
package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Map;

public record CreateUserRequest(
        @NotBlank(message = "昵称不能为空")
        @Size(min = 1, max = 30, message = "昵称长度需在1-30字符之间")
        String nickname,

        @NotBlank(message = "手机号不能为空")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
        String phone,

        @JsonProperty("avatar_url")
        @Size(max = 255, message = "头像URL不能超过255字符")
        String avatarUrl,

        Map<String, Object> attributes
) {}
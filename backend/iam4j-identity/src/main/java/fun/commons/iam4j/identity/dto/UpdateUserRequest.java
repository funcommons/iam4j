package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Size;

import java.util.Map;

/** USER-003 — PATCH /v1/users/{user_id} */
public record UpdateUserRequest(
        @Size(min = 1, max = 30, message = "昵称长度需在1-30字符之间")
        String nickname,

        @JsonProperty("avatar_url")
        @Size(max = 255)
        String avatarUrl,

        Map<String, Object> attributes
) {}
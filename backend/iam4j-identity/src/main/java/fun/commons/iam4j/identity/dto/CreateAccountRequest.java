package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Map;

/**
 * ACCT-001 创建账户。
 * <p>PERSONAL 类型由 USER-001 自动创建（避免与 user_id 1:1 冲突），ACCT-001 仅接受 ENTERPRISE。
 */
public record CreateAccountRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank
        @Pattern(regexp = "^(ENTERPRISE)$",
                 message = "ACCT-001 仅接受 ENTERPRISE 类型（PERSONAL 由 USER-001 自动创建）")
        String type,
        Map<String, Object> attributes
) {}

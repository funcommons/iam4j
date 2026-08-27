package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 平台接入凭证 DTO（P1-3）。
 *
 * <p>{@code secret} 只在签发/轮换响应中出现一次，列表查询恒为 null。
 * scopes 约定 CSV：read / user:write / account:write / membership:write；
 * callback_domains 为逗号分隔域名白名单（embed-token Origin / OAuth 回调校验数据源）。
 */
public record PlatformCredentialDto(
        Long id,
        Long platformId,
        String accessKey,
        /** 仅签发/轮换响应返回一次 */
        String secret,
        String scopes,
        String callbackDomains,
        String status,
        Long rotatedFromId,
        String lastRotatedAt,
        String createdAt
) {

    public record IssueRequest(
            @NotBlank
            @Pattern(regexp = "^[a-z:,_]{1,200}$", message = "scopes 仅允许小写字母/冒号/逗号/下划线")
            String scopes,
            @Size(max = 500, message = "callback_domains 超长")
            String callbackDomains
    ) {}
}

package fun.commons.iam4j.identity.controller;

import fun.commons.framework4j.accesstoken.config.AccessTokenProperties;
import fun.commons.framework4j.accesstoken.core.AccessTokenGenerator;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.iam4j.identity.dto.ErrorCode;
import fun.commons.iam4j.identity.exception.IamBizException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 管理控制台登录（AUTH-001）。
 *
 * <p>iam4j 是 S2S 身份中台，业务用户的登录发生在各自业务系统；本端点仅服务
 * iam-admin 控制台的操作员登录：校验 operator-key 后用 framework4j
 * AccessTokenGenerator 签发带 {@code roles} claim 的 WEB token（v1.4.1 角色鉴权）。
 *
 * <ul>
 *   <li>POST /v1/auth/login — 公开端点（access-token / rate-limit 白名单）</li>
 * </ul>
 */
@Slf4j
@RestController
@RequestMapping("/v1/auth")
@ConditionalOnProperty(name = "iam4j.identity.enable-api", havingValue = "true", matchIfMissing = false)
public class IamAuthController {

    /** 操作员可申请的角色（与各 Controller @RequiresToken anyRole 对齐）。 */
    static final Set<String> ALLOWED_ROLES = Set.of("SUPER_ADMIN", "PLATFORM_ADMIN", "ACCOUNT_ADMIN");

    /** 操作员标识（写入 uid claim；0 保留为控制台操作员，不对应 iami_user 行）。 */
    static final String OPERATOR_UID = "0";

    private final ObjectProvider<AccessTokenGenerator> tokenGenerator;
    private final ObjectProvider<AccessTokenProperties> tokenProperties;
    private final String operatorKey;

    public IamAuthController(ObjectProvider<AccessTokenGenerator> tokenGenerator,
                             ObjectProvider<AccessTokenProperties> tokenProperties,
                             @org.springframework.beans.factory.annotation.Value(
                                     "${iam4j.auth.operator-key:}") String operatorKey) {
        this.tokenGenerator = tokenGenerator;
        this.tokenProperties = tokenProperties;
        this.operatorKey = operatorKey;
    }

    public record LoginRequest(@NotBlank String operatorKey, List<String> roles) {}

    /** Jackson 全局 SNAKE_CASE → access_token / expires_in / token_type / roles */
    public record LoginResponse(String accessToken, long expiresIn, String tokenType, List<String> roles) {}

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest req) {
        if (operatorKey == null || operatorKey.isBlank() || !operatorKey.equals(req.operatorKey())) {
            throw new IamBizException(10204, "操作员密钥无效");
        }
        AccessTokenGenerator generator = tokenGenerator.getIfAvailable();
        if (generator == null) {
            // embedded 模式（未启用 framework4j access-token）不支持控制台登录
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "当前部署模式未启用控制台登录");
        }

        List<String> roles = normalizeRoles(req.roles());
        var claims = new java.util.LinkedHashMap<String, Object>();
        claims.put("uid", OPERATOR_UID);
        claims.put("roles", roles);
        String token = generator.generateToken("WEB", claims);

        long expiresIn = tokenProperties.getIfAvailable() != null
                ? webExpireSeconds(tokenProperties.getObject()) : 7200;
        log.info("[auth] 控制台操作员登录成功，roles={}", roles);
        return ApiResponse.success(new LoginResponse(token, expiresIn, "Bearer", roles));
    }

    /** 申请角色须在白名单内且去重；缺省给 PLATFORM_ADMIN。 */
    private List<String> normalizeRoles(List<String> requested) {
        Set<String> out = new LinkedHashSet<>();
        if (requested != null) {
            for (String r : requested) {
                if (!ALLOWED_ROLES.contains(r)) {
                    throw new IamBizException(ErrorCode.FORMAT_INVALID, "role");
                }
                out.add(r);
            }
        }
        if (out.isEmpty()) {
            out.add("PLATFORM_ADMIN");
        }
        return new ArrayList<>(out);
    }

    private long webExpireSeconds(AccessTokenProperties props) {
        var policy = props.getPolicies() != null ? props.getPolicies().get("WEB") : null;
        return policy != null && policy.getExpireTime() != null ? policy.getExpireTime() : 7200;
    }
}

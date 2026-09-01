package fun.commons.iam4j.identity.controller;

import fun.commons.framework4j.accesstoken.config.AccessTokenProperties;
import fun.commons.framework4j.accesstoken.core.RefreshTokenService;
import fun.commons.framework4j.accesstoken.core.AccessTokenGenerator;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.iam4j.identity.dto.ErrorCode;
import fun.commons.iam4j.identity.exception.IamBizException;
import fun.commons.iam4j.identity.service.IamOperatorService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理控制台登录（AUTH-001）。
 *
 * <p>iam4j 是 S2S 身份中台，业务用户的登录发生在各自业务系统；本端点仅服务
 * iam-admin 控制台的操作员登录：校验 iami_operator 凭证后用 framework4j
 * AccessTokenGenerator 签发 WEB token（uid claim = 真实 operator.id，审计归因）。
 *
 * <p>P0 安全改造：旧版"单共享 operator-key + 客户端自报 roles（uid 恒为 0）"
 * 升级为 per-operator 凭证 + 服务端固定角色集。请求体即使携带旧版 {@code roles}
 * 字段也会被 Jackson 忽略——角色只来自凭证记录。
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

    private final ObjectProvider<AccessTokenGenerator> tokenGenerator;
    private final ObjectProvider<AccessTokenProperties> tokenProperties;
    private final ObjectProvider<IamOperatorService> operatorService;
    private final ObjectProvider<RefreshTokenService> refreshTokenService;

    public IamAuthController(ObjectProvider<AccessTokenGenerator> tokenGenerator,
                             ObjectProvider<AccessTokenProperties> tokenProperties,
                             ObjectProvider<IamOperatorService> operatorService,
                             ObjectProvider<RefreshTokenService> refreshTokenService) {
        this.tokenGenerator = tokenGenerator;
        this.tokenProperties = tokenProperties;
        this.operatorService = operatorService;
        this.refreshTokenService = refreshTokenService;
    }

    public record LoginRequest(@NotBlank String operatorKey) {}

    public record RefreshRequest(@NotBlank String refreshToken) {}

    /** Jackson 全局 SNAKE_CASE → access_token / refresh_token / expires_in / token_type / roles / operator_name */
    public record LoginResponse(String accessToken, String refreshToken, long expiresIn, String tokenType,
                                List<String> roles, String operatorName) {}

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest req) {
        AccessTokenGenerator generator = tokenGenerator.getIfAvailable();
        IamOperatorService operators = operatorService.getIfAvailable();
        if (generator == null || operators == null) {
            // embedded 模式（未启用 framework4j access-token / 未执行 V7 迁移）不支持控制台登录
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "当前部署模式未启用控制台登录");
        }

        IamOperatorService.AuthenticatedOperator op = operators.authenticate(req.operatorKey());
        var claims = new java.util.LinkedHashMap<String, Object>();
        claims.put("uid", op.id());
        claims.put("roles", op.roles());
        // RefreshTokenService.extractTokenType 读 type claim 定位策略（缺省 DEFAULT 会 10200）
        claims.put("type", "WEB");  // RequiresToken("WEB") 校验 token type
        // jti 参与会话 key → 多端/多操作员会话并存（单会话互相顶号曾是集成测试 403 根因）
        claims.put("jti", java.util.UUID.randomUUID().toString());

        // R3：优先 TokenPair（access + refresh 轮换，框架 RefreshTokenService 单会话语义）；
        // bean 缺失（旧部署）时退化为单 access token
        String accessToken;
        String refreshToken = null;
        long expiresIn;
        if (refreshTokenService.getIfAvailable() != null) {
            var pair = refreshTokenService.getObject().generateTokenPair(claims);
            accessToken = pair.accessToken();
            refreshToken = pair.refreshToken();
            expiresIn = 1800;
        } else {
            accessToken = generator.generateToken("WEB", claims);
            expiresIn = tokenProperties.getIfAvailable() != null
                    ? webExpireSeconds(tokenProperties.getObject()) : 7200;
        }
        log.info("[auth] 控制台操作员登录成功 uid={} name={} roles={}", op.id(), op.name(), op.roles());
        return ApiResponse.success(new LoginResponse(accessToken, refreshToken, expiresIn, "Bearer",
                op.roles(), op.name()));
    }

    /** R3：刷新 access token（轮换 refresh token；失败由信封错误码透出） */
    @PostMapping("/refresh")
    public ApiResponse<LoginResponse> refresh(@Valid @RequestBody RefreshRequest req) {
        RefreshTokenService service = refreshTokenService.getIfAvailable();
        if (service == null || tokenGenerator.getIfAvailable() == null) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "当前部署模式未启用 refresh");
        }
        var pair = service.refreshAccessToken(req.refreshToken());
        long expiresIn = tokenProperties.getIfAvailable() != null
                ? webExpireSeconds(tokenProperties.getObject()) : 7200;
        return ApiResponse.success(new LoginResponse(pair.accessToken(), pair.refreshToken(),
                expiresIn, "Bearer", null, null));
    }

    /** REFRESH 策略 TTL（默认 7 天） */
    private long refreshTtlSeconds(AccessTokenProperties props) {
        var policy = props.getPolicies() != null ? props.getPolicies().get("refresh") : null;
        return policy != null && policy.getExpireTime() != null ? policy.getExpireTime() : 604800;
    }

    private long webExpireSeconds(AccessTokenProperties props) {
        var policy = props.getPolicies() != null ? props.getPolicies().get("WEB") : null;
        return policy != null && policy.getExpireTime() != null ? policy.getExpireTime() : 7200;
    }
}

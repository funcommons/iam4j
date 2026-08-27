package fun.commons.iam4j.identity.controller;

import fun.commons.framework4j.accesstoken.config.AccessTokenProperties;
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

    public IamAuthController(ObjectProvider<AccessTokenGenerator> tokenGenerator,
                             ObjectProvider<AccessTokenProperties> tokenProperties,
                             ObjectProvider<IamOperatorService> operatorService) {
        this.tokenGenerator = tokenGenerator;
        this.tokenProperties = tokenProperties;
        this.operatorService = operatorService;
    }

    public record LoginRequest(@NotBlank String operatorKey) {}

    /** Jackson 全局 SNAKE_CASE → access_token / expires_in / token_type / roles / operator_name */
    public record LoginResponse(String accessToken, long expiresIn, String tokenType,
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
        String token = generator.generateToken("WEB", claims);

        long expiresIn = tokenProperties.getIfAvailable() != null
                ? webExpireSeconds(tokenProperties.getObject()) : 7200;
        log.info("[auth] 控制台操作员登录成功 uid={} name={} roles={}", op.id(), op.name(), op.roles());
        return ApiResponse.success(new LoginResponse(token, expiresIn, "Bearer", op.roles(), op.name()));
    }

    private long webExpireSeconds(AccessTokenProperties props) {
        var policy = props.getPolicies() != null ? props.getPolicies().get("WEB") : null;
        return policy != null && policy.getExpireTime() != null ? policy.getExpireTime() : 7200;
    }
}

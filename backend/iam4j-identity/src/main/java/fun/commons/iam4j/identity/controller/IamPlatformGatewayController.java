package fun.commons.iam4j.identity.controller;

import fun.commons.framework4j.signature.annotation.RequiresSignature;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.iam4j.identity.dto.UserResolveDto;
import fun.commons.iam4j.identity.service.IamUserService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台网关（R2）— 三方平台以 X-Access-Key + HMAC 签名调用的 S2S 面。
 *
 * <p>与控制台/应用层复用同一领域服务，但鉴权走 fwk4j-signature 入站验签
 * （SecretProvider = 平台凭证表），与 WEB token 体系互不干扰——这就是
 * P1-3 凭证"运行时强校验"的落地。端点故意用独立 /v1/platform/** 前缀：
 * 签名拦截器按路径注册，绝不影响控制台同语义端点。
 *
 * <ul>
 *   <li>GET /v1/platform/resolve?phone= — 手机号解析用户（同 USER-020 语义）</li>
 * </ul>
 */
@RestController
@RequestMapping("/v1/platform")
@ConditionalOnProperty(name = "iam4j.identity.enable-api", havingValue = "true", matchIfMissing = false)
public class IamPlatformGatewayController {

    private final IamUserService userService;

    public IamPlatformGatewayController(IamUserService userService) {
        this.userService = userService;
    }

    @RequiresSignature
    @GetMapping("/resolve")
    public ApiResponse<UserResolveDto> resolveByPhone(@RequestParam String phone) {
        return ApiResponse.success(userService.resolveByPhone(phone).orElse(null));
    }
}

package fun.commons.iam4j.identity.controller;

import fun.commons.framework4j.accesstoken.annotation.RequiresToken;
import fun.commons.framework4j.audit.annotation.Auditable;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.iam4j.identity.context.OperatorContext;
import fun.commons.iam4j.identity.dto.PlatformCredentialDto;
import fun.commons.iam4j.identity.service.IamPlatformCredentialService;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 平台接入凭证（P1-3）— 签发 / 轮换 / 吊销 / 列表，仅管理端角色。
 *
 * <p>安全约定：明文 secret 仅在签发与轮换响应中返回一次，前端展示后不可再取；
 * 轮换与吊销写入框架级 hash 链审计（{@code @Auditable}），操作人归因 uid claim。
 *
 * <ul>
 *   <li>GET  /v1/admin/third-party-platforms/{platformId}/credentials — 列表（无 secret）</li>
 *   <li>POST /v1/admin/third-party-platforms/{platformId}/credentials — 签发（已有 ACTIVE 抛 10402）</li>
 *   <li>POST /v1/admin/third-party-platforms/credentials/{credentialId}/rotate — 轮换</li>
 *   <li>POST /v1/admin/third-party-platforms/credentials/{credentialId}/revoke — 吊销</li>
 * </ul>
 */
@RestController
@RequestMapping("/v1/admin/third-party-platforms")
@ConditionalOnProperty(name = "iam4j.identity.enable-api", havingValue = "true", matchIfMissing = false)
public class IamPlatformCredentialController {

    private final IamPlatformCredentialService credentialService;

    public IamPlatformCredentialController(IamPlatformCredentialService credentialService) {
        this.credentialService = credentialService;
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "PLATFORM_ADMIN"})
    @GetMapping("/{platformId}/credentials")
    public ApiResponse<List<PlatformCredentialDto>> list(@PathVariable Long platformId) {
        return ApiResponse.success(credentialService.listByPlatform(platformId));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "PLATFORM_ADMIN"})
    @Auditable(action = "PLATFORM_CRED_ISSUE", targetType = "platform", targetIdSpel = "#platformId")
    @PostMapping("/{platformId}/credentials")
    public ApiResponse<PlatformCredentialDto> issue(@PathVariable Long platformId,
                                                    @Valid @RequestBody PlatformCredentialDto.IssueRequest req) {
        return ApiResponse.success(
                credentialService.issue(platformId, req, OperatorContext.currentUserId()));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "PLATFORM_ADMIN"})
    @Auditable(action = "PLATFORM_CRED_ROTATE", targetType = "platform_credential", targetIdSpel = "#credentialId")
    @PostMapping("/credentials/{credentialId}/rotate")
    public ApiResponse<PlatformCredentialDto> rotate(@PathVariable Long credentialId) {
        return ApiResponse.success(credentialService.rotate(credentialId, OperatorContext.currentUserId()));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "PLATFORM_ADMIN"})
    @Auditable(action = "PLATFORM_CRED_REVOKE", targetType = "platform_credential", targetIdSpel = "#credentialId")
    @PostMapping("/credentials/{credentialId}/revoke")
    public ApiResponse<PlatformCredentialDto> revoke(@PathVariable Long credentialId) {
        return ApiResponse.success(credentialService.revoke(credentialId, OperatorContext.currentUserId()));
    }
}

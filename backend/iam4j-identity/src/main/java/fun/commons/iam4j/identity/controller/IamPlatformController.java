package fun.commons.iam4j.identity.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.framework4j.accesstoken.annotation.RequiresToken;
import fun.commons.framework4j.audit.annotation.Auditable;
import fun.commons.framework4j.ratelimit.annotation.RateLimit;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.service.IamPlatformService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 三方平台字典 7 endpoint（PLAT-001~007）。
 *
 * <p>异常处理统一由 framework4j-web {@code GlobalExceptionHandler} 完成 — {@code IamBizException} → ApiResponse.fail。
 *
 * <ul>
 *   <li>PLAT-001 GET /v1/third-party-platforms</li>
 *   <li>PLAT-002 GET /v1/third-party-platforms/{platformType}</li>
 *   <li>PLAT-003 GET /v1/admin/third-party-platforms</li>
 *   <li>PLAT-004 POST /v1/admin/third-party-platforms</li>
 *   <li>PLAT-005 PATCH /v1/admin/third-party-platforms/{platformId}</li>
 *   <li>PLAT-006 PATCH /v1/admin/third-party-platforms/{platformId}/status</li>
 *   <li>PLAT-007 GET /v1/admin/third-party-platforms/audit-logs</li>
 * </ul>
 */
@Slf4j
@RestController
@RequestMapping("/v1")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "iam4j.identity.enable-api", havingValue = "true", matchIfMissing = false)
public class IamPlatformController {

    private final IamPlatformService platformService;

    // ============ 业务侧 (PLAT-001/002) ============

    @RequiresToken("WEB")
    @GetMapping("/third-party-platforms")
    public ApiResponse<List<PlatformDto>> listActive() {
        return ApiResponse.success(platformService.listActivePlatforms());
    }

    @RequiresToken("WEB")
    @GetMapping("/third-party-platforms/{platformType}")
    public ApiResponse<PlatformDto> getByType(@PathVariable String platformType) {
        return ApiResponse.success(platformService.getByType(platformType));
    }

    // ============ 管理侧 (PLAT-003~007) ============

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "PLATFORM_ADMIN"})
    @GetMapping("/admin/third-party-platforms")
    public ApiResponse<IPage<PlatformAdminDto>> adminList(@Valid @ModelAttribute PlatformListQuery q) {
        return ApiResponse.success(platformService.adminList(q));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "PLATFORM_ADMIN"})
    @Auditable(action = "PLATFORM_CREATE", targetType = "platform", targetIdSpel = "#req.platformType()")
    @RateLimit(scope = "user", limit = 20, window = "1m")
    @PostMapping("/admin/third-party-platforms")
    public ApiResponse<PlatformAdminDto> create(@Valid @RequestBody CreatePlatformRequest req) {
        return ApiResponse.success(platformService.create(req));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "PLATFORM_ADMIN"})
    @Auditable(action = "PLATFORM_UPDATE", targetType = "platform", targetIdSpel = "#platformId")
    @PatchMapping("/admin/third-party-platforms/{platformId}")
    public ApiResponse<PlatformAdminDto> update(@PathVariable String platformId,
                                                 @Valid @RequestBody UpdatePlatformRequest req) {
        return ApiResponse.success(platformService.update(platformId, req));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "PLATFORM_ADMIN"})
    @Auditable(action = "PLATFORM_STATUS", targetType = "platform", targetIdSpel = "#platformId")
    @PatchMapping("/admin/third-party-platforms/{platformId}/status")
    public ApiResponse<PlatformAdminDto> changeStatus(@PathVariable String platformId,
                                                       @Valid @RequestBody ChangePlatformStatusRequest req) {
        return ApiResponse.success(platformService.changeStatus(platformId, req));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "PLATFORM_ADMIN"})
    @GetMapping("/admin/third-party-platforms/audit-logs")
    public ApiResponse<IPage<PlatformAuditLogDto>> auditLogs(@Valid @ModelAttribute PlatformAuditLogQuery q) {
        return ApiResponse.success(platformService.listAuditLogs(q));
    }
}

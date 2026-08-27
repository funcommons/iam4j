package fun.commons.iam4j.identity.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.framework4j.ratelimit.annotation.RateLimit;
import fun.commons.framework4j.accesstoken.annotation.RequiresToken;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.service.IamRealNameService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

/**
 * 实名域 12 endpoint（REAL-001~012）。
 *
 * <ul>
 *   <li>REAL-001 POST /v1/users/{user_id}/real-name — 个人实名</li>
 *   <li>REAL-002 GET  /v1/users/{user_id}/real-name</li>
 *   <li>REAL-003 GET  /v1/users/{user_id}/real-name/logs</li>
 *   <li>REAL-004 POST /v1/accounts/{account_id}/real-name — 企业实名</li>
 *   <li>REAL-005 GET  /v1/accounts/{account_id}/real-name</li>
 *   <li>REAL-006 GET  /v1/accounts/{account_id}/real-name/logs</li>
 *   <li>REAL-007 POST /v1/accounts/{account_id}/real-name/changes — 申请变更</li>
 *   <li>REAL-008 GET  /v1/accounts/{account_id}/real-name/changes</li>
 *   <li>REAL-009 GET  /v1/accounts/{account_id}/real-name/changes/{change_id}</li>
 *   <li>REAL-010 POST /v1/accounts/{account_id}/real-name/changes/{change_id}/confirm</li>
 *   <li>REAL-011 POST /v1/accounts/{account_id}/real-name/changes/{change_id}/approve (Admin S2S)</li>
 *   <li>REAL-012 POST /v1/accounts/{account_id}/real-name/changes/{change_id}/reject (Admin S2S)</li>
 * </ul>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@ConditionalOnProperty(name = "iam4j.identity.enable-api", havingValue = "true", matchIfMissing = false)
public class IamRealNameController {

    private final IamRealNameService service;

    // ============ 个人实名 (REAL-001~003) ============

    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 5, window = "1m")
    @PostMapping("/v1/users/{userId}/real-name")
    public ApiResponse<RealNameStatusDto> submitPersonal(@PathVariable String userId,
                                                       @Valid @RequestBody SubmitPersonalRealNameRequest req) {
        return ApiResponse.success(service.submitPersonalRealName(userId, req));
    }

    @RequiresToken("WEB")
    @GetMapping("/v1/users/{userId}/real-name")
    public ApiResponse<UserRealNameDetailDto> getPersonal(@PathVariable String userId) {
        return ApiResponse.success(service.getPersonalRealName(userId));
    }

    @RequiresToken("WEB")
    @GetMapping("/v1/users/{userId}/real-name/logs")
    public ApiResponse<IPage<UserRealNameLogDto>> listPersonalLogs(@PathVariable String userId,
                                                                   @RequestParam(defaultValue = "1") int page,
                                                                   @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(service.listPersonalRealNameLogs(userId, page, size));
    }

    // ============ 企业实名 (REAL-004~006) ============

    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 5, window = "1m")
    @PostMapping("/v1/accounts/{accountId}/real-name")
    public ApiResponse<AccountRealNameDto> submitEnterprise(@PathVariable String accountId,
                                                            @Valid @RequestBody SubmitEnterpriseRealNameRequest req) {
        return ApiResponse.success(service.submitEnterpriseRealName(accountId, req));
    }

    @RequiresToken("WEB")
    @GetMapping("/v1/accounts/{accountId}/real-name")
    public ApiResponse<AccountRealNameDto> getEnterprise(@PathVariable String accountId,
                                                        @RequestParam(required = false) Integer version) {
        return ApiResponse.success(service.getEnterpriseRealName(accountId, version));
    }

    @RequiresToken("WEB")
    @GetMapping("/v1/accounts/{accountId}/real-name/logs")
    public ApiResponse<IPage<AccountRealNameLogDto>> listEnterpriseLogs(@PathVariable String accountId,
                                                                        @RequestParam(required = false) Integer version,
                                                                        @RequestParam(defaultValue = "1") int page,
                                                                        @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(service.listEnterpriseRealNameLogs(accountId, version, page, size));
    }

    // ============ 变更 (REAL-007~012) ============

    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 5, window = "1m")
    @PostMapping("/v1/accounts/{accountId}/real-name/changes")
    public ApiResponse<AccountRealNameChangeDto> applyChange(@PathVariable String accountId,
                                                             @Valid @RequestBody ApplyChangeRequest req) {
        return ApiResponse.success(service.applyChange(accountId, req));
    }

    @RequiresToken("WEB")
    @GetMapping("/v1/accounts/{accountId}/real-name/changes")
    public ApiResponse<IPage<AccountRealNameChangeDto>> listChanges(@PathVariable String accountId,
                                                                   @Valid @ModelAttribute ChangeLogQuery q) {
        return ApiResponse.success(service.listChanges(accountId, q));
    }

    @RequiresToken("WEB")
    @GetMapping("/v1/accounts/{accountId}/real-name/changes/{changeId}")
    public ApiResponse<AccountRealNameChangeDto> getChange(@PathVariable String accountId,
                                                          @PathVariable String changeId) {
        return ApiResponse.success(service.getChange(accountId, changeId));
    }

    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 10, window = "1m")
    @PostMapping("/v1/accounts/{accountId}/real-name/changes/{changeId}/confirm")
    public ApiResponse<AccountRealNameChangeDto> confirmChange(@PathVariable String accountId,
                                                                @PathVariable String changeId,
                                                                @Valid @RequestBody ConfirmChangeRequest req) {
        return ApiResponse.success(service.confirmChange(accountId, changeId, req));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "PLATFORM_ADMIN"})
    @RateLimit(scope = "user", limit = 20, window = "1m")
    @PostMapping("/v1/accounts/{accountId}/real-name/changes/{changeId}/approve")
    public ApiResponse<AccountRealNameChangeDto> approveChange(@PathVariable String accountId,
                                                               @PathVariable String changeId,
                                                               @Valid @RequestBody ApproveChangeRequest req,
                                                               @RequestHeader(value = "X-Approver-User-Id", required = false, defaultValue = "0") long approverUserId) {
        return ApiResponse.success(service.approveChange(accountId, changeId, req, approverUserId));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "PLATFORM_ADMIN"})
    @RateLimit(scope = "user", limit = 20, window = "1m")
    @PostMapping("/v1/accounts/{accountId}/real-name/changes/{changeId}/reject")
    public ApiResponse<AccountRealNameChangeDto> rejectChange(@PathVariable String accountId,
                                                             @PathVariable String changeId,
                                                             @Valid @RequestBody RejectChangeRequest req,
                                                             @RequestHeader(value = "X-Approver-User-Id", required = false, defaultValue = "0") long approverUserId) {
        return ApiResponse.success(service.rejectChange(accountId, changeId, req, approverUserId));
    }
}

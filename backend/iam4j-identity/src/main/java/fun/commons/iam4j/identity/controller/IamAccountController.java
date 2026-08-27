package fun.commons.iam4j.identity.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.framework4j.ratelimit.annotation.RateLimit;
import fun.commons.framework4j.accesstoken.annotation.RequiresToken;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.service.IamAccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 账户域 12 endpoint（ACCT-001~012）。
 * <p>异常处理统一由 framework4j-web {@code GlobalExceptionHandler} 完成。
 *
 * <ul>
 *   <li>ACCT-001 POST /v1/accounts</li>
 *   <li>ACCT-002 GET /v1/accounts/{account_id}</li>
 *   <li>ACCT-003 PATCH /v1/accounts/{account_id}</li>
 *   <li>ACCT-004 POST /v1/accounts/{account_id}/upgrade-to-enterprise</li>
 *   <li>ACCT-005 PATCH /v1/accounts/{account_id}/status</li>
 *   <li>ACCT-006 GET /v1/accounts/{account_id}/change-logs</li>
 *   <li>ACCT-007 GET /v1/accounts/{account_id}/addresses</li>
 *   <li>ACCT-008 POST /v1/accounts/{account_id}/addresses</li>
 *   <li>ACCT-009 PATCH /v1/accounts/{account_id}/addresses/{address_id}</li>
 *   <li>ACCT-010 DELETE /v1/accounts/{account_id}/addresses/{address_id}</li>
 *   <li>ACCT-011 GET /v1/accounts/{account_id}/tags</li>
 *   <li>ACCT-012 PUT /v1/accounts/{account_id}/tags</li>
 * </ul>
 */
@Slf4j
@RestController
@RequestMapping("/v1/accounts")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "iam4j.identity.enable-api", havingValue = "true", matchIfMissing = false)
public class IamAccountController {

    private final IamAccountService accountService;

    // ============ 主资源 (ACCT-001~006) ============

    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 30, window = "1m")
    @PostMapping
    public ApiResponse<AccountAdminDto> create(@Valid @RequestBody CreateAccountRequest req) {
        return ApiResponse.success(accountService.create(req));
    }

    @RequiresToken("WEB")
    @GetMapping("/{accountId}")
    public ApiResponse<AccountAdminDto> getById(@PathVariable String accountId) {
        return ApiResponse.success(accountService.getById(accountId));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "ACCOUNT_ADMIN"})
    @RateLimit(scope = "user", limit = 30, window = "1m")
    @PatchMapping("/{accountId}")
    public ApiResponse<AccountAdminDto> update(@PathVariable String accountId,
                                              @Valid @RequestBody UpdateAccountRequest req) {
        return ApiResponse.success(accountService.update(accountId, req));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "ACCOUNT_ADMIN"})
    @RateLimit(scope = "user", limit = 5, window = "1m")
    @PostMapping("/{accountId}/upgrade-to-enterprise")
    public ApiResponse<AccountAdminDto> upgrade(@PathVariable String accountId,
                                                @Valid @RequestBody UpgradeToEnterpriseRequest req) {
        return ApiResponse.success(accountService.upgradeToEnterprise(accountId, req));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "PLATFORM_ADMIN"})
    @RateLimit(scope = "user", limit = 20, window = "1m")
    @PatchMapping("/{accountId}/status")
    public ApiResponse<AccountAdminDto> changeStatus(@PathVariable String accountId,
                                                     @Valid @RequestBody ChangeAccountStatusRequest req) {
        return ApiResponse.success(accountService.changeStatus(accountId, req));
    }

    @RequiresToken("WEB")
    @GetMapping("/{accountId}/change-logs")
    public ApiResponse<IPage<AccountChangeLogDto>> listChangeLogs(@PathVariable String accountId,
                                                                   @Valid @ModelAttribute AccountChangeLogQuery q) {
        return ApiResponse.success(accountService.listChangeLogs(accountId, q));
    }

    // ============ 地址子资源 (ACCT-007~010) ============

    @RequiresToken("WEB")
    @GetMapping("/{accountId}/addresses")
    public ApiResponse<List<AccountAddressDto>> listAddresses(@PathVariable String accountId) {
        return ApiResponse.success(accountService.listAddresses(accountId));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "ACCOUNT_ADMIN"})
    @RateLimit(scope = "user", limit = 30, window = "1m")
    @PostMapping("/{accountId}/addresses")
    public ApiResponse<AccountAddressDto> addAddress(@PathVariable String accountId,
                                                      @Valid @RequestBody CreateAddressRequest req) {
        return ApiResponse.success(accountService.addAddress(accountId, req));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "ACCOUNT_ADMIN"})
    @RateLimit(scope = "user", limit = 30, window = "1m")
    @PatchMapping("/{accountId}/addresses/{addressId}")
    public ApiResponse<AccountAddressDto> updateAddress(@PathVariable String accountId,
                                                         @PathVariable String addressId,
                                                         @Valid @RequestBody UpdateAddressRequest req) {
        return ApiResponse.success(accountService.updateAddress(accountId, addressId, req));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "ACCOUNT_ADMIN"})
    @RateLimit(scope = "user", limit = 30, window = "1m")
    @DeleteMapping("/{accountId}/addresses/{addressId}")
    public ApiResponse<Void> deleteAddress(@PathVariable String accountId,
                                            @PathVariable String addressId) {
        accountService.deleteAddress(accountId, addressId);
        return ApiResponse.success();
    }

    // ============ 标签子资源 (ACCT-011~012) ============

    @RequiresToken("WEB")
    @GetMapping("/{accountId}/tags")
    public ApiResponse<List<AccountTagDto>> listTags(@PathVariable String accountId) {
        return ApiResponse.success(accountService.listTags(accountId));
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "ACCOUNT_ADMIN"})
    @RateLimit(scope = "user", limit = 30, window = "1m")
    @PutMapping("/{accountId}/tags")
    public ApiResponse<List<Integer>> setTags(@PathVariable String accountId,
                                              @Valid @RequestBody SetAccountTagsRequest req) {
        return ApiResponse.success(accountService.setTags(accountId, req));
    }
}

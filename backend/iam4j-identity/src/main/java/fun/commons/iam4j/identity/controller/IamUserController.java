package fun.commons.iam4j.identity.controller;

import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.service.IamUserService;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.framework4j.accesstoken.annotation.RequiresToken;
import fun.commons.framework4j.ratelimit.annotation.RateLimit;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 用户域 17 API Controller — 与 [iam4j-identity接口设计.md] §3.1 完全对齐。
 *
 * <p>仅当 {@code iam4j.identity.enable-api=true} 时注册。
 */
@Slf4j
@RestController
@RequestMapping("/v1/users")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "iam4j.identity.enable-api", havingValue = "true")
public class IamUserController {

    private final IamUserService userService;

    // ============================================================
    // USER-001 POST /v1/users — 创建用户
    // ============================================================
    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 5, window = "1m")
    @PostMapping
    public ApiResponse<UserDto> createUser(@Valid @RequestBody CreateUserRequest req) {
        log.debug("createUser: nickname={}", req.nickname());
        return ApiResponse.success(userService.create(req));
    }

    // ============================================================
    // USER-002 GET /v1/users/{userId} — 查询用户
    // ============================================================
    @RequiresToken("WEB")
    @GetMapping("/{userId}")
    public ApiResponse<UserDto> getUser(@PathVariable String userId) {
        log.debug("getUser: id={}", userId);
        return ApiResponse.success(userService.getById(userId));
    }

    // ============================================================
    // USER-020 GET /v1/users/resolve?phone= — 手机号解析用户（邀请场景）
    // 精确字面量路由，优先于 /{userId} 匹配；未注册返回 data=null（不抛 404，
    // 让前端区分"可邀请新建"与"参数错误"）。
    // ============================================================
    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 30, window = "1m")
    @GetMapping("/resolve")
    public ApiResponse<UserResolveDto> resolveByPhone(@RequestParam String phone) {
        return ApiResponse.success(userService.resolveByPhone(phone).orElse(null));
    }

    // ============================================================
    // USER-003 PATCH /v1/users/{userId} — 更新用户基本信息
    // ============================================================
    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 60, window = "1m")
    @PatchMapping("/{userId}")
    public ApiResponse<UserDto> updateUser(@PathVariable String userId,
                                           @Valid @RequestBody UpdateUserRequest req) {
        log.debug("updateUser: id={}", userId);
        return ApiResponse.success(userService.update(userId, req));
    }

    // ============================================================
    // USER-004 POST /v1/users/{userId}/phones — 绑定手机
    // ============================================================
    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 20, window = "1m")
    @PostMapping("/{userId}/phones")
    public ApiResponse<UserPhoneDto> bindPhone(@PathVariable String userId,
                                               @Valid @RequestBody BindPhoneRequest req) {
        log.debug("bindPhone: userId={}", userId);
        return ApiResponse.success(userService.bindPhone(userId, req));
    }

    // ============================================================
    // USER-005 DELETE /v1/users/{userId}/phones/{phoneId} — 解绑手机
    // ============================================================
    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 20, window = "1m")
    @DeleteMapping("/{userId}/phones/{phoneId}")
    public ApiResponse<Void> unbindPhone(@PathVariable String userId,
                                         @PathVariable String phoneId) {
        log.debug("unbindPhone: userId={} phoneId={}", userId, phoneId);
        userService.unbindPhone(userId, phoneId);
        return ApiResponse.success();
    }

    // ============================================================
    // USER-006 POST /v1/users/{userId}/emails — 绑定邮箱
    // ============================================================
    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 20, window = "1m")
    @PostMapping("/{userId}/emails")
    public ApiResponse<UserEmailDto> bindEmail(@PathVariable String userId,
                                               @Valid @RequestBody BindEmailRequest req) {
        log.debug("bindEmail: userId={}", userId);
        return ApiResponse.success(userService.bindEmail(userId, req));
    }

    // ============================================================
    // USER-007 DELETE /v1/users/{userId}/emails/{emailId} — 解绑邮箱
    // ============================================================
    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 20, window = "1m")
    @DeleteMapping("/{userId}/emails/{emailId}")
    public ApiResponse<Void> unbindEmail(@PathVariable String userId,
                                         @PathVariable String emailId) {
        log.debug("unbindEmail: userId={} emailId={}", userId, emailId);
        userService.unbindEmail(userId, emailId);
        return ApiResponse.success();
    }

    // ============================================================
    // USER-008 GET /v1/users/{userId}/third-party-binds — 查询三方绑定
    // ============================================================
    @RequiresToken("WEB")
    @GetMapping("/{userId}/third-party-binds")
    public ApiResponse<List<UserThirdPartyBindDto>> listThirdPartyBinds(@PathVariable String userId) {
        log.debug("listThirdPartyBinds: userId={}", userId);
        return ApiResponse.success(userService.listThirdPartyBinds(userId));
    }

    // ============================================================
    // USER-009 POST /v1/users/{userId}/third-party-binds — 绑定三方平台
    // ============================================================
    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 20, window = "1m")
    @PostMapping("/{userId}/third-party-binds")
    public ApiResponse<UserThirdPartyBindDto> bindThirdParty(@PathVariable String userId,
                                                             @Valid @RequestBody BindThirdPartyRequest req) {
        log.debug("bindThirdParty: userId={} platform={}", userId, req.platformType());
        return ApiResponse.success(userService.bindThirdParty(userId, req));
    }

    // ============================================================
    // USER-010 DELETE /v1/users/{userId}/third-party-binds/{bindId} — 解绑三方
    // ============================================================
    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 20, window = "1m")
    @DeleteMapping("/{userId}/third-party-binds/{bindId}")
    public ApiResponse<Void> unbindThirdParty(@PathVariable String userId,
                                               @PathVariable String bindId) {
        log.debug("unbindThirdParty: userId={} bindId={}", userId, bindId);
        userService.unbindThirdParty(userId, bindId);
        return ApiResponse.success();
    }

    // ============================================================
    // USER-011 GET /v1/users/{userId}/tags — 查询标签
    // ============================================================
    @RequiresToken("WEB")
    @GetMapping("/{userId}/tags")
    public ApiResponse<List<UserTagDto>> listTags(@PathVariable String userId) {
        log.debug("listTags: userId={}", userId);
        return ApiResponse.success(userService.listTags(userId));
    }

    // ============================================================
    // USER-012 PUT /v1/users/{userId}/tags — 设置标签（全量替换）
    // ============================================================
    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 60, window = "1m")
    @PutMapping("/{userId}/tags")
    public ApiResponse<Void> setTags(@PathVariable String userId,
                                     @Valid @RequestBody SetUserTagsRequest req) {
        log.debug("setTags: userId={} count={}", userId, req.tags().size());
        userService.setTags(userId, req);
        return ApiResponse.success();
    }

    // ============================================================
    // USER-013 DELETE /v1/users/{userId}/tags/{tagName} — 删除标签
    // ============================================================
    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 60, window = "1m")
    @DeleteMapping("/{userId}/tags/{tagName}")
    public ApiResponse<Void> deleteTag(@PathVariable String userId,
                                       @PathVariable String tagName) {
        log.debug("deleteTag: userId={} tag={}", userId, tagName);
        userService.deleteTag(userId, tagName);
        return ApiResponse.success();
    }

    // ============================================================
    // USER-014 GET /v1/users/{userId}/accounts — 查询可用账户列表
    // ============================================================
    @RequiresToken("WEB")
    @GetMapping("/{userId}/accounts")
    public ApiResponse<List<UserAccountDto>> listAccounts(@PathVariable String userId) {
        log.debug("listAccounts: userId={}", userId);
        return ApiResponse.success(userService.listAccounts(userId));
    }

    // ============================================================
    // USER-015 GET /v1/users/{userId}/default-account — 查询默认账户
    // ============================================================
    @RequiresToken("WEB")
    @GetMapping("/{userId}/default-account")
    public ApiResponse<UserDefaultAccountDto> getDefaultAccount(@PathVariable String userId) {
        log.debug("getDefaultAccount: userId={}", userId);
        return ApiResponse.success(userService.getDefaultAccount(userId));
    }

    // ============================================================
    // USER-016 PUT /v1/users/{userId}/default-account — 设置默认账户
    // ============================================================
    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 30, window = "1m")
    @PutMapping("/{userId}/default-account")
    public ApiResponse<UserDefaultAccountDto> setDefaultAccount(@PathVariable String userId,
                                                                @Valid @RequestBody SetDefaultAccountRequest req) {
        log.debug("setDefaultAccount: userId={} accountId={}", userId, req.accountId());
        return ApiResponse.success(userService.setDefaultAccount(userId, req));
    }

    // ============================================================
    // USER-017 PATCH /v1/users/{userId}/status — 冻结/解冻/注销
    // ============================================================
    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "PLATFORM_ADMIN"})
    @RateLimit(scope = "user", limit = 20, window = "1m")
    @PatchMapping("/{userId}/status")
    public ApiResponse<Void> changeStatus(@PathVariable String userId,
                                         @Valid @RequestBody ChangeUserStatusRequest req) {
        log.debug("changeStatus: userId={} action={}", userId, req.action());
        userService.changeStatus(userId, req);
        return ApiResponse.success();
    }

    // ============================================================
    // USER-018 POST /v1/users/merge — 用户合并
    // ============================================================
    @RequiresToken("WEB")
    @RateLimit(scope = "user", limit = 5, window = "1m")
    @PostMapping("/merge")
    public ApiResponse<MergeUsersResponse> mergeUsers(@Valid @RequestBody MergeUsersRequest req) {
        log.warn("mergeUsers: source={} target={} strategy={}", req.sourceUserId(), req.targetUserId(), req.conflictStrategy());
        return ApiResponse.success(userService.merge(req));
    }

    // ============================================================
    // USER-019 GET /v1/users/{userId}/real-name/status — 实名状态
    // ============================================================
    @RequiresToken("WEB")
    @GetMapping("/{userId}/real-name/status")
    public ApiResponse<RealNameStatusDto> getRealNameStatus(@PathVariable String userId) {
        log.debug("getRealNameStatus: userId={}", userId);
        return ApiResponse.success(userService.getRealNameStatus(userId));
    }
}
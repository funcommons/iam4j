package fun.commons.iam4j.identity.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.service.IamMembershipService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 成员域 21 endpoint（MEMB-001~021）。
 *
 * <ul>
 *   <li>角色: GET/POST/PATCH/DELETE /v1/accounts/{id}/roles</li>
 *   <li>邀请: POST/GET /v1/accounts/{id}/invitations + POST /v1/invitations/{id}/{accept,reject}</li>
 *   <li>成员: GET /v1/accounts/{id}/members + GET/PATCH/DELETE /members/{user_id}/...</li>
 *   <li>审计 + 标签: GET /v1/accounts/{id}/members/{user_id}/audit + /v1/memberships/{id}/tags</li>
 *   <li>批量: POST/PATCH /v1/accounts/{id}/members/batch-{import,remove,role} + GET batch-export</li>
 * </ul>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@ConditionalOnProperty(name = "iam4j.identity.enable-api", havingValue = "true", matchIfMissing = false)
public class IamMembershipController {

    private final IamMembershipService service;

    // ============ 角色 (MEMB-001~004) ============

    @GetMapping("/v1/accounts/{accountId}/roles")
    public ApiResponse<List<RoleDto>> listRoles(@PathVariable Long accountId) {
        return ApiResponse.success(service.listRoles(accountId));
    }

    @PostMapping("/v1/accounts/{accountId}/roles")
    public ApiResponse<RoleDto> createRole(@PathVariable Long accountId,
                                           @Valid @RequestBody CreateRoleRequest req) {
        return ApiResponse.success(service.createRole(accountId, req));
    }

    @PatchMapping("/v1/accounts/{accountId}/roles/{roleId}")
    public ApiResponse<RoleDto> updateRole(@PathVariable Long accountId,
                                           @PathVariable Long roleId,
                                           @Valid @RequestBody UpdateRoleRequest req) {
        return ApiResponse.success(service.updateRole(accountId, roleId, req));
    }

    @DeleteMapping("/v1/accounts/{accountId}/roles/{roleId}")
    public ApiResponse<Void> deleteRole(@PathVariable Long accountId, @PathVariable Long roleId) {
        service.deleteRole(accountId, roleId);
        return ApiResponse.success();
    }

    // ============ 邀请 (MEMB-005~008) ============

    @PostMapping("/v1/accounts/{accountId}/invitations")
    public ApiResponse<InvitationDto> invite(@PathVariable Long accountId,
                                             @Valid @RequestBody InviteMemberRequest req,
                                             @RequestHeader(value = "X-Operator-User-Id", required = false, defaultValue = "0") long operatorUserId) {
        return ApiResponse.success(service.invite(accountId, req, operatorUserId));
    }

    @GetMapping("/v1/accounts/{accountId}/invitations")
    public ApiResponse<List<InvitationDto>> listInvitations(@PathVariable Long accountId) {
        return ApiResponse.success(service.listPendingInvitations(accountId));
    }

    @PostMapping("/v1/invitations/{invitationId}/accept")
    public ApiResponse<MembershipDto> accept(@PathVariable Long invitationId,
                                             @RequestHeader(value = "X-Operator-User-Id", required = false, defaultValue = "0") long operatorUserId) {
        return ApiResponse.success(service.accept(invitationId, operatorUserId));
    }

    @PostMapping("/v1/invitations/{invitationId}/reject")
    public ApiResponse<MembershipDto> reject(@PathVariable Long invitationId,
                                             @RequestHeader(value = "X-Operator-User-Id", required = false, defaultValue = "0") long operatorUserId,
                                             @RequestBody(required = false) RejectBody body) {
        return ApiResponse.success(service.reject(invitationId, operatorUserId, body == null ? null : body.reason()));
    }

    public record RejectBody(String reason) {}

    // ============ 成员 (MEMB-009~014) ============

    @GetMapping("/v1/accounts/{accountId}/members")
    public ApiResponse<IPage<MembershipDto>> pageMembers(@PathVariable Long accountId,
                                                        @RequestParam(required = false) String status,
                                                        @RequestParam(required = false) Long roleId,
                                                        @RequestParam(defaultValue = "1") int page,
                                                        @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(service.pageMembers(accountId, status, roleId, page, size));
    }

    @GetMapping("/v1/accounts/{accountId}/members/{userId}")
    public ApiResponse<MembershipDto> getMember(@PathVariable Long accountId,
                                                 @PathVariable Long userId) {
        return ApiResponse.success(service.getMember(accountId, userId));
    }

    @PatchMapping("/v1/accounts/{accountId}/members/{userId}/role")
    public ApiResponse<MembershipDto> changeMemberRole(@PathVariable Long accountId,
                                                       @PathVariable Long userId,
                                                       @Valid @RequestBody ChangeMemberRoleRequest req) {
        return ApiResponse.success(service.changeMemberRole(accountId, userId, req.roleId()));
    }

    @PatchMapping("/v1/accounts/{accountId}/members/{userId}/status")
    public ApiResponse<MembershipDto> changeMemberStatus(@PathVariable Long accountId,
                                                         @PathVariable Long userId,
                                                         @Valid @RequestBody ChangeMemberStatusRequest req) {
        return ApiResponse.success(service.changeMemberStatus(accountId, userId, req.status(), req.reason()));
    }

    @DeleteMapping("/v1/accounts/{accountId}/members/{userId}")
    public ApiResponse<Void> removeMember(@PathVariable Long accountId,
                                          @PathVariable Long userId,
                                          @RequestBody(required = false) RejectBody body) {
        service.removeMember(accountId, userId, body == null ? null : body.reason());
        return ApiResponse.success();
    }

    @PostMapping("/v1/accounts/{accountId}/members/{userId}/leave")
    public ApiResponse<MembershipDto> leaveAccount(@PathVariable Long accountId,
                                                   @PathVariable Long userId) {
        return ApiResponse.success(service.leaveAccount(accountId, userId));
    }

    // ============ 审计 + 标签 (MEMB-015~017) ============

    @GetMapping("/v1/accounts/{accountId}/members/{userId}/audit")
    public ApiResponse<IPage<MembershipAuditLogDto>> listAuditLogs(@PathVariable Long accountId,
                                                                    @PathVariable Long userId,
                                                                    @RequestParam(defaultValue = "1") int page,
                                                                    @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(service.listAuditLogs(accountId, userId, page, size));
    }

    @GetMapping("/v1/memberships/{membershipId}/tags")
    public ApiResponse<List<MembershipTagDto>> getMembershipTags(@PathVariable Long membershipId) {
        return ApiResponse.success(service.getMembershipTags(membershipId));
    }

    @PutMapping("/v1/memberships/{membershipId}/tags")
    public ApiResponse<List<Integer>> setMembershipTags(@PathVariable Long membershipId,
                                                        @Valid @RequestBody SetMembershipTagsRequest req) {
        return ApiResponse.success(service.setMembershipTags(membershipId, req));
    }

    // ============ 批量 (MEMB-018~021) ============

    @PostMapping("/v1/accounts/{accountId}/members/batch-import")
    public ApiResponse<BatchMembersResponse> batchImport(@PathVariable Long accountId,
                                                          @Valid @RequestBody BatchImportMembersRequest req,
                                                          @RequestHeader(value = "X-Operator-User-Id", required = false, defaultValue = "0") long operatorUserId) {
        return ApiResponse.success(service.batchImport(accountId, req, operatorUserId));
    }

    @PostMapping("/v1/accounts/{accountId}/members/batch-remove")
    public ApiResponse<BatchMembersResponse> batchRemove(@PathVariable Long accountId,
                                                          @Valid @RequestBody BatchRemoveMembersRequest req,
                                                          @RequestHeader(value = "X-Operator-User-Id", required = false, defaultValue = "0") long operatorUserId) {
        return ApiResponse.success(service.batchRemove(accountId, req, operatorUserId));
    }

    @PatchMapping("/v1/accounts/{accountId}/members/batch-role")
    public ApiResponse<BatchMembersResponse> batchChangeRole(@PathVariable Long accountId,
                                                              @Valid @RequestBody BatchChangeRoleRequest req,
                                                              @RequestHeader(value = "X-Operator-User-Id", required = false, defaultValue = "0") long operatorUserId) {
        return ApiResponse.success(service.batchChangeRole(accountId, req, operatorUserId));
    }

    @GetMapping("/v1/accounts/{accountId}/members/batch-export")
    public ApiResponse<List<MembershipDto>> batchExport(@PathVariable Long accountId,
                                                          @RequestParam(required = false) String status,
                                                          @RequestParam(required = false) Long roleId) {
        return ApiResponse.success(service.batchExport(accountId, status, roleId));
    }
}

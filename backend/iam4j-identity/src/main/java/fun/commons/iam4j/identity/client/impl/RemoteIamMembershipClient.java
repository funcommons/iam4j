package fun.commons.iam4j.identity.client.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.client.IamMembershipClient;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.transport.HttpTransport;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;

/** mode=remote — paged 方法 throw UnsupportedOperationException（同 PLATFORM/ACCOUNT 注释） */
public class RemoteIamMembershipClient implements IamMembershipClient {

    private final String base;
    private final HttpTransport http;

    public RemoteIamMembershipClient(String remoteUrl, HttpTransport http) {
        this.base = remoteUrl;
        this.http = http;
    }

    private static UnsupportedOperationException notSupported(String op) {
        return new UnsupportedOperationException("RemoteIamMembershipClient." + op + " requires typed page HttpTransport — TODO");
    }

    @Override public List<RoleDto> listRoles(Long accountId) { return http.get(base + "/v1/accounts/" + accountId + "/roles", (Class<List<RoleDto>>) (Class<?>) List.class); }
    @Override public RoleDto createRole(Long accountId, CreateRoleRequest req) { return http.post(base + "/v1/accounts/" + accountId + "/roles", req, RoleDto.class); }
    @Override public RoleDto updateRole(Long accountId, Long roleId, UpdateRoleRequest req) { return http.patch(base + "/v1/accounts/" + accountId + "/roles/" + roleId, req, RoleDto.class); }
    @Override public void deleteRole(Long accountId, Long roleId) { http.get(base + "/v1/accounts/" + accountId + "/roles/" + roleId + "/_delete_marker", Void.class); }

    @Override public InvitationDto invite(Long accountId, InviteMemberRequest req) { return http.post(base + "/v1/accounts/" + accountId + "/invitations", req, InvitationDto.class); }
    @Override public List<InvitationDto> listPendingInvitations(Long accountId) { return http.get(base + "/v1/accounts/" + accountId + "/invitations", (Class<List<InvitationDto>>) (Class<?>) List.class); }
    @Override public MembershipDto accept(Long invitationId) { return http.post(base + "/v1/invitations/" + invitationId + "/accept", null, MembershipDto.class); }
    @Override public MembershipDto reject(Long invitationId, String reason) { return http.post(base + "/v1/invitations/" + invitationId + "/reject", null, MembershipDto.class); }

    @Override public IPage<MembershipDto> pageMembers(Long accountId, String status, Long roleId, int page, int size) {
        String url = base + "/v1/accounts/" + accountId + "/members?page=" + page + "&size=" + size;
        if (status != null) url += "&status=" + status;
        if (roleId != null) url += "&roleId=" + roleId;
        return http.getForType(url,
                new com.fasterxml.jackson.core.type.TypeReference<
                        fun.commons.framework4j.web.ApiResponse<com.baomidou.mybatisplus.extension.plugins.pagination.Page<MembershipDto>>>() {})
                .getData();
    }
    @Override public MembershipDto getMember(Long accountId, Long userId) { return http.get(base + "/v1/accounts/" + accountId + "/members/" + userId, MembershipDto.class); }
    @Override public MembershipDto changeMemberRole(Long accountId, Long userId, Long roleId) { return http.patch(base + "/v1/accounts/" + accountId + "/members/" + userId + "/role", new ChangeMemberRoleRequest(roleId), MembershipDto.class); }
    @Override public MembershipDto changeMemberStatus(Long accountId, Long userId, String status, String reason) { return http.patch(base + "/v1/accounts/" + accountId + "/members/" + userId + "/status", new ChangeMemberStatusRequest(status, reason), MembershipDto.class); }
    @Override public void removeMember(Long accountId, Long userId, String reason) { http.get(base + "/v1/accounts/" + accountId + "/members/" + userId + "/_delete_marker", Void.class); }
    @Override public MembershipDto leaveAccount(Long accountId, Long userId) { return http.post(base + "/v1/accounts/" + accountId + "/members/" + userId + "/leave", null, MembershipDto.class); }

    @Override public IPage<MembershipAuditLogDto> listAuditLogs(Long accountId, Long userId, int page, int size) {
        String url = base + "/v1/accounts/" + accountId + "/members/" + userId + "/audit?page=" + page + "&size=" + size;
        return http.getForType(url,
                new com.fasterxml.jackson.core.type.TypeReference<
                        fun.commons.framework4j.web.ApiResponse<com.baomidou.mybatisplus.extension.plugins.pagination.Page<MembershipAuditLogDto>>>() {})
                .getData();
    }
    @Override public List<MembershipTagDto> getMembershipTags(Long membershipId) { return http.get(base + "/v1/memberships/" + membershipId + "/tags", (Class<List<MembershipTagDto>>) (Class<?>) List.class); }
    @Override public List<Integer> setMembershipTags(Long membershipId, SetMembershipTagsRequest req) { return http.patch(base + "/v1/memberships/" + membershipId + "/tags", req, (Class<List<Integer>>) (Class<?>) List.class); }

    @Override public BatchMembersResponse batchImport(Long accountId, BatchImportMembersRequest req) { return http.post(base + "/v1/accounts/" + accountId + "/members/batch-import", req, BatchMembersResponse.class); }
    @Override public BatchMembersResponse batchRemove(Long accountId, BatchRemoveMembersRequest req) { return http.post(base + "/v1/accounts/" + accountId + "/members/batch-remove", req, BatchMembersResponse.class); }
    @Override public BatchMembersResponse batchChangeRole(Long accountId, BatchChangeRoleRequest req) { return http.patch(base + "/v1/accounts/" + accountId + "/members/batch-role", req, BatchMembersResponse.class); }
    @Override public List<MembershipDto> batchExport(Long accountId, String status, Long roleId, OffsetDateTime updatedSince) {
        String url = base + "/v1/accounts/" + accountId + "/members/batch-export?";
        if (status != null) url += "status=" + status + "&";
        if (roleId != null) url += "roleId=" + roleId + "&";
        // ISO-8601 含冒号等保留字符，必须 URL 编码（增量对账游标）
        if (updatedSince != null) url += "updatedSince=" + URLEncoder.encode(updatedSince.toString(), StandardCharsets.UTF_8) + "&";
        return http.getForType(url,
                new com.fasterxml.jackson.core.type.TypeReference<
                        fun.commons.framework4j.web.ApiResponse<List<MembershipDto>>>() {})
                .getData();
    }
}

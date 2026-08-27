package fun.commons.iam4j.identity.client.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.client.IamMembershipClient;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.service.IamMembershipService;

import java.time.OffsetDateTime;
import java.util.List;

public class LocalIamMembershipClient implements IamMembershipClient {

    private final IamMembershipService service;

    public LocalIamMembershipClient(IamMembershipService service) {
        this.service = service;
    }

    @Override public List<RoleDto> listRoles(Long accountId) { return service.listRoles(accountId); }
    @Override public RoleDto createRole(Long accountId, CreateRoleRequest req) { return service.createRole(accountId, req); }
    @Override public RoleDto updateRole(Long accountId, Long roleId, UpdateRoleRequest req) { return service.updateRole(accountId, roleId, req); }
    @Override public void deleteRole(Long accountId, Long roleId) { service.deleteRole(accountId, roleId); }

    @Override public InvitationDto invite(Long accountId, InviteMemberRequest req) { return service.invite(accountId, req); }
    @Override public List<InvitationDto> listPendingInvitations(Long accountId) { return service.listPendingInvitations(accountId); }
    @Override public MembershipDto accept(Long invitationId) { return service.accept(invitationId); }
    @Override public MembershipDto reject(Long invitationId, String reason) { return service.reject(invitationId, reason); }

    @Override public IPage<MembershipDto> pageMembers(Long accountId, String status, Long roleId, int page, int size) { return service.pageMembers(accountId, status, roleId, page, size); }
    @Override public MembershipDto getMember(Long accountId, Long userId) { return service.getMember(accountId, userId); }
    @Override public MembershipDto changeMemberRole(Long accountId, Long userId, Long roleId) { return service.changeMemberRole(accountId, userId, roleId); }
    @Override public MembershipDto changeMemberStatus(Long accountId, Long userId, String status, String reason) { return service.changeMemberStatus(accountId, userId, status, reason); }
    @Override public void removeMember(Long accountId, Long userId, String reason) { service.removeMember(accountId, userId, reason); }
    @Override public MembershipDto leaveAccount(Long accountId, Long userId) { return service.leaveAccount(accountId, userId); }

    @Override public IPage<MembershipAuditLogDto> listAuditLogs(Long accountId, Long userId, int page, int size) { return service.listAuditLogs(accountId, userId, page, size); }
    @Override public List<MembershipTagDto> getMembershipTags(Long membershipId) { return service.getMembershipTags(membershipId); }
    @Override public List<Integer> setMembershipTags(Long membershipId, SetMembershipTagsRequest req) { return service.setMembershipTags(membershipId, req); }

    @Override public BatchMembersResponse batchImport(Long accountId, BatchImportMembersRequest req) { return service.batchImport(accountId, req); }
    @Override public BatchMembersResponse batchRemove(Long accountId, BatchRemoveMembersRequest req) { return service.batchRemove(accountId, req); }
    @Override public BatchMembersResponse batchChangeRole(Long accountId, BatchChangeRoleRequest req) { return service.batchChangeRole(accountId, req); }
    @Override public List<MembershipDto> batchExport(Long accountId, String status, Long roleId, OffsetDateTime updatedSince) { return service.batchExport(accountId, status, roleId, updatedSince); }
}

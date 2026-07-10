package fun.commons.iam4j.identity.client;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.dto.*;

import java.util.List;

/** 成员域客户端 — MEMB-001~021 */
public interface IamMembershipClient {

    List<RoleDto> listRoles(Long accountId);
    RoleDto createRole(Long accountId, CreateRoleRequest req);
    RoleDto updateRole(Long accountId, Long roleId, UpdateRoleRequest req);
    void deleteRole(Long accountId, Long roleId);

    InvitationDto invite(Long accountId, InviteMemberRequest req, long operatorUserId);
    List<InvitationDto> listPendingInvitations(Long accountId);
    MembershipDto accept(Long invitationId, long operatorUserId);
    MembershipDto reject(Long invitationId, long operatorUserId, String reason);

    IPage<MembershipDto> pageMembers(Long accountId, String status, Long roleId, int page, int size);
    MembershipDto getMember(Long accountId, Long userId);
    MembershipDto changeMemberRole(Long accountId, Long userId, Long roleId);
    MembershipDto changeMemberStatus(Long accountId, Long userId, String status, String reason);
    void removeMember(Long accountId, Long userId, String reason);
    MembershipDto leaveAccount(Long accountId, Long userId);

    IPage<MembershipAuditLogDto> listAuditLogs(Long accountId, Long userId, int page, int size);
    List<MembershipTagDto> getMembershipTags(Long membershipId);
    List<Integer> setMembershipTags(Long membershipId, SetMembershipTagsRequest req);

    BatchMembersResponse batchImport(Long accountId, BatchImportMembersRequest req, long operatorUserId);
    BatchMembersResponse batchRemove(Long accountId, BatchRemoveMembersRequest req, long operatorUserId);
    BatchMembersResponse batchChangeRole(Long accountId, BatchChangeRoleRequest req, long operatorUserId);
    List<MembershipDto> batchExport(Long accountId, String status, Long roleId);
}

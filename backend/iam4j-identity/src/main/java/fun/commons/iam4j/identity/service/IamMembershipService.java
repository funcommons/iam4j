package fun.commons.iam4j.identity.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.dto.*;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 成员域服务 — MEMB-001~017（17 核心）+ MEMB-018~021（4 批量）。
 *
 * <p>写操作默认通过 iami_membership_audit_log 审计。owner/legal_person 角色保护逻辑下迭代接入。
 */
public interface IamMembershipService {

    // ============ 角色 (MEMB-001~004) ============

    /** MEMB-001 列账户角色（含系统角色 + 本账户自定义） */
    List<RoleDto> listRoles(Long accountId);

    /** MEMB-002 创建角色 */
    RoleDto createRole(Long accountId, CreateRoleRequest req);

    /** MEMB-003 更新角色 */
    RoleDto updateRole(Long accountId, Long roleId, UpdateRoleRequest req);

    /** MEMB-004 删除角色 */
    void deleteRole(Long accountId, Long roleId);

    // ============ 邀请 (MEMB-005~008) ============

    /** MEMB-005 邀请成员（创建 PENDING membership）— 操作者从 {@code OperatorContext.currentUserId()} 读取 */
    InvitationDto invite(Long accountId, InviteMemberRequest req);

    /** MEMB-006 列待处理邀请 */
    List<InvitationDto> listPendingInvitations(Long accountId);

    /** MEMB-007 接受邀请 — 操作者从 {@code OperatorContext} 读取 */
    MembershipDto accept(Long invitationId);

    /** MEMB-008 拒绝邀请 — 操作者从 {@code OperatorContext} 读取 */
    MembershipDto reject(Long invitationId, String reason);

    // ============ 成员 (MEMB-009~014) ============

    /** MEMB-009 分页查成员 */
    IPage<MembershipDto> pageMembers(Long accountId, String status, Long roleId, int page, int size);

    /** MEMB-010 成员详情 */
    MembershipDto getMember(Long accountId, Long userId);

    /** MEMB-011 改角色 */
    MembershipDto changeMemberRole(Long accountId, Long userId, Long roleId);

    /** MEMB-012 暂停/恢复 */
    MembershipDto changeMemberStatus(Long accountId, Long userId, String status, String reason);

    /** MEMB-013 移除成员 */
    void removeMember(Long accountId, Long userId, String reason);

    /** MEMB-014 主动退出 */
    MembershipDto leaveAccount(Long accountId, Long userId);

    // ============ 审计 + 标签 (MEMB-015~017) ============

    /** MEMB-015 审计日志 */
    IPage<MembershipAuditLogDto> listAuditLogs(Long accountId, Long userId, int page, int size);

    /** MEMB-016 成员关系标签 */
    List<MembershipTagDto> getMembershipTags(Long membershipId);

    /** MEMB-017 全量替换标签 */
    List<Integer> setMembershipTags(Long membershipId, SetMembershipTagsRequest req);

    // ============ 批量 (MEMB-018~021) ============

    /** MEMB-018 批量导入 — 操作者从 {@code OperatorContext} 读取 */
    BatchMembersResponse batchImport(Long accountId, BatchImportMembersRequest req);

    /** MEMB-019 批量移除 — 操作者从 {@code OperatorContext} 读取 */
    BatchMembersResponse batchRemove(Long accountId, BatchRemoveMembersRequest req);

    /** MEMB-020 批量改角色 — 操作者从 {@code OperatorContext} 读取 */
    BatchMembersResponse batchChangeRole(Long accountId, BatchChangeRoleRequest req);

    /** MEMB-021 批量导出（MEMB-021 简化为 JSON 流） */
    /**
     * MEMB-021 批量导出成员。
     *
     * @param updatedSince 增量游标：非 null 时只导出该时刻后变更的行（ISO-8601，
     *                     query 参数名 {@code updatedSince}）
     */
    List<MembershipDto> batchExport(Long accountId, String status, Long roleId, OffsetDateTime updatedSince);
}

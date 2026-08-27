package fun.commons.iam4j.identity.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.entity.*;
import fun.commons.iam4j.identity.exception.IamBizException;
import fun.commons.iam4j.identity.mapper.*;
import fun.commons.iam4j.identity.service.impl.IamMembershipServiceImpl;
import fun.commons.iam4j.identity.util.IdUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * IamMembershipServiceImpl 单元测试 — 12 case 覆盖 MEMB-001~021 关键路径。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("IamMembershipServiceImpl — 21 API 单元测试")
class IamMembershipServiceImplTest {

    @Mock IamAccountRoleMapper roleMapper;
    @Mock IamMembershipMapper membershipMapper;
    @Mock IamMembershipTagMapper tagMapper;
    @Mock IamMembershipTagDictMapper tagDictMapper;
    @Mock IamMembershipAuditLogMapper auditLogMapper;
    @Mock IamAccountMapper accountMapper;
    @Mock IamUserMapper userMapper;
    @Mock IamUserPhoneMapper phoneMapper;

    IamMembershipServiceImpl service;
    private MockedStatic<IdUtils> idUtilsMock;

    @BeforeEach
    void setUp() {
        idUtilsMock = Mockito.mockStatic(IdUtils.class);
        idUtilsMock.when(IdUtils::nextId).thenReturn(10000L);
        service = new IamMembershipServiceImpl(roleMapper, membershipMapper, tagMapper,
                tagDictMapper, auditLogMapper, accountMapper, userMapper, phoneMapper);
    }

    @AfterEach
    void tearDown() {
        if (idUtilsMock != null) idUtilsMock.close();
    }

    private IamAccountRoleDO roleFixture(long id, long accountId, String name, boolean isSystem) {
        IamAccountRoleDO r = new IamAccountRoleDO();
        r.setId(id);
        r.setAccountId(accountId);
        r.setName(name);
        r.setDisplayName(name);
        r.setIsSystem(isSystem);
        r.setSortOrder(10);
        return r;
    }

    // ============================================================
    // MEMB-002
    // ============================================================
    @Nested
    @DisplayName("MEMB-002 创建角色")
    class CreateRole {
        @Test
        void create_happy() {
            when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
            when(roleMapper.selectByAccountIdAndName(1L, "developer")).thenReturn(null);
            when(roleMapper.insert(any())).thenReturn(1);

            RoleDto out = service.createRole(1L, new CreateRoleRequest("developer", "dev", 10));
            assertThat(out.name()).isEqualTo("developer");
            verify(roleMapper).insert(any());
        }

        @Test
        void create_duplicate_throws10401() {
            when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
            when(roleMapper.selectByAccountIdAndName(1L, "dup")).thenReturn(new IamAccountRoleDO());
            assertThatThrownBy(() -> service.createRole(1L, new CreateRoleRequest("dup", null, null)))
                    .isInstanceOf(IamBizException.class)
                    .hasMessageContaining("角色名");
        }
    }

    // ============================================================
    // MEMB-003 系统角色不可改
    // ============================================================
    @Test
    @DisplayName("MEMB-003 改系统角色 → 10402")
    void update_systemRole_throws() {
        when(roleMapper.selectById(99L)).thenReturn(roleFixture(99L, 1L, "owner", true));
        assertThatThrownBy(() -> service.updateRole(1L, 99L, new UpdateRoleRequest("x", null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("系统角色");
    }

    // ============================================================
    // MEMB-005
    // ============================================================
    @Test
    @DisplayName("MEMB-005 邀请 happy")
    void invite_happy() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        when(userMapper.selectById(100L)).thenReturn(new IamUserDO());
        when(roleMapper.selectById(2L)).thenReturn(roleFixture(2L, 1L, "dev", false));
        when(membershipMapper.countActiveByAccountUserRole(1L, 100L, 2L)).thenReturn(0L);
        when(membershipMapper.insert(any())).thenReturn(1);
        when(auditLogMapper.insert(any())).thenReturn(1);

        InvitationDto out = service.invite(1L, new InviteMemberRequest(100L, 2L, "hi"));
        assertThat(out.status()).isEqualTo("PENDING");
        ArgumentCaptor<IamMembershipAuditLogDO> cap = ArgumentCaptor.forClass(IamMembershipAuditLogDO.class);
        verify(auditLogMapper).insert(cap.capture());
        assertThat(cap.getValue().getAction()).isEqualTo("INVITE");
    }

    @Test
    @DisplayName("MEMB-005 重复 active 邀请 → 10401")
    void invite_duplicateActive_throws() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        when(userMapper.selectById(100L)).thenReturn(new IamUserDO());
        when(roleMapper.selectById(2L)).thenReturn(roleFixture(2L, 1L, "dev", false));
        when(membershipMapper.countActiveByAccountUserRole(1L, 100L, 2L)).thenReturn(1L);
        assertThatThrownBy(() -> service.invite(1L, new InviteMemberRequest(100L, 2L, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("已激活");
    }

    // ============================================================
    // MEMB-007/008
    // ============================================================
    @Test
    @DisplayName("MEMB-007 接受 happy + 写 ACCEPT 审计")
    void accept_happy() {
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(1L); row.setUserId(100L);
        row.setRoleId(2L); row.setStatus("PENDING");
        when(membershipMapper.selectPendingById(1L)).thenReturn(row);
        when(membershipMapper.updateById(any())).thenReturn(1);
        when(auditLogMapper.insert(any())).thenReturn(1);

        MembershipDto out = service.accept(1L);
        assertThat(out.status()).isEqualTo("ACTIVE");

        ArgumentCaptor<IamMembershipAuditLogDO> cap = ArgumentCaptor.forClass(IamMembershipAuditLogDO.class);
        verify(auditLogMapper).insert(cap.capture());
        assertThat(cap.getValue().getAction()).isEqualTo("ACCEPT");
    }

    @Test
    @DisplayName("MEMB-007 接受非 PENDING → 10402")
    void accept_notPending_throws() {
        when(membershipMapper.selectPendingById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.accept(99L))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // MEMB-011
    // ============================================================
    @Test
    @DisplayName("MEMB-011 改角色 happy + 写 ROLE_CHANGE 审计")
    void changeRole_happy() {
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(1L); row.setUserId(100L);
        row.setRoleId(2L); row.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(row);
        when(roleMapper.selectById(3L)).thenReturn(roleFixture(3L, 1L, "manager", false));
        when(membershipMapper.updateById(any())).thenReturn(1);
        when(auditLogMapper.insert(any())).thenReturn(1);

        MembershipDto out = service.changeMemberRole(1L, 100L, 3L);
        assertThat(out.roleId()).isEqualTo("3");
        verify(auditLogMapper).insert(any());
    }

    // ============================================================
    // MEMB-013/014
    // ============================================================
    @Test
    @DisplayName("MEMB-013 移除 happy + 写 REMOVE 审计")
    void remove_happy() {
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(1L); row.setUserId(100L);
        row.setRoleId(2L); row.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(row);
        when(membershipMapper.updateById(any())).thenReturn(1);
        when(auditLogMapper.insert(any())).thenReturn(1);

        service.removeMember(1L, 100L, "test");
        verify(membershipMapper).updateById(any());
        verify(auditLogMapper).insert(any());
    }

    @Test
    @DisplayName("MEMB-014 主动退出 → REMOVED")
    void leave_happy() {
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(1L); row.setUserId(100L);
        row.setRoleId(2L); row.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(row);
        when(membershipMapper.updateById(any())).thenReturn(1);
        when(auditLogMapper.insert(any())).thenReturn(1);

        MembershipDto out = service.leaveAccount(1L, 100L);
        assertThat(out.status()).isEqualTo("REMOVED");
    }

    // ============================================================
    // MEMB-015
    // ============================================================
    @Test
    @DisplayName("MEMB-015 审计日志 happy")
    void auditLogs_happy() {
        IamMembershipAuditLogDO log = new IamMembershipAuditLogDO();
        log.setId(1L); log.setAccountId(1L); log.setUserId(100L);
        log.setAction("INVITE");
        log.setBeforeValue("{}");
        log.setAfterValue("{\"status\":\"PENDING\"}");
        when(auditLogMapper.selectPageByAccountAndUser(any(), eq(1L), eq(100L)))
                .thenReturn(new Page<IamMembershipAuditLogDO>(1, 20).setRecords(List.of(log)));

        IPage<MembershipAuditLogDto> out = service.listAuditLogs(1L, 100L, 1, 20);
        assertThat(out.getRecords()).hasSize(1);
        assertThat(out.getRecords().get(0).action()).isEqualTo("INVITE");
    }

    // ============================================================
    // MEMB-001 listRoles
    // ============================================================
    @Test
    @DisplayName("MEMB-001 listRoles 返回系统+账户角色")
    void listRoles_happy() {
        when(roleMapper.listByAccountOrSystem(1L)).thenReturn(List.of(
                roleFixture(1L, 1L, "dev", false),
                roleFixture(2L, 0L, "owner", true)));
        List<RoleDto> out = service.listRoles(1L);
        assertThat(out).hasSize(2);
        assertThat(out.get(0).name()).isEqualTo("dev");
        assertThat(out.get(1).isSystem()).isTrue();
    }

    // ============================================================
    // MEMB-006 listPendingInvitations
    // ============================================================
    @Test
    @DisplayName("MEMB-006 listPendingInvitations 返回 PENDING 列表")
    void listPendingInvitations_happy() {
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(1L); row.setUserId(100L);
        row.setRoleId(2L); row.setStatus("PENDING");
        when(membershipMapper.listPendingByAccountId(1L)).thenReturn(List.of(row));
        when(roleMapper.selectById(2L)).thenReturn(roleFixture(2L, 1L, "dev", false));
        when(userMapper.selectById(100L)).thenReturn(new IamUserDO());
        List<InvitationDto> out = service.listPendingInvitations(1L);
        assertThat(out).hasSize(1);
        assertThat(out.get(0).status()).isEqualTo("PENDING");
    }

    // ============================================================
    // MEMB-009 pageMembers
    // ============================================================
    @Test
    @DisplayName("MEMB-009 pageMembers 批量预加载 user/role")
    void pageMembers_happy() {
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(1L); row.setUserId(100L);
        row.setRoleId(2L); row.setStatus("ACTIVE");
        when(membershipMapper.pageMembers(any(), eq(1L), eq(null), eq(null)))
                .thenReturn(new Page<IamMembershipDO>(1, 20).setRecords(List.of(row)));
        IamUserDO user = new IamUserDO(); user.setId(100L); user.setNickname("alice");
        when(userMapper.selectBatchIds(List.of(100L))).thenReturn(List.of(user));
        IamAccountRoleDO role = roleFixture(2L, 1L, "dev", false);
        when(roleMapper.selectBatchIds(List.of(2L))).thenReturn(List.of(role));
        when(tagMapper.listByMembershipId(1L)).thenReturn(List.of());
        IPage<MembershipDto> out = service.pageMembers(1L, null, null, 1, 20);
        assertThat(out.getRecords()).hasSize(1);
        assertThat(out.getRecords().get(0).nickname()).isEqualTo("alice");
        assertThat(out.getRecords().get(0).roleName()).isEqualTo("dev");
    }

    // ============================================================
    // MEMB-010 getMember
    // ============================================================
    @Test
    @DisplayName("MEMB-010 getMember 不存在 → 10400")
    void getMember_notFound_throws() {
        when(membershipMapper.selectActiveByAccountAndUser(1L, 99L)).thenReturn(null);
        assertThatThrownBy(() -> service.getMember(1L, 99L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("成员");
    }

    // ============================================================
    // MEMB-012 changeMemberStatus
    // ============================================================
    @Test
    @DisplayName("MEMB-012 changeMemberStatus SUSPEND → 写 SUSPEND 审计")
    void changeMemberStatus_happy() {
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(1L); row.setUserId(100L);
        row.setRoleId(2L); row.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(row);
        when(membershipMapper.updateById(any())).thenReturn(1);
        when(auditLogMapper.insert(any())).thenReturn(1);
        MembershipDto out = service.changeMemberStatus(1L, 100L, "SUSPEND", "vacation");
        assertThat(out.status()).isEqualTo("SUSPEND");
        ArgumentCaptor<IamMembershipAuditLogDO> cap = ArgumentCaptor.forClass(IamMembershipAuditLogDO.class);
        verify(auditLogMapper).insert(cap.capture());
        assertThat(cap.getValue().getAction()).isEqualTo("SUSPEND");
    }

    // ============================================================
    // MEMB-016 getMembershipTags
    // ============================================================
    @Test
    @DisplayName("MEMB-016 getMembershipTags 返回标签列表")
    void getMembershipTags_happy() {
        IamMembershipTagDO tag = new IamMembershipTagDO();
        tag.setTagId(5);
        when(tagMapper.listByMembershipId(1L)).thenReturn(List.of(tag));
        IamMembershipTagDictDO dict = new IamMembershipTagDictDO();
        dict.setId(5); dict.setCategory("level"); dict.setTagValue("vip"); dict.setLabel("VIP"); dict.setSortOrder(1);
        when(tagDictMapper.listByIds(List.of(5))).thenReturn(List.of(dict));
        List<MembershipTagDto> out = service.getMembershipTags(1L);
        assertThat(out).hasSize(1);
        assertThat(out.get(0).tagValue()).isEqualTo("vip");
    }

    // ============================================================
    // MEMB-017 setMembershipTags
    // ============================================================
    @Test
    @DisplayName("MEMB-017 setMembershipTags 全量替换")
    void setMembershipTags_happy() {
        when(membershipMapper.selectActiveById(1L)).thenReturn(new IamMembershipDO());
        when(tagMapper.deleteAllByMembershipId(1L)).thenReturn(1);
        when(tagMapper.insert(any())).thenReturn(1);
        List<Integer> out = service.setMembershipTags(1L, new SetMembershipTagsRequest(List.of(1, 2), null));
        assertThat(out).containsExactly(1, 2);
        verify(tagMapper, times(2)).insert(any());
    }

    // ============================================================
    // MEMB-019 batchRemove
    // ============================================================
    @Test
    @DisplayName("MEMB-019 batchRemove 非成员 → failure")
    void batchRemove_nonMember() {
        when(membershipMapper.selectActiveByAccountAndUser(eq(1L), any())).thenReturn(null);
        BatchMembersResponse out = service.batchRemove(1L,
                new BatchRemoveMembersRequest(List.of(999L), null));
        assertThat(out.failureCount()).isEqualTo(1);
        assertThat(out.successCount()).isEqualTo(0);
    }

    // ============================================================
    // MEMB-020 batchChangeRole
    // ============================================================
    @Test
    @DisplayName("MEMB-020 batchChangeRole 角色不存在 → 抛 NOT_FOUND")
    void batchChangeRole_roleNotFound_throws() {
        when(roleMapper.selectById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.batchChangeRole(1L,
                new BatchChangeRoleRequest(List.of(1L), 99L)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("角色");
    }

    // ============================================================
    // MEMB-018 批量导入：未注册 phone → 失败
    // ============================================================
    @Test
    @DisplayName("MEMB-018 batch-import：未注册 phone → failures")
    void batchImport_unregisteredPhone() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        when(phoneMapper.selectByPhoneHash(any())).thenReturn(null);

        BatchMembersResponse out = service.batchImport(1L,
                new BatchImportMembersRequest(List.of(
                        new BatchImportMembersRequest.Item("13900000001", 2L, null, null),
                        new BatchImportMembersRequest.Item("13900000002", 2L, null, null))));
        assertThat(out.failureCount()).isEqualTo(2);
        assertThat(out.successCount()).isEqualTo(0);
    }

    // ============================================================
    // MEMB-018 批量导入：部分成功（混合 register + unregistered）
    // ============================================================
    @Test
    @DisplayName("MEMB-018 batch-import：1 phone 已注册 (成功) + 1 未注册 (失败) → 1+1 partial")
    void batchImport_partialSuccess_mixedRegisteredAndUnregistered() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        // 第 1 次调用 selectByPhoneHash 返回已注册用户 → 后续走 countActiveByAccountUserRole
        // 第 2 次调用 selectByPhoneHash 返回 null → 失败 10611
        IamUserPhoneDO existingPhone = new IamUserPhoneDO();
        existingPhone.setUserId(777L);
        when(phoneMapper.selectByPhoneHash(any()))
                .thenReturn(existingPhone)
                .thenReturn(null);
        when(roleMapper.selectById(2L)).thenReturn(roleFixture(2L, 1L, "dev", false));
        when(membershipMapper.countActiveByAccountUserRole(1L, 777L, 2L)).thenReturn(0L);
        when(membershipMapper.insert(any())).thenReturn(1);
        when(auditLogMapper.insert(any())).thenReturn(1);

        BatchMembersResponse out = service.batchImport(1L,
                new BatchImportMembersRequest(List.of(
                        new BatchImportMembersRequest.Item("13900000001", 2L, null, null),
                        new BatchImportMembersRequest.Item("13900000002", 2L, null, null))));
        // 1 成功 (138 → userId 777) + 1 失败 (139 → 10611)
        assertThat(out.successCount()).isEqualTo(1);
        assertThat(out.failureCount()).isEqualTo(1);
        // success 含 userId="777" (MaskId String)
        assertThat(out.successes()).hasSize(1);
        assertThat(out.successes().get(0).userId()).isEqualTo("777");
        // failures 含 error_code=10611（手机号未注册）
        assertThat(out.failures()).hasSize(1);
        assertThat(out.failures().get(0).errorCode()).isEqualTo(10611);
        assertThat(out.failures().get(0).message()).contains("手机号未注册");
    }

    // ============================================================
    // MEMB-018 批量导入：账户不存在 → 立即抛 IamBizException(NOT_FOUND)
    // ============================================================
    @Test
    @DisplayName("MEMB-018 batch-import：账户不存在 → 抛 NOT_FOUND")
    void batchImport_accountNotFound_throws() {
        when(accountMapper.selectActiveById(99L)).thenReturn(null);

        assertThatThrownBy(() -> service.batchImport(99L,
                new BatchImportMembersRequest(List.of(
                        new BatchImportMembersRequest.Item("13900000001", 2L, null, null)))))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("账户");
    }

    // ============================================================
    // MEMB-020 batchChangeRole happy
    // ============================================================
    @Test
    @DisplayName("MEMB-020 batchChangeRole happy：1 成功改角色")
    void batchChangeRole_happy() {
        long accountId = 1L;
        long newRoleId = 3L;
        long userId = 100L;
        IamAccountRoleDO newRole = roleFixture(newRoleId, accountId, "manager", false);
        when(roleMapper.selectById(newRoleId)).thenReturn(newRole);
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(accountId); row.setUserId(userId);
        row.setRoleId(2L); row.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(accountId, userId)).thenReturn(row);
        when(membershipMapper.updateById(any())).thenReturn(1);
        when(auditLogMapper.insert(any())).thenReturn(1);
        BatchMembersResponse out = service.batchChangeRole(accountId,
                new BatchChangeRoleRequest(List.of(userId), newRoleId));
        assertThat(out.successCount()).isEqualTo(1);
        assertThat(out.failures()).isEmpty();
    }

    // ============================================================
    // MEMB-019 batchRemove happy
    // ============================================================
    @Test
    @DisplayName("MEMB-019 batchRemove happy：1 成功移除")
    void batchRemove_happy() {
        long accountId = 1L;
        long userId = 100L;
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(accountId); row.setUserId(userId);
        row.setRoleId(2L); row.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(accountId, userId)).thenReturn(row);
        when(membershipMapper.updateById(any())).thenReturn(1);
        when(auditLogMapper.insert(any())).thenReturn(1);
        BatchMembersResponse out = service.batchRemove(accountId,
                new BatchRemoveMembersRequest(List.of(userId), null));
        assertThat(out.successCount()).isEqualTo(1);
    }

    // ============================================================
    // MEMB-021 batchExport
    // ============================================================
    @Test
    @DisplayName("MEMB-021 batchExport 批量预加载 + 上限 5000")
    void batchExport_happy() {
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(1L); row.setUserId(100L);
        row.setRoleId(2L); row.setStatus("ACTIVE");
        when(membershipMapper.listForExport(any(), eq(1L), eq("ACTIVE"), eq(null), eq(null)))
                .thenReturn(new Page<IamMembershipDO>(1, 5000).setRecords(List.of(row)));
        IamUserDO user = new IamUserDO(); user.setId(100L); user.setNickname("alice");
        when(userMapper.selectBatchIds(List.of(100L))).thenReturn(List.of(user));
        IamAccountRoleDO role = roleFixture(2L, 1L, "dev", false);
        when(roleMapper.selectBatchIds(List.of(2L))).thenReturn(List.of(role));
        when(tagMapper.listByMembershipId(1L)).thenReturn(List.of());
        List<MembershipDto> out = service.batchExport(1L, "ACTIVE", null, null);
        assertThat(out).hasSize(1);
        assertThat(out.get(0).nickname()).isEqualTo("alice");
    }

    // ============================================================
    // MEMB-014 leaveAccount 不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("MEMB-014 leaveAccount 不存在 → 10400")
    void leaveAccount_notFound_throws() {
        when(membershipMapper.selectActiveByAccountAndUser(1L, 99L)).thenReturn(null);
        assertThatThrownBy(() -> service.leaveAccount(1L, 99L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("成员");
    }

    // ============================================================
    // MEMB-011 changeMemberRole 不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("MEMB-011 changeMemberRole 成员不存在 → 10400")
    void changeMemberRole_memberNotFound_throws() {
        when(membershipMapper.selectActiveByAccountAndUser(1L, 99L)).thenReturn(null);
        assertThatThrownBy(() -> service.changeMemberRole(1L, 99L, 2L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("成员");
    }

    // ============================================================
    // MEMB-011 changeMemberRole 角色不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("MEMB-011 changeMemberRole 角色不存在 → 10400")
    void changeMemberRole_roleNotFound_throws() {
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(1L); row.setUserId(100L);
        row.setRoleId(2L); row.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(row);
        when(roleMapper.selectById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.changeMemberRole(1L, 100L, 99L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("角色");
    }

    // ============================================================
    // MEMB-013 removeMember 不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("MEMB-013 removeMember 不存在 → 10400")
    void removeMember_notFound_throws() {
        when(membershipMapper.selectActiveByAccountAndUser(1L, 99L)).thenReturn(null);
        assertThatThrownBy(() -> service.removeMember(1L, 99L, "test"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("成员");
    }

    // ============================================================
    // MEMB-008 reject 不存在 → 10402
    // ============================================================
    @Test
    @DisplayName("MEMB-008 reject 非 PENDING → 10402")
    void reject_notPending_throws() {
        when(membershipMapper.selectPendingById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.reject(99L, "busy"))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // MEMB-003 updateRole 角色不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("MEMB-003 updateRole 角色不存在 → 10400")
    void updateRole_notFound_throws() {
        when(roleMapper.selectById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.updateRole(1L, 99L, new UpdateRoleRequest("x", null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("角色");
    }

    // ============================================================
    // MEMB-004 deleteRole 角色不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("MEMB-004 deleteRole 角色不存在 → 10400")
    void deleteRole_notFound_throws() {
        when(roleMapper.selectById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.deleteRole(1L, 99L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("角色");
    }

    // ============================================================
    // MEMB-004 deleteRole 角色仍有 ACTIVE 成员 → 10402
    // ============================================================
    @Test
    @DisplayName("MEMB-004 deleteRole 角色仍有 ACTIVE 成员 → 10402")
    void deleteRole_hasMembers_throws() {
        IamAccountRoleDO role = roleFixture(2L, 1L, "dev", false);
        when(roleMapper.selectById(2L)).thenReturn(role);
        when(membershipMapper.countActiveByAccountUserRole(1L, 0L, 2L)).thenReturn(3L);
        assertThatThrownBy(() -> service.deleteRole(1L, 2L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("ACTIVE");
    }

    // ============================================================
    // MEMB-002 createRole 账户不存在 + displayName/sortOrder null 分支
    // ============================================================
    @Test
    @DisplayName("MEMB-002 createRole 账户不存在 → 10400")
    void createRole_accountNotFound_throws() {
        when(accountMapper.selectActiveById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.createRole(99L, new CreateRoleRequest("x", null, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("账户");
    }

    @Test
    @DisplayName("MEMB-002 createRole null displayName / null sortOrder 走 default")
    void createRole_nullDefaults_applied() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        when(roleMapper.selectByAccountIdAndName(1L, "r")).thenReturn(null);
        when(roleMapper.insert(any())).thenAnswer(inv -> {
            IamAccountRoleDO r = inv.getArgument(0);
            r.setId(50L);
            return 1;
        });
        RoleDto out = service.createRole(1L, new CreateRoleRequest("r", null, null));
        ArgumentCaptor<IamAccountRoleDO> cap = ArgumentCaptor.forClass(IamAccountRoleDO.class);
        verify(roleMapper).insert(cap.capture());
        assertThat(cap.getValue().getDisplayName()).isEqualTo("");
        assertThat(cap.getValue().getSortOrder()).isEqualTo(0);
    }

    // ============================================================
    // MEMB-003 updateRole 系统角色 + happy 路径
    // ============================================================
    @Test
    @DisplayName("MEMB-003 updateRole 系统角色不可改 → 10402")
    void updateRole_systemRole_throws() {
        IamAccountRoleDO role = roleFixture(2L, 1L, "owner", true);
        when(roleMapper.selectById(2L)).thenReturn(role);
        assertThatThrownBy(() -> service.updateRole(1L, 2L, new UpdateRoleRequest("x", null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("系统角色");
    }

    @Test
    @DisplayName("MEMB-003 updateRole accountId 不匹配 → 10400")
    void updateRole_accountMismatch_throws() {
        IamAccountRoleDO role = roleFixture(2L, 99L, "dev", false);
        when(roleMapper.selectById(2L)).thenReturn(role);
        assertThatThrownBy(() -> service.updateRole(1L, 2L, new UpdateRoleRequest("x", null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("角色");
    }

    @Test
    @DisplayName("MEMB-003 updateRole happy")
    void updateRole_happy_persistsFields() {
        IamAccountRoleDO role = roleFixture(2L, 1L, "dev", false);
        when(roleMapper.selectById(2L)).thenReturn(role);
        when(roleMapper.updateById(any())).thenReturn(1);
        RoleDto out = service.updateRole(1L, 2L, new UpdateRoleRequest("Develop", 5));
        assertThat(out.displayName()).isEqualTo("Develop");
        assertThat(role.getSortOrder()).isEqualTo(5);
    }

    @Test
    @DisplayName("MEMB-003 updateRole null 字段不覆盖")
    void updateRole_nullFields_notOverwritten() {
        IamAccountRoleDO role = roleFixture(2L, 1L, "dev", false);
        role.setDisplayName("Old");
        role.setSortOrder(7);
        when(roleMapper.selectById(2L)).thenReturn(role);
        when(roleMapper.updateById(any())).thenReturn(1);
        service.updateRole(1L, 2L, new UpdateRoleRequest(null, null));
        assertThat(role.getDisplayName()).isEqualTo("Old");
        assertThat(role.getSortOrder()).isEqualTo(7);
    }

    // ============================================================
    // MEMB-004 deleteRole accountId 不匹配 → 10400
    // ============================================================
    @Test
    @DisplayName("MEMB-004 deleteRole accountId 不匹配 → 10400")
    void deleteRole_accountMismatch_throws() {
        IamAccountRoleDO role = roleFixture(2L, 99L, "dev", false);
        when(roleMapper.selectById(2L)).thenReturn(role);
        assertThatThrownBy(() -> service.deleteRole(1L, 2L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("角色");
    }

    @Test
    @DisplayName("MEMB-004 deleteRole happy")
    void deleteRole_happy_deletes() {
        IamAccountRoleDO role = roleFixture(2L, 1L, "dev", false);
        when(roleMapper.selectById(2L)).thenReturn(role);
        when(membershipMapper.countActiveByAccountUserRole(1L, 0L, 2L)).thenReturn(0L);
        when(roleMapper.deleteById(2L)).thenReturn(1);
        service.deleteRole(1L, 2L);
        verify(roleMapper).deleteById(2L);
    }

    // ============================================================
    // MEMB-007 accept happy
    // ============================================================
    @Test
    @DisplayName("MEMB-007 accept happy")
    void accept_happy_setsActive() {
        IamMembershipDO m = new IamMembershipDO();
        m.setId(10L); m.setAccountId(1L); m.setUserId(100L); m.setRoleId(2L);
        m.setStatus("PENDING");
        when(membershipMapper.selectPendingById(10L)).thenReturn(m);
        when(membershipMapper.updateById(any())).thenReturn(1);

        MembershipDto out = service.accept(10L);
        assertThat(out.status()).isEqualTo("ACTIVE");
        verify(auditLogMapper).insert(any());
    }

    // ============================================================
    // MEMB-008 reject happy
    // ============================================================
    @Test
    @DisplayName("MEMB-008 reject happy setsRejected")
    void reject_happy_setsRejected() {
        IamMembershipDO m = new IamMembershipDO();
        m.setId(10L); m.setAccountId(1L); m.setUserId(100L); m.setRoleId(2L);
        m.setStatus("PENDING");
        when(membershipMapper.selectPendingById(10L)).thenReturn(m);
        when(membershipMapper.updateById(any())).thenReturn(1);

        MembershipDto out = service.reject(10L, "busy");
        assertThat(out.status()).isEqualTo("REJECTED");
        verify(auditLogMapper).insert(any());
    }

    // ============================================================
    // MEMB-009 pageMembers 空列表 + 有数据 + roleMap/userMap
    // ============================================================
    @Test
    @DisplayName("MEMB-009 pageMembers 空列表 → 不调 selectBatchIds")
    void pageMembers_empty_noBatchLoad() {
        IPage<IamMembershipDO> pg = new Page<>(1, 20);
        pg.setRecords(List.of());
        when(membershipMapper.pageMembers(any(), eq(1L), eq(null), eq(null))).thenReturn(pg);

        IPage<MembershipDto> out = service.pageMembers(1L, null, null, 1, 20);
        assertThat(out.getRecords()).isEmpty();
        verify(userMapper, never()).selectBatchIds(any());
    }

    @Test
    @DisplayName("MEMB-009 pageMembers 有数据 → 批量预加载")
    void pageMembers_withData_batchLoads() {
        IamMembershipDO m = new IamMembershipDO();
        m.setId(10L); m.setAccountId(1L); m.setUserId(100L); m.setRoleId(2L);
        m.setStatus("ACTIVE");
        IPage<IamMembershipDO> pg = new Page<>(1, 20);
        pg.setRecords(List.of(m));
        when(membershipMapper.pageMembers(any(), eq(1L), eq("ACTIVE"), eq(null))).thenReturn(pg);
        IamUserDO u = new IamUserDO(); u.setId(100L); u.setNickname("alice");
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(u));
        when(roleMapper.selectBatchIds(any())).thenReturn(List.of());

        IPage<MembershipDto> out = service.pageMembers(1L, "ACTIVE", null, 1, 20);
        assertThat(out.getRecords()).hasSize(1);
    }

    // ============================================================
    // MEMB-013 changeMemberStatus SUSPEND → audit action SUSPEND
    // ============================================================
    @Test
    @DisplayName("MEMB-013 changeMemberStatus SUSPEND audit=SUSPEND")
    void changeMemberStatus_suspend_auditSuspend() {
        IamMembershipDO m = new IamMembershipDO();
        m.setId(10L); m.setAccountId(1L); m.setUserId(100L); m.setRoleId(2L);
        m.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(m);
        when(membershipMapper.updateById(any())).thenReturn(1);

        MembershipDto out = service.changeMemberStatus(1L, 100L, "SUSPEND", "violated");
        assertThat(out.status()).isEqualTo("SUSPEND");
        ArgumentCaptor<IamMembershipAuditLogDO> cap = ArgumentCaptor.forClass(IamMembershipAuditLogDO.class);
        verify(auditLogMapper).insert(cap.capture());
        assertThat(cap.getValue().getAction()).isEqualTo("SUSPEND");
    }

    @Test
    @DisplayName("MEMB-013 changeMemberStatus RESUME audit=RESUME")
    void changeMemberStatus_resume_auditResume() {
        IamMembershipDO m = new IamMembershipDO();
        m.setId(10L); m.setAccountId(1L); m.setUserId(100L); m.setRoleId(2L);
        m.setStatus("SUSPENDED");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(m);
        when(membershipMapper.updateById(any())).thenReturn(1);

        MembershipDto out = service.changeMemberStatus(1L, 100L, "ACTIVE", "ok");
        assertThat(out.status()).isEqualTo("ACTIVE");
        ArgumentCaptor<IamMembershipAuditLogDO> cap = ArgumentCaptor.forClass(IamMembershipAuditLogDO.class);
        verify(auditLogMapper).insert(cap.capture());
        assertThat(cap.getValue().getAction()).isEqualTo("RESUME");
    }

    // ============================================================
    // MEMB-014 removeMember owner → 10609
    // ============================================================
    @Test
    @DisplayName("MEMB-014 removeMember owner → 10609")
    void removeMember_owner_throws() {
        IamMembershipDO m = new IamMembershipDO();
        m.setId(10L); m.setAccountId(1L); m.setUserId(100L); m.setRoleId(2L);
        m.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(m);
        IamAccountRoleDO role = roleFixture(2L, 1L, "owner", true);
        when(roleMapper.selectById(2L)).thenReturn(role);

        assertThatThrownBy(() -> service.removeMember(1L, 100L, "test"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("所有者");
    }

    @Test
    @DisplayName("MEMB-014 removeMember legal_person → 10610")
    void removeMember_legalPerson_throws() {
        IamMembershipDO m = new IamMembershipDO();
        m.setId(10L); m.setAccountId(1L); m.setUserId(100L); m.setRoleId(2L);
        m.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(m);
        IamAccountRoleDO role = roleFixture(2L, 1L, "legal_person", true);
        when(roleMapper.selectById(2L)).thenReturn(role);

        assertThatThrownBy(() -> service.removeMember(1L, 100L, "test"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("法人");
    }

    @Test
    @DisplayName("MEMB-014 removeMember happy")
    void removeMember_happy() {
        IamMembershipDO m = new IamMembershipDO();
        m.setId(10L); m.setAccountId(1L); m.setUserId(100L); m.setRoleId(2L);
        m.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(m);
        IamAccountRoleDO role = roleFixture(2L, 1L, "dev", false);
        when(roleMapper.selectById(2L)).thenReturn(role);
        when(membershipMapper.updateById(any())).thenReturn(1);

        service.removeMember(1L, 100L, "test");
        assertThat(m.getStatus()).isEqualTo("REMOVED");
        verify(auditLogMapper).insert(any());
    }

    // ============================================================
    // MEMB-014 leaveAccount happy
    // ============================================================
    @Test
    @DisplayName("MEMB-014 leaveAccount happy")
    void leaveAccount_happy() {
        IamMembershipDO m = new IamMembershipDO();
        m.setId(10L); m.setAccountId(1L); m.setUserId(100L); m.setRoleId(2L);
        m.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(m);
        when(membershipMapper.updateById(any())).thenReturn(1);

        MembershipDto out = service.leaveAccount(1L, 100L);
        assertThat(out.status()).isEqualTo("REMOVED");
        verify(auditLogMapper).insert(any());
    }

    // ============================================================
    // MEMB-016 getMembershipTags dict 缺失
    // ============================================================
    @Test
    @DisplayName("MEMB-016 getMembershipTags dict 缺失 → null 字段")
    void getMembershipTags_dictMissing_returnsNullFields() {
        IamMembershipTagDO t = new IamMembershipTagDO();
        t.setTagId(555);
        when(tagMapper.listByMembershipId(10L)).thenReturn(List.of(t));
        when(tagDictMapper.listByIds(any())).thenReturn(List.of());

        List<MembershipTagDto> out = service.getMembershipTags(10L);
        assertThat(out).hasSize(1);
        assertThat(out.get(0).category()).isNull();
    }

    @Test
    @DisplayName("MEMB-016 getMembershipTags 空 → empty list")
    void getMembershipTags_empty() {
        when(tagMapper.listByMembershipId(10L)).thenReturn(List.of());
        assertThat(service.getMembershipTags(10L)).isEmpty();
    }

    // ============================================================
    // MEMB-017 setMembershipTags 已有 dict 复用 + 新 dict 默认值
    // ============================================================
    @Test
    @DisplayName("MEMB-017 setMembershipTags membership 不存在 → 10400")
    void setMembershipTags_notFound_throws() {
        when(membershipMapper.selectActiveById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.setMembershipTags(99L,
                new SetMembershipTagsRequest(List.of(1), null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("成员关系");
    }

    @Test
    @DisplayName("MEMB-017 setMembershipTags existing dict 复用")
    void setMembershipTags_existingDict_reuses() {
        when(membershipMapper.selectActiveById(10L)).thenReturn(new IamMembershipDO());
        IamMembershipTagDictDO existing = new IamMembershipTagDictDO();
        existing.setId(201);
        when(tagDictMapper.selectByCategoryValue("industry", "tech")).thenReturn(existing);
        when(tagMapper.deleteAllByMembershipId(10L)).thenReturn(1);
        when(tagMapper.insert(any())).thenReturn(1);

        List<Integer> out = service.setMembershipTags(10L, new SetMembershipTagsRequest(
                null, List.of(new SetMembershipTagsRequest.TagItem("industry", "tech", "Tech", 1))));
        assertThat(out).containsExactly(201);
        verify(tagDictMapper, never()).insert(any());
    }

    @Test
    @DisplayName("MEMB-017 setMembershipTags new dict null label/sortOrder defaults")
    void setMembershipTags_newDict_defaultsApplied() {
        when(membershipMapper.selectActiveById(10L)).thenReturn(new IamMembershipDO());
        when(tagDictMapper.selectByCategoryValue(eq("region"), eq("cn"))).thenReturn(null);
        when(tagDictMapper.insert(any())).thenAnswer(inv -> {
            IamMembershipTagDictDO d = inv.getArgument(0);
            d.setId(888);
            return 1;
        });
        when(tagMapper.deleteAllByMembershipId(10L)).thenReturn(1);
        when(tagMapper.insert(any())).thenReturn(1);

        List<Integer> out = service.setMembershipTags(10L, new SetMembershipTagsRequest(
                null, List.of(new SetMembershipTagsRequest.TagItem("region", "cn", null, null))));
        assertThat(out).containsExactly(888);
        ArgumentCaptor<IamMembershipTagDictDO> cap = ArgumentCaptor.forClass(IamMembershipTagDictDO.class);
        verify(tagDictMapper).insert(cap.capture());
        assertThat(cap.getValue().getLabel()).isEqualTo("cn");
        assertThat(cap.getValue().getSortOrder()).isEqualTo(0);
    }

    // ============================================================
    // MEMB-005 invite 多个错误分支
    // ============================================================
    @Test
    @DisplayName("MEMB-005 invite 用户不存在 → 10400")
    void invite_userNotFound_throws() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        when(userMapper.selectById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.invite(1L, new InviteMemberRequest(99L, 2L, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("用户");
    }

    @Test
    @DisplayName("MEMB-005 invite role 不存在 → 10400")
    void invite_roleNotFound_throws() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        when(userMapper.selectById(100L)).thenReturn(new IamUserDO());
        when(roleMapper.selectById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.invite(1L, new InviteMemberRequest(100L, 99L, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("角色");
    }

    @Test
    @DisplayName("MEMB-005 invite 用户已激活该角色 → 10401")
    void invite_alreadyActive_throws() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        when(userMapper.selectById(100L)).thenReturn(new IamUserDO());
        IamAccountRoleDO role = roleFixture(2L, 1L, "dev", false);
        when(roleMapper.selectById(2L)).thenReturn(role);
        when(membershipMapper.countActiveByAccountUserRole(1L, 100L, 2L)).thenReturn(1L);
        assertThatThrownBy(() -> service.invite(1L, new InviteMemberRequest(100L, 2L, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("已激活");
    }

    @Test
    @DisplayName("MEMB-005 invite happy writesPendingAndAudit")
    void invite_happy_writesPendingAndAudit() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        when(userMapper.selectById(100L)).thenReturn(new IamUserDO());
        IamAccountRoleDO role = roleFixture(2L, 1L, "dev", false);
        when(roleMapper.selectById(2L)).thenReturn(role);
        when(membershipMapper.countActiveByAccountUserRole(1L, 100L, 2L)).thenReturn(0L);
        when(membershipMapper.selectCount(any())).thenReturn(0L);
        when(membershipMapper.insert(any())).thenReturn(1);

        InvitationDto out = service.invite(1L, new InviteMemberRequest(100L, 2L, null));
        assertThat(out.roleName()).isEqualTo("dev");
        verify(auditLogMapper).insert(any());
    }

    // ============================================================
    // MEMB-005 invite 账户不存在
    // ============================================================
    @Test
    @DisplayName("MEMB-005 invite 账户不存在 → 10400")
    void invite_accountNotFound_throws() {
        when(accountMapper.selectActiveById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.invite(99L, new InviteMemberRequest(100L, 2L, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("账户");
    }

    // ============================================================
    // MEMB-005 invite 配额超限 → 10612
    // ============================================================
    @Test
    @DisplayName("MEMB-005 invite 配额超限 → 10612")
    void invite_quotaExceeded_throws() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        when(userMapper.selectById(100L)).thenReturn(new IamUserDO());
        IamAccountRoleDO role = roleFixture(2L, 1L, "dev", false);
        when(roleMapper.selectById(2L)).thenReturn(role);
        when(membershipMapper.countActiveByAccountUserRole(1L, 100L, 2L)).thenReturn(0L);
        when(membershipMapper.selectCount(any())).thenReturn(100L);

        assertThatThrownBy(() -> service.invite(1L, new InviteMemberRequest(100L, 2L, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("成员数");
    }

    // ============================================================
    // MEMB-009 getMember 不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("MEMB-009 getMember 不存在 → 10400")
    void getMember_notFound_branch_throws() {
        when(membershipMapper.selectActiveByAccountAndUser(1L, 99L)).thenReturn(null);
        assertThatThrownBy(() -> service.getMember(1L, 99L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("成员");
    }

    // ============================================================
    // MEMB-013 changeMemberStatus 成员不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("MEMB-013 changeMemberStatus 成员不存在 → 10400")
    void changeMemberStatus_notFound_branch_throws() {
        when(membershipMapper.selectActiveByAccountAndUser(1L, 99L)).thenReturn(null);
        assertThatThrownBy(() -> service.changeMemberStatus(1L, 99L, "SUSPEND", "test"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("成员");
    }

    // ============================================================
    // MEMB-012 changeMemberRole 角色不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("MEMB-012 changeMemberRole 角色不存在 → 10400")
    void changeMemberRole_roleNotFound_branch_throws() {
        IamMembershipDO m = new IamMembershipDO();
        m.setId(10L); m.setAccountId(1L); m.setUserId(100L); m.setRoleId(2L);
        m.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(m);
        when(roleMapper.selectById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.changeMemberRole(1L, 100L, 99L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("角色");
    }

    // ============================================================
    // MEMB-014 removeMember 成员不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("MEMB-014 removeMember 成员不存在 → 10400")
    void removeMember_notFound_branch_throws() {
        when(membershipMapper.selectActiveByAccountAndUser(1L, 99L)).thenReturn(null);
        assertThatThrownBy(() -> service.removeMember(1L, 99L, "test"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("成员");
    }

    // ============================================================
    // MEMB-014 leaveAccount 成员不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("MEMB-014 leaveAccount 成员不存在 → 10400")
    void leaveAccount_notFound_branch_throws() {
        when(membershipMapper.selectActiveByAccountAndUser(1L, 99L)).thenReturn(null);
        assertThatThrownBy(() -> service.leaveAccount(1L, 99L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("成员");
    }

    // ============================================================
    // MEMB-018 batchImport 手机号未注册 → 失败收集
    // ============================================================
    @Test
    @DisplayName("MEMB-018 batchImport 手机号未注册 → 失败收集")
    void batchImport_phoneNotRegistered_failure() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        when(phoneMapper.selectByPhoneHash(any())).thenReturn(null);

        BatchMembersResponse out = service.batchImport(1L,
                new BatchImportMembersRequest(List.of(
                        new BatchImportMembersRequest.Item("13900000000", 2L, null, null))));
        assertThat(out.failures()).hasSize(1);
        assertThat(out.failures().get(0).errorCode()).isEqualTo(10611);
    }

    @Test
    @DisplayName("MEMB-018 batchImport roleName 查找角色 → 成功")
    void batchImport_roleNameLookup_success() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        IamUserPhoneDO phone = new IamUserPhoneDO();
        phone.setUserId(100L);
        when(phoneMapper.selectByPhoneHash(any())).thenReturn(phone);
        IamAccountRoleDO role = roleFixture(2L, 1L, "dev", false);
        when(roleMapper.selectByAccountIdAndName(1L, "dev")).thenReturn(role);
        when(membershipMapper.countActiveByAccountUserRole(1L, 100L, 2L)).thenReturn(0L);
        when(membershipMapper.insert(any())).thenReturn(1);

        BatchMembersResponse out = service.batchImport(1L,
                new BatchImportMembersRequest(List.of(
                        new BatchImportMembersRequest.Item("13900000000", null, "dev", null))));
        assertThat(out.successes()).hasSize(1);
        assertThat(out.failures()).isEmpty();
    }

    @Test
    @DisplayName("MEMB-018 batchImport roleName 角色不存在 → 失败")
    void batchImport_roleNameNotFound_failure() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        IamUserPhoneDO phone = new IamUserPhoneDO();
        phone.setUserId(100L);
        when(phoneMapper.selectByPhoneHash(any())).thenReturn(phone);
        when(roleMapper.selectByAccountIdAndName(1L, "nonexist")).thenReturn(null);

        BatchMembersResponse out = service.batchImport(1L,
                new BatchImportMembersRequest(List.of(
                        new BatchImportMembersRequest.Item("13900000000", null, "nonexist", null))));
        assertThat(out.failures()).hasSize(1);
        assertThat(out.failures().get(0).errorCode()).isEqualTo(10400);
    }

    @Test
    @DisplayName("MEMB-018 batchImport 重复成员 → 失败")
    void batchImport_duplicateMember_failure() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        IamUserPhoneDO phone = new IamUserPhoneDO();
        phone.setUserId(100L);
        when(phoneMapper.selectByPhoneHash(any())).thenReturn(phone);
        when(membershipMapper.countActiveByAccountUserRole(1L, 100L, 2L)).thenReturn(1L);

        BatchMembersResponse out = service.batchImport(1L,
                new BatchImportMembersRequest(List.of(
                        new BatchImportMembersRequest.Item("13900000000", 2L, null, null))));
        assertThat(out.failures()).hasSize(1);
        assertThat(out.failures().get(0).errorCode()).isEqualTo(10401);
    }

    // ============================================================
    // MEMB-019 batchChangeRole 非成员 → 失败收集
    // ============================================================
    @Test
    @DisplayName("MEMB-019 batchChangeRole 非成员 → 失败收集")
    void batchChangeRole_notMember_failure() {
        IamAccountRoleDO role = roleFixture(2L, 1L, "dev", false);
        when(roleMapper.selectById(2L)).thenReturn(role);
        when(membershipMapper.selectActiveByAccountAndUser(1L, 99L)).thenReturn(null);

        BatchMembersResponse out = service.batchChangeRole(1L,
                new BatchChangeRoleRequest(List.of(99L), 2L));
        assertThat(out.failures()).hasSize(1);
        assertThat(out.successes()).isEmpty();
    }

    // ============================================================
    // MEMB-002 createRole 账户不存在
    // ============================================================
    @Test
    @DisplayName("MEMB-002 createRole 账户不存在 → 10400")
    void createRole_accountNotFound() {
        when(accountMapper.selectActiveById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.createRole(99L, new CreateRoleRequest("dev", null, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("账户");
    }

    // ============================================================
    // MEMB-004 deleteRole system role → 10608
    // ============================================================
    @Test
    @DisplayName("MEMB-004 deleteRole system role → 10608")
    void deleteRole_systemRole_throws() {
        IamAccountRoleDO role = roleFixture(2L, 1L, "owner", true);
        when(roleMapper.selectById(2L)).thenReturn(role);
        assertThatThrownBy(() -> service.deleteRole(1L, 2L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("内置角色");
    }

    // ============================================================
    // MEMB-015 listAuditLogs happy
    // ============================================================
    @Test
    @DisplayName("MEMB-015 listAuditLogs happy")
    void listAuditLogs_happy() {
        IamMembershipAuditLogDO log = new IamMembershipAuditLogDO();
        log.setId(1L);
        log.setMembershipId(10L);
        log.setAccountId(1L);
        log.setUserId(100L);
        log.setAction("INVITE");
        log.setBeforeValue("{}");
        log.setAfterValue("{}");
        log.setOperatorId(0L);
        log.setReason("test");
        IPage<IamMembershipAuditLogDO> pg = new Page<>(1, 20);
        pg.setRecords(List.of(log));
        when(auditLogMapper.selectPageByAccountAndUser(any(), eq(1L), eq(null))).thenReturn(pg);

        IPage<MembershipAuditLogDto> out = service.listAuditLogs(1L, null, 1, 20);
        assertThat(out.getRecords()).hasSize(1);
        assertThat(out.getRecords().get(0).action()).isEqualTo("INVITE");
    }

    // ============================================================
    // MEMB-007 accept not pending → 10402
    // ============================================================
    @Test
    @DisplayName("MEMB-007 accept not pending → 10402")
    void accept_notPending_branch_throws() {
        when(membershipMapper.selectPendingById(10L)).thenReturn(null);
        assertThatThrownBy(() -> service.accept(10L))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // MEMB-001 listRoles happy (branch coverage)
    // ============================================================
    @Test
    @DisplayName("MEMB-001 listRoles happy (branch)")
    void listRoles_branch_happy() {
        IamAccountRoleDO r = roleFixture(2L, 1L, "dev", false);
        when(roleMapper.listByAccountOrSystem(1L)).thenReturn(List.of(r));
        List<RoleDto> out = service.listRoles(1L);
        assertThat(out).hasSize(1);
        assertThat(out.get(0).name()).isEqualTo("dev");
    }

    // ============================================================
    // Branch >80%: invite with system role from different account
    // ============================================================
    @Test
    @DisplayName("MEMB-005 invite system role from different account → passes")
    void invite_systemRoleDifferentAccount_passes() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        when(userMapper.selectById(100L)).thenReturn(new IamUserDO());
        IamAccountRoleDO sysRole = roleFixture(2L, 0L, "owner", true);
        when(roleMapper.selectById(2L)).thenReturn(sysRole);
        when(membershipMapper.countActiveByAccountUserRole(1L, 100L, 2L)).thenReturn(0L);
        when(membershipMapper.selectCount(any())).thenReturn(0L);
        when(membershipMapper.insert(any())).thenReturn(1);
        when(auditLogMapper.insert(any())).thenReturn(1);
        when(userMapper.selectById(100L)).thenReturn(new IamUserDO());

        InvitationDto out = service.invite(1L, new InviteMemberRequest(100L, 2L, null));
        assertThat(out).isNotNull();
    }

    // ============================================================
    // Branch >80%: invite with non-system role from different account → 10400
    // ============================================================
    @Test
    @DisplayName("MEMB-005 invite non-system role from different account → 10400")
    void invite_nonSystemRoleDifferentAccount_throws() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        when(userMapper.selectById(100L)).thenReturn(new IamUserDO());
        IamAccountRoleDO otherRole = roleFixture(2L, 99L, "dev", false);
        when(roleMapper.selectById(2L)).thenReturn(otherRole);

        assertThatThrownBy(() -> service.invite(1L, new InviteMemberRequest(100L, 2L, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("角色");
    }

    // ============================================================
    // Branch >80%: changeMemberRole with system role from different account
    // ============================================================
    @Test
    @DisplayName("MEMB-011 changeMemberRole system role different account → passes")
    void changeMemberRole_systemRoleDifferentAccount_passes() {
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(1L); row.setUserId(100L);
        row.setRoleId(2L); row.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(row);
        IamAccountRoleDO sysRole = roleFixture(3L, 0L, "owner", true);
        when(roleMapper.selectById(3L)).thenReturn(sysRole);
        when(membershipMapper.updateById(any())).thenReturn(1);
        when(auditLogMapper.insert(any())).thenReturn(1);

        MembershipDto out = service.changeMemberRole(1L, 100L, 3L);
        assertThat(out).isNotNull();
    }

    // ============================================================
    // Branch >80%: changeMemberRole non-system role from different account → 10400
    // ============================================================
    @Test
    @DisplayName("MEMB-011 changeMemberRole non-system role different account → 10400")
    void changeMemberRole_nonSystemRoleDifferentAccount_throws() {
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(1L); row.setUserId(100L);
        row.setRoleId(2L); row.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(row);
        IamAccountRoleDO otherRole = roleFixture(3L, 99L, "dev", false);
        when(roleMapper.selectById(3L)).thenReturn(otherRole);

        assertThatThrownBy(() -> service.changeMemberRole(1L, 100L, 3L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("角色");
    }

    // ============================================================
    // Branch >80%: batchChangeRole with system role from different account
    // ============================================================
    @Test
    @DisplayName("MEMB-020 batchChangeRole system role different account → passes")
    void batchChangeRole_systemRoleDifferentAccount_passes() {
        IamAccountRoleDO sysRole = roleFixture(3L, 0L, "owner", true);
        when(roleMapper.selectById(3L)).thenReturn(sysRole);
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(1L); row.setUserId(100L);
        row.setRoleId(2L); row.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(row);
        when(membershipMapper.updateById(any())).thenReturn(1);
        when(auditLogMapper.insert(any())).thenReturn(1);

        BatchMembersResponse out = service.batchChangeRole(1L,
                new BatchChangeRoleRequest(List.of(100L), 3L));
        assertThat(out.successCount()).isEqualTo(1);
    }

    // ============================================================
    // Branch >80%: batchChangeRole non-system role from different account → throws
    // ============================================================
    @Test
    @DisplayName("MEMB-020 batchChangeRole non-system role different account → throws")
    void batchChangeRole_nonSystemRoleDifferentAccount_throws() {
        IamAccountRoleDO otherRole = roleFixture(3L, 99L, "dev", false);
        when(roleMapper.selectById(3L)).thenReturn(otherRole);

        assertThatThrownBy(() -> service.batchChangeRole(1L,
                new BatchChangeRoleRequest(List.of(100L), 3L)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("角色");
    }

    // ============================================================
    // Branch >80%: removeMember legal_person → 10610
    // ============================================================
    @Test
    @DisplayName("MEMB-014 removeMember legal_person → 10610")
    void removeMember_legalPerson_branch_throws() {
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(1L); row.setUserId(100L);
        row.setRoleId(2L); row.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(row);
        IamAccountRoleDO lpRole = roleFixture(2L, 1L, "legal_person", true);
        when(roleMapper.selectById(2L)).thenReturn(lpRole);

        assertThatThrownBy(() -> service.removeMember(1L, 100L, "test"))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // Branch >80%: getMember found → returns dto
    // ============================================================
    @Test
    @DisplayName("MEMB-009 getMember found → returns dto")
    void getMember_found_returnsDto() {
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(1L); row.setUserId(100L);
        row.setRoleId(2L); row.setStatus("ACTIVE");
        when(membershipMapper.selectActiveByAccountAndUser(1L, 100L)).thenReturn(row);
        when(userMapper.selectById(100L)).thenReturn(new IamUserDO());
        when(roleMapper.selectById(2L)).thenReturn(roleFixture(2L, 1L, "dev", false));
        when(tagMapper.listByMembershipId(1L)).thenReturn(List.of());

        MembershipDto out = service.getMember(1L, 100L);
        assertThat(out).isNotNull();
        assertThat(out.status()).isEqualTo("ACTIVE");
    }

    // ============================================================
    // Branch >80%: batchExport empty → empty list
    // ============================================================
    @Test
    @DisplayName("MEMB-021 batchExport empty → empty list")
    void batchExport_empty_returnsEmpty() {
        when(membershipMapper.listForExport(any(), eq(1L), eq("ACTIVE"), eq(null), eq(null)))
                .thenReturn(new Page<IamMembershipDO>(1, 5000));
        List<MembershipDto> out = service.batchExport(1L, "ACTIVE", null, null);
        assertThat(out).isEmpty();
    }

    // ============================================================
    // Branch >80%: pageMembers empty → empty page
    // ============================================================
    @Test
    @DisplayName("MEMB-006 pageMembers empty → empty page")
    void pageMembers_empty_returnsEmpty() {
        when(membershipMapper.pageMembers(any(), eq(1L), eq(null), eq(null)))
                .thenReturn(new Page<IamMembershipDO>(1, 20));
        IPage<MembershipDto> out = service.pageMembers(1L, null, null, 1, 20);
        assertThat(out.getRecords()).isEmpty();
    }

    // ============================================================
    // Branch >80%: setMembershipTags tagIds non-null but empty
    // ============================================================
    @Test
    @DisplayName("MEMB-017 setMembershipTags tagIds empty list → no ids added")
    void setMembershipTags_tagIdsEmpty_noIdsAdded() {
        when(membershipMapper.selectActiveById(10L)).thenReturn(new IamMembershipDO());
        when(tagMapper.deleteAllByMembershipId(10L)).thenReturn(0);

        List<Integer> out = service.setMembershipTags(10L, new SetMembershipTagsRequest(List.of(), null));
        assertThat(out).isEmpty();
    }

    // ============================================================
    // Branch >80%: batchImport null remark → defaults to empty
    // ============================================================
    @Test
    @DisplayName("MEMB-018 batchImport null remark → defaults empty")
    void batchImport_nullRemark_defaultsEmpty() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        IamUserPhoneDO phone = new IamUserPhoneDO();
        phone.setUserId(100L);
        when(phoneMapper.selectByPhoneHash(any())).thenReturn(phone);
        when(roleMapper.selectById(2L)).thenReturn(roleFixture(2L, 1L, "dev", false));
        when(membershipMapper.countActiveByAccountUserRole(1L, 100L, 2L)).thenReturn(0L);
        when(membershipMapper.insert(any())).thenReturn(1);
        when(auditLogMapper.insert(any())).thenReturn(1);

        BatchMembersResponse out = service.batchImport(1L,
                new BatchImportMembersRequest(List.of(
                        new BatchImportMembersRequest.Item("13900000000", 2L, null, null))));
        assertThat(out.successCount()).isEqualTo(1);
    }

    // ============================================================
    // Branch >80%: batchImport null roleId + null roleName → uses null roleId
    // ============================================================
    @Test
    @DisplayName("MEMB-018 batchImport null roleId + null roleName → null roleId used")
    void batchImport_nullRoleIdNullRoleName_nullRoleId() {
        when(accountMapper.selectActiveById(1L)).thenReturn(new IamAccountDO());
        IamUserPhoneDO phone = new IamUserPhoneDO();
        phone.setUserId(100L);
        when(phoneMapper.selectByPhoneHash(any())).thenReturn(phone);
        when(membershipMapper.countActiveByAccountUserRole(1L, 100L, null)).thenReturn(0L);
        when(membershipMapper.insert(any())).thenReturn(1);
        when(auditLogMapper.insert(any())).thenReturn(1);

        BatchMembersResponse out = service.batchImport(1L,
                new BatchImportMembersRequest(List.of(
                        new BatchImportMembersRequest.Item("13900000000", null, null, null))));
        assertThat(out.successCount()).isEqualTo(1);
    }

    // ============================================================
    // Branch >80%: listPendingInvitations happy
    // ============================================================
    @Test
    @DisplayName("MEMB-005 listPendingInvitations happy")
    void listPendingInvitations_branch_happy() {
        IamMembershipDO row = new IamMembershipDO();
        row.setId(1L); row.setAccountId(1L); row.setUserId(100L);
        row.setRoleId(2L); row.setStatus("PENDING");
        when(membershipMapper.listPendingByAccountId(1L)).thenReturn(List.of(row));
        when(userMapper.selectById(100L)).thenReturn(new IamUserDO());
        when(roleMapper.selectById(2L)).thenReturn(roleFixture(2L, 1L, "dev", false));

        List<InvitationDto> out = service.listPendingInvitations(1L);
        assertThat(out).hasSize(1);
    }
}

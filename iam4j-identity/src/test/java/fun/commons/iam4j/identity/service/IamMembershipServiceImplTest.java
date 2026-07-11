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
}

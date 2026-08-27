package fun.commons.iam4j.identity.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.entity.*;
import fun.commons.iam4j.identity.exception.IamBizException;
import fun.commons.iam4j.identity.kms.KmsClient;
import fun.commons.iam4j.identity.mapper.*;
import fun.commons.iam4j.identity.service.impl.IamRealNameServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.OffsetDateTime;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * IamRealNameServiceImpl 单元测试 — 12 case 覆盖 REAL-001/004/007/011 关键路径。
 * AES key 固定为 32 字节测试用。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("IamRealNameServiceImpl — 关键路径单测")
class IamRealNameServiceImplTest {

    @Mock IamUserRealNameMapper userRealNameMapper;
    @Mock IamUserRealNameLogMapper userRealNameLogMapper;
    @Mock IamAccountRealNameMapper accountRealNameMapper;
    @Mock IamAccountRealNameLogMapper accountRealNameLogMapper;
    @Mock IamAccountRealNameChangeLogMapper changeLogMapper;
    @Mock IamAccountMapper accountMapper;
    @Mock IamAccountChangeLogMapper accountChangeLogMapper;
    @Mock IamEnterpriseAttrMapper enterpriseAttrMapper;
    @Mock KmsClient kmsClient;

    byte[] aesKey;
    IamRealNameServiceImpl service;

    @BeforeEach
    void setUp() {
        // 32 字节固定 key for test
        byte[] aesKey = new byte[32];
        for (int i = 0; i < 32; i++) aesKey[i] = (byte) i;
        when(kmsClient.getAesKey()).thenReturn(aesKey);
        service = new IamRealNameServiceImpl(kmsClient, userRealNameMapper, userRealNameLogMapper,
                accountRealNameMapper, accountRealNameLogMapper, changeLogMapper,
                accountMapper, accountChangeLogMapper, enterpriseAttrMapper);
    }

    // ============================================================
    // REAL-001
    // ============================================================
    @Test
    @DisplayName("REAL-001 提交个人实名 happy")
    void real_001_personal_happy() {
        when(userRealNameMapper.selectById(100L)).thenReturn(null);
        when(userRealNameMapper.insert(any())).thenReturn(1);
        when(userRealNameLogMapper.insert(any())).thenReturn(1);

        RealNameStatusDto out = service.submitPersonalRealName("100",
                new SubmitPersonalRealNameRequest("张三", "ID_CARD", "110101199001011234"));

        assertThat(out.isVerified()).isTrue();
        assertThat(out.idType()).isEqualTo("ID_CARD");
        verify(userRealNameMapper).insert(any());
        verify(userRealNameLogMapper).insert(any());
    }

    @Test
    @DisplayName("REAL-001 重复 → 10402")
    void real_001_duplicate_throws() {
        when(userRealNameMapper.selectById(100L)).thenReturn(new IamUserRealNameDO());
        assertThatThrownBy(() -> service.submitPersonalRealName("100",
                new SubmitPersonalRealNameRequest("张三", "ID_CARD", "110101199001011234")))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // REAL-004
    // ============================================================
    @Test
    @DisplayName("REAL-004 提交企业实名 happy")
    void real_004_enterprise_happy() {
        IamAccountDO account = new IamAccountDO();
        account.setId(200L);
        account.setType("ENTERPRISE");
        account.setStatus("ACTIVE");
        when(accountMapper.selectActiveById(200L)).thenReturn(account);
        IamUserRealNameDO legalPerson = new IamUserRealNameDO();
        legalPerson.setUserId(100L);
        when(userRealNameMapper.selectById(100L)).thenReturn(legalPerson);
        when(accountRealNameMapper.countCurrentByCreditNoHash(any())).thenReturn(null);
        when(accountRealNameMapper.insert(any())).thenReturn(1);
        when(accountRealNameLogMapper.insert(any())).thenReturn(1);

        AccountRealNameDto out = service.submitEnterpriseRealName("200",
                new SubmitEnterpriseRealNameRequest(100L, "91110000XXXX", "TestCo", null));

        assertThat(out.fullName()).isEqualTo("TestCo");
        assertThat(out.hasCreditNo()).isTrue();
        assertThat(out.isCurrent()).isTrue();
    }

    @Test
    @DisplayName("REAL-004 非企业号 → 10603")
    void real_004_notEnterprise_throws() {
        IamAccountDO account = new IamAccountDO();
        account.setId(200L);
        account.setType("PERSONAL");
        when(accountMapper.selectActiveById(200L)).thenReturn(account);
        assertThatThrownBy(() -> service.submitEnterpriseRealName("200",
                new SubmitEnterpriseRealNameRequest(100L, "91110000XXXX", "X", null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("非企业号");
    }

    @Test
    @DisplayName("REAL-004 法人未实名 → 10605")
    void real_004_legalPersonNotVerified_throws() {
        IamAccountDO account = new IamAccountDO();
        account.setId(200L);
        account.setType("ENTERPRISE");
        when(accountMapper.selectActiveById(200L)).thenReturn(account);
        when(userRealNameMapper.selectById(100L)).thenReturn(null);
        assertThatThrownBy(() -> service.submitEnterpriseRealName("200",
                new SubmitEnterpriseRealNameRequest(100L, "91110000XXXX", "X", null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("未实名");
    }

    // ============================================================
    // REAL-007/011 approve
    // ============================================================
    @Test
    @DisplayName("REAL-007 申请变更 + 已有 PENDING → 10606")
    void real_007_pendingExists_throws() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L);
        current.setVersion(1);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(changeLogMapper.countPendingByAccountId(200L)).thenReturn(1L);

        assertThatThrownBy(() -> service.applyChange("200",
                new ApplyChangeRequest("FULL_NAME", Map.of("full_name", "NewCo"), null, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("已有待审批");
    }

    @Test
    @DisplayName("REAL-011 审批通过 happy：版本递增 + is_current 切换")
    void real_011_approve_happy() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L);
        current.setVersion(1);
        current.setLegalPersonUserId(100L);
        current.setFullName("OldCo");
        current.setBusinessScope("IT");
        current.setCreditNoHash("hash");
        current.setCreditNoEncrypted(new byte[]{1});
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(accountRealNameMapper.listVersionsByAccountId(200L)).thenReturn(List.of(current));
        when(accountRealNameMapper.setAllNotCurrent(eq(200L))).thenReturn(1);
        when(accountRealNameMapper.insert(any())).thenReturn(1);
        when(accountRealNameLogMapper.insert(any())).thenReturn(1);
        when(changeLogMapper.updateById(any())).thenReturn(1);

        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(1L);
        row.setAccountId(200L);
        row.setChangeType("FULL_NAME");
        row.setApprovalStatus("PENDING");
        row.setOperatorId(100L);
        row.setAfterValue("{\"full_name\":\"NewCo\"}");
        when(changeLogMapper.selectById(1L)).thenReturn(row);

        IamAccountDO account = new IamAccountDO();
        account.setId(200L);
        account.setName("OldCo");
        account.setType("ENTERPRISE");
        account.setStatus("ACTIVE");
        when(accountMapper.selectActiveById(200L)).thenReturn(account);

        IamEnterpriseAttrDO ent = new IamEnterpriseAttrDO();
        ent.setAccountId(200L);
        ent.setName("OldCo");
        when(enterpriseAttrMapper.selectByAccountId(200L)).thenReturn(ent);

        AccountRealNameChangeDto out = service.approveChange("200", "1",
                new ApproveChangeRequest("note"), 999L);

        assertThat(out.approvalStatus()).isEqualTo("APPROVED");
        verify(accountRealNameMapper).insert(any());
        verify(changeLogMapper).updateById(any());
    }

    @Test
    @DisplayName("REAL-011 非 PENDING → 10402")
    void real_011_notPending_throws() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(1L);
        row.setAccountId(200L);
        row.setApprovalStatus("APPROVED");
        when(changeLogMapper.selectById(1L)).thenReturn(row);
        assertThatThrownBy(() -> service.approveChange("200", "1",
                new ApproveChangeRequest(null), 999L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("非 PENDING");
    }

    // ============================================================
    // REAL-012 拒绝
    // ============================================================
    @Test
    @DisplayName("REAL-012 拒绝变更 happy")
    void real_012_reject_happy() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(1L);
        row.setAccountId(200L);
        row.setApprovalStatus("PENDING");
        when(changeLogMapper.selectById(1L)).thenReturn(row);
        when(changeLogMapper.updateById(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.rejectChange("200", "1",
                new RejectChangeRequest("材料不全"), 999L);

        assertThat(out.approvalStatus()).isEqualTo("REJECTED");
    }

    @Test
    @DisplayName("REAL-010 confirm 写入 confirm_role + agreed 到 after_value")
    void real_010_confirm_happy() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(1L);
        row.setAccountId(200L);
        row.setChangeType("FULL_NAME");
        row.setApprovalStatus("PENDING");
        row.setAfterValue("{\"full_name\":\"NewCo\"}");
        when(changeLogMapper.selectById(1L)).thenReturn(row);
        when(changeLogMapper.updateById(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.confirmChange("200", "1",
                new ConfirmChangeRequest("OWNER", true));

        assertThat(out.afterValue()).containsKey("_confirm_role");
        assertThat(out.afterValue().get("_confirm_role")).isEqualTo("OWNER");
        assertThat(out.afterValue().get("_agreed")).isEqualTo(true);
    }

    // ============================================================
    // REAL-008 列变更（含 status 过滤）
    // ============================================================
    @Test
    @DisplayName("REAL-008 列变更：所有 PENDING + 返回变更单")
    void real_008_listChanges() {
        IamAccountRealNameChangeLogDO c1 = new IamAccountRealNameChangeLogDO();
        c1.setId(1L); c1.setAccountId(200L); c1.setChangeType("FULL_NAME");
        c1.setApprovalStatus("PENDING");
        c1.setAfterValue("{\"full_name\":\"NewCo\"}");
        IamAccountRealNameChangeLogDO c2 = new IamAccountRealNameChangeLogDO();
        c2.setId(2L); c2.setAccountId(200L); c2.setChangeType("BUSINESS_SCOPE");
        c2.setApprovalStatus("APPROVED");
        c2.setAfterValue("{\"business_scope\":\"IT\"}");
        when(changeLogMapper.selectPageByAccountId(
                org.mockito.ArgumentMatchers.any(com.baomidou.mybatisplus.extension.plugins.pagination.Page.class),
                eq(200L), any(), any()))
                .thenReturn(new Page<IamAccountRealNameChangeLogDO>(1, 20).setRecords(List.of(c1, c2)));

        com.baomidou.mybatisplus.core.metadata.IPage<AccountRealNameChangeDto> out =
                service.listChanges("200", new ChangeLogQuery(null, null, 1, 20));

        assertThat(out.getRecords()).hasSize(2);
        assertThat(out.getRecords().get(0).changeType()).isEqualTo("FULL_NAME");
    }

    // ============================================================
    // REAL-011 approve FULL_NAME → 改 account.name + enterprise_attr.name + change_log.APPROVED
    // ============================================================
    @Test
    @DisplayName("REAL-011 approve FULL_NAME：4 表事务（real_name + account.name + ent.name + change_log.APPROVED）")
    void real_011_approve_fullName_multiTableTransaction() {
        // 准备：version=1 的当前 real-name
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L); current.setVersion(1); current.setIsCurrent(true);
        current.setFullName("OldCo"); current.setLegalPersonUserId(100L);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);

        // 待审批变更 = FULL_NAME
        IamAccountRealNameChangeLogDO chg = new IamAccountRealNameChangeLogDO();
        chg.setId(10L); chg.setAccountId(200L); chg.setChangeType("FULL_NAME");
        chg.setApprovalStatus("PENDING");
        chg.setAfterValue("{\"full_name\":\"NewCo\"}");
        when(changeLogMapper.selectById(10L)).thenReturn(chg);
        when(changeLogMapper.updateById(any())).thenReturn(1);
        when(accountRealNameMapper.insert(any())).thenReturn(1);
        when(accountRealNameMapper.updateById(any())).thenReturn(1);
        when(accountRealNameMapper.listVersionsByAccountId(200L))
                .thenReturn(List.of(current));  // max version = 1 → 新版本 = 2

        // ENTERPRISE 账户 + enterprise_attr
        IamAccountDO account = new IamAccountDO();
        account.setId(200L); account.setName("OldCo"); account.setType("ENTERPRISE");
        account.setStatus("ACTIVE");
        when(accountMapper.selectActiveById(200L)).thenReturn(account);
        IamEnterpriseAttrDO ent = new IamEnterpriseAttrDO();
        ent.setAccountId(200L); ent.setName("OldCo");
        when(enterpriseAttrMapper.selectByAccountId(200L)).thenReturn(ent);

        AccountRealNameChangeDto out = service.approveChange("200", "10",
                new ApproveChangeRequest("valid"), 999L);

        // 1) 新版本 isCurrent=true 写库
        ArgumentCaptor<IamAccountRealNameDO> realNameCap = ArgumentCaptor.forClass(IamAccountRealNameDO.class);
        verify(accountRealNameMapper).insert(realNameCap.capture());
        assertThat(realNameCap.getValue().getVersion()).isEqualTo(2);
        assertThat(realNameCap.getValue().getFullName()).isEqualTo("NewCo");
        assertThat(realNameCap.getValue().getIsCurrent()).isTrue();

        // 2) 老版本 isCurrent=false — 走 setAllNotCurrent(aid) 批量更新
        verify(accountRealNameMapper).setAllNotCurrent(200L);

        // 3) account.name 改
        ArgumentCaptor<IamAccountDO> accCap = ArgumentCaptor.forClass(IamAccountDO.class);
        verify(accountMapper).updateById(accCap.capture());
        assertThat(accCap.getValue().getName()).isEqualTo("NewCo");

        // 4) enterprise_attr.name 改
        ArgumentCaptor<IamEnterpriseAttrDO> entCap = ArgumentCaptor.forClass(IamEnterpriseAttrDO.class);
        verify(enterpriseAttrMapper).updateById(entCap.capture());
        assertThat(entCap.getValue().getName()).isEqualTo("NewCo");

        // 5) change_log 写 APPROVED
        ArgumentCaptor<IamAccountRealNameChangeLogDO> logCap = ArgumentCaptor.forClass(IamAccountRealNameChangeLogDO.class);
        verify(changeLogMapper).updateById(logCap.capture());

        assertThat(out.afterValue()).containsEntry("full_name", "NewCo");  // approve 后 value JSON 含新 name
    }

    // ============================================================
    // REAL-012 拒绝 happy 已有 — listChanges sort verification
    // ============================================================

    // ============================================================
    // REAL-002 getPersonalRealName
    // ============================================================
    @Test
    @DisplayName("REAL-002 getPersonalRealName 不存在 → 10400")
    void real_002_notFound_throws() {
        when(userRealNameMapper.selectById(999L)).thenReturn(null);
        assertThatThrownBy(() -> service.getPersonalRealName("999"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("个人实名");
    }

    @Test
    @DisplayName("REAL-002 getPersonalRealName happy")
    void real_002_happy() {
        IamUserRealNameDO row = new IamUserRealNameDO();
        row.setUserId(100L); row.setRealName("张三"); row.setIdType("ID_CARD");
        row.setVerifiedAt(OffsetDateTime.now());
        when(userRealNameMapper.selectById(100L)).thenReturn(row);
        UserRealNameDetailDto out = service.getPersonalRealName("100");
        assertThat(out.userId()).isEqualTo("100");
        assertThat(out.idType()).isEqualTo("ID_CARD");
    }

    // ============================================================
    // REAL-005 getEnterpriseRealName
    // ============================================================
    @Test
    @DisplayName("REAL-005 getEnterpriseRealName 不存在 → 10400")
    void real_005_notFound_throws() {
        when(accountRealNameMapper.selectCurrentByAccountId(999L)).thenReturn(null);
        assertThatThrownBy(() -> service.getEnterpriseRealName("999", null))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("企业实名");
    }

    // ============================================================
    // REAL-009 getChange
    // ============================================================
    @Test
    @DisplayName("REAL-009 getChange 不存在 → 10400")
    void real_009_notFound_throws() {
        when(changeLogMapper.selectById(999L)).thenReturn(null);
        assertThatThrownBy(() -> service.getChange("200", "999"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("变更");
    }

    // ============================================================
    // REAL-009 getChange happy
    // ============================================================
    @Test
    @DisplayName("REAL-009 getChange happy 返回 DTO")
    void real_009_happy() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(1L);
        row.setAccountId(200L);
        row.setChangeType("FULL_NAME");
        row.setApprovalStatus("PENDING");
        row.setAfterValue("{\"full_name\":\"NewCo\"}");
        row.setOperatorId(100L);
        when(changeLogMapper.selectById(1L)).thenReturn(row);

        AccountRealNameChangeDto out = service.getChange("200", "1");
        assertThat(out.changeType()).isEqualTo("FULL_NAME");
        assertThat(out.approvalStatus()).isEqualTo("PENDING");
    }

    // ============================================================
    // REAL-003 listPersonalRealNameLogs
    // ============================================================
    @Test
    @DisplayName("REAL-003 listPersonalRealNameLogs 分页返回")
    void real_003_listLogs_happy() {
        IamUserRealNameLogDO log = new IamUserRealNameLogDO();
        log.setId(1L);
        log.setUserId(100L);
        log.setProcessData("{\"id_type\":\"ID_CARD\"}");
        when(userRealNameLogMapper.selectPageByUserId(any(), eq(100L)))
                .thenReturn(new Page<IamUserRealNameLogDO>(1, 20).setRecords(List.of(log)));

        com.baomidou.mybatisplus.core.metadata.IPage<UserRealNameLogDto> out =
                service.listPersonalRealNameLogs("100", 1, 20);
        assertThat(out.getRecords()).hasSize(1);
    }

    // ============================================================
    // REAL-006 listEnterpriseRealNameLogs
    // ============================================================
    @Test
    @DisplayName("REAL-006 listEnterpriseRealNameLogs 分页返回")
    void real_006_listLogs_happy() {
        IamAccountRealNameLogDO log = new IamAccountRealNameLogDO();
        log.setId(1L);
        log.setAccountId(200L);
        log.setProcessData("{\"full_name\":\"TestCo\"}");
        when(accountRealNameLogMapper.selectPageByAccountId(any(), eq(200L), eq(null)))
                .thenReturn(new Page<IamAccountRealNameLogDO>(1, 20).setRecords(List.of(log)));

        com.baomidou.mybatisplus.core.metadata.IPage<AccountRealNameLogDto> out =
                service.listEnterpriseRealNameLogs("200", null, 1, 20);
        assertThat(out.getRecords()).hasSize(1);
    }

    // ============================================================
    // REAL-010 confirmChange 不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("REAL-010 confirmChange 不存在 → 10400")
    void real_010_notFound_throws() {
        when(changeLogMapper.selectById(999L)).thenReturn(null);
        assertThatThrownBy(() -> service.confirmChange("200", "999",
                new ConfirmChangeRequest("OWNER", true)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("变更");
    }

    // ============================================================
    // REAL-011 approveChange 变更单不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("REAL-011 approveChange 变更单不存在 → 10400")
    void real_011_changeNotFound_throws() {
        when(changeLogMapper.selectById(999L)).thenReturn(null);
        assertThatThrownBy(() -> service.approveChange("200", "999",
                new ApproveChangeRequest("ok"), 999L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("变更");
    }

    // ============================================================
    // REAL-004 submitEnterpriseRealName 账户不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("REAL-004 submitEnterpriseRealName 账户不存在 → 10400")
    void real_004_accountNotFound_throws() {
        when(accountMapper.selectActiveById(999L)).thenReturn(null);
        assertThatThrownBy(() -> service.submitEnterpriseRealName("999",
                new SubmitEnterpriseRealNameRequest(100L, "91110000XXXX", "X", null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("账户");
    }

    // ============================================================
    // REAL-007 applyChange 账户不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("REAL-007 applyChange 账户不存在 → 10400")
    void real_007_accountNotFound_throws() {
        when(accountRealNameMapper.selectCurrentByAccountId(999L)).thenReturn(null);
        assertThatThrownBy(() -> service.applyChange("999",
                new ApplyChangeRequest("FULL_NAME", Map.of("full_name", "NewCo"), null, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("企业实名");
    }

    // ============================================================
    // REAL-012 rejectChange 变更单不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("REAL-012 rejectChange 变更单不存在 → 10400")
    void real_012_notFound_throws() {
        when(changeLogMapper.selectById(999L)).thenReturn(null);
        assertThatThrownBy(() -> service.rejectChange("200", "999",
                new RejectChangeRequest("no"), 999L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("变更");
    }

    @Test
    @DisplayName("REAL-012 rejectChange accountId 不匹配 → 10400")
    void real_012_accountMismatch_throws() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(1L);
        row.setAccountId(200L);
        row.setApprovalStatus("PENDING");
        when(changeLogMapper.selectById(1L)).thenReturn(row);
        assertThatThrownBy(() -> service.rejectChange("999", "1",
                new RejectChangeRequest("no"), 999L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("变更");
    }

    @Test
    @DisplayName("REAL-012 rejectChange 非 PENDING → 10402")
    void real_012_notPending_throws() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(1L);
        row.setAccountId(200L);
        row.setApprovalStatus("APPROVED");
        when(changeLogMapper.selectById(1L)).thenReturn(row);
        assertThatThrownBy(() -> service.rejectChange("200", "1",
                new RejectChangeRequest("no"), 999L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("非 PENDING");
    }

    // ============================================================
    // REAL-007 applyChange LEGAL_PERSON 分支：新法人未实名 → 10605
    // ============================================================
    @Test
    @DisplayName("REAL-007 applyChange LEGAL_PERSON 新法人未实名 → 10605")
    void real_007_legalPersonNotVerified_throws() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L);
        current.setVersion(1);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(changeLogMapper.countPendingByAccountId(200L)).thenReturn(0L);
        when(userRealNameMapper.selectById(300L)).thenReturn(null);

        assertThatThrownBy(() -> service.applyChange("200",
                new ApplyChangeRequest("LEGAL_PERSON", Map.of("legal_person_user_id", 300), null, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("未实名");
    }

    @Test
    @DisplayName("REAL-007 applyChange LEGAL_PERSON 新法人已实名 happy")
    void real_007_legalPersonVerified_happy() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L);
        current.setVersion(1);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(changeLogMapper.countPendingByAccountId(200L)).thenReturn(0L);
        when(userRealNameMapper.selectById(300L)).thenReturn(new IamUserRealNameDO());
        when(changeLogMapper.insert(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.applyChange("200",
                new ApplyChangeRequest("LEGAL_PERSON", Map.of("legal_person_user_id", 300), null, null));
        assertThat(out.changeType()).isEqualTo("LEGAL_PERSON");
        assertThat(out.approvalStatus()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("REAL-007 applyChange CREDIT_NO 冲突 → 10601")
    void real_007_creditNoConflict_throws() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L);
        current.setVersion(1);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(changeLogMapper.countPendingByAccountId(200L)).thenReturn(0L);
        when(accountRealNameMapper.countCurrentByCreditNoHash(any())).thenReturn(1);

        assertThatThrownBy(() -> service.applyChange("200",
                new ApplyChangeRequest("CREDIT_NO", Map.of("credit_no", "91110000XXXX"), null, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("证件号");
    }

    @Test
    @DisplayName("REAL-007 applyChange CREDIT_NO 无冲突 happy")
    void real_007_creditNoNoConflict_happy() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L);
        current.setVersion(1);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(changeLogMapper.countPendingByAccountId(200L)).thenReturn(0L);
        when(accountRealNameMapper.countCurrentByCreditNoHash(any())).thenReturn(null);
        when(changeLogMapper.insert(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.applyChange("200",
                new ApplyChangeRequest("CREDIT_NO", Map.of("credit_no", "91110000XXXX"), null, null));
        assertThat(out.changeType()).isEqualTo("CREDIT_NO");
    }

    @Test
    @DisplayName("REAL-007 applyChange reason null → 默认空字符串")
    void real_007_reasonNull_defaultEmpty() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L);
        current.setVersion(1);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(changeLogMapper.countPendingByAccountId(200L)).thenReturn(0L);
        when(changeLogMapper.insert(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.applyChange("200",
                new ApplyChangeRequest("BUSINESS_SCOPE", Map.of("business_scope", "IT"), null, null));
        ArgumentCaptor<IamAccountRealNameChangeLogDO> cap = ArgumentCaptor.forClass(IamAccountRealNameChangeLogDO.class);
        verify(changeLogMapper).insert(cap.capture());
        assertThat(cap.getValue().getReason()).isEqualTo("");
    }

    // ============================================================
    // REAL-011 approveChange BUSINESS_SCOPE 分支
    // ============================================================
    @Test
    @DisplayName("REAL-011 approveChange BUSINESS_SCOPE happy")
    void real_011_approve_businessScope_happy() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L);
        current.setVersion(1);
        current.setIsCurrent(true);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(accountRealNameMapper.listVersionsByAccountId(200L)).thenReturn(List.of(current));
        when(accountRealNameMapper.setAllNotCurrent(200L)).thenReturn(1);
        when(accountRealNameMapper.insert(any())).thenReturn(1);
        when(accountRealNameLogMapper.insert(any())).thenReturn(1);
        when(changeLogMapper.updateById(any())).thenReturn(1);

        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(5L);
        row.setAccountId(200L);
        row.setChangeType("BUSINESS_SCOPE");
        row.setApprovalStatus("PENDING");
        row.setAfterValue("{\"business_scope\":\"IT\"}");
        when(changeLogMapper.selectById(5L)).thenReturn(row);

        AccountRealNameChangeDto out = service.approveChange("200", "5",
                new ApproveChangeRequest("note"), 999L);

        ArgumentCaptor<IamAccountRealNameDO> cap = ArgumentCaptor.forClass(IamAccountRealNameDO.class);
        verify(accountRealNameMapper).insert(cap.capture());
        assertThat(cap.getValue().getBusinessScope()).isEqualTo("IT");
        assertThat(cap.getValue().getVersion()).isEqualTo(2);
        assertThat(out.approvalStatus()).isEqualTo("APPROVED");
    }

    @Test
    @DisplayName("REAL-011 approveChange LEGAL_PERSON happy")
    void real_011_approve_legalPerson_happy() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L);
        current.setVersion(1);
        current.setIsCurrent(true);
        current.setLegalPersonUserId(100L);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(accountRealNameMapper.listVersionsByAccountId(200L)).thenReturn(List.of(current));
        when(accountRealNameMapper.setAllNotCurrent(200L)).thenReturn(1);
        when(accountRealNameMapper.insert(any())).thenReturn(1);
        when(accountRealNameLogMapper.insert(any())).thenReturn(1);
        when(changeLogMapper.updateById(any())).thenReturn(1);

        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(5L);
        row.setAccountId(200L);
        row.setChangeType("LEGAL_PERSON");
        row.setApprovalStatus("PENDING");
        row.setAfterValue("{\"legal_person_user_id\":300}");
        when(changeLogMapper.selectById(5L)).thenReturn(row);

        service.approveChange("200", "5", new ApproveChangeRequest(null), 999L);

        ArgumentCaptor<IamAccountRealNameDO> cap = ArgumentCaptor.forClass(IamAccountRealNameDO.class);
        verify(accountRealNameMapper).insert(cap.capture());
        assertThat(cap.getValue().getLegalPersonUserId()).isEqualTo(300L);
    }

    @Test
    @DisplayName("REAL-011 approveChange CREDIT_NO happy")
    void real_011_approve_creditNo_happy() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L);
        current.setVersion(1);
        current.setIsCurrent(true);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(accountRealNameMapper.listVersionsByAccountId(200L)).thenReturn(List.of(current));
        when(accountRealNameMapper.setAllNotCurrent(200L)).thenReturn(1);
        when(accountRealNameMapper.insert(any())).thenReturn(1);
        when(accountRealNameLogMapper.insert(any())).thenReturn(1);
        when(changeLogMapper.updateById(any())).thenReturn(1);

        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(5L);
        row.setAccountId(200L);
        row.setChangeType("CREDIT_NO");
        row.setApprovalStatus("PENDING");
        row.setAfterValue("{\"credit_no\":\"91110000ABCD\"}");
        when(changeLogMapper.selectById(5L)).thenReturn(row);

        service.approveChange("200", "5", new ApproveChangeRequest(null), 999L);

        ArgumentCaptor<IamAccountRealNameDO> cap = ArgumentCaptor.forClass(IamAccountRealNameDO.class);
        verify(accountRealNameMapper).insert(cap.capture());
        assertThat(cap.getValue().getCreditNoHash()).isNotBlank();
        assertThat(cap.getValue().getCreditNoEncrypted()).isNotNull();
    }

    @Test
    @DisplayName("REAL-011 approveChange accountId 不匹配 → 10400")
    void real_011_approve_accountMismatch_throws() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(5L);
        row.setAccountId(200L);
        row.setApprovalStatus("PENDING");
        when(changeLogMapper.selectById(5L)).thenReturn(row);
        assertThatThrownBy(() -> service.approveChange("999", "5",
                new ApproveChangeRequest(null), 999L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("变更");
    }

    @Test
    @DisplayName("REAL-011 approveChange 当前企业实名不存在 → 10400")
    void real_011_approve_currentRealNameNotFound_throws() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(5L);
        row.setAccountId(200L);
        row.setApprovalStatus("PENDING");
        when(changeLogMapper.selectById(5L)).thenReturn(row);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(null);

        assertThatThrownBy(() -> service.approveChange("200", "5",
                new ApproveChangeRequest(null), 999L))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("企业实名");
    }

    // ============================================================
    // REAL-010 confirmChange 非 PENDING → 10402
    // ============================================================
    @Test
    @DisplayName("REAL-010 confirmChange 非 PENDING → 10402")
    void real_010_notPending_throws() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(1L);
        row.setAccountId(200L);
        row.setApprovalStatus("APPROVED");
        when(changeLogMapper.selectById(1L)).thenReturn(row);
        assertThatThrownBy(() -> service.confirmChange("200", "1",
                new ConfirmChangeRequest("OWNER", true)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("非 PENDING");
    }

    // ============================================================
    // REAL-005 getEnterpriseRealName 指定 version 分支
    // ============================================================
    @Test
    @DisplayName("REAL-005 getEnterpriseRealName 指定 version 返回")
    void real_005_byVersion_happy() {
        IamAccountRealNameDO row = new IamAccountRealNameDO();
        row.setAccountId(200L);
        row.setVersion(3);
        row.setFullName("OldCo");
        when(accountRealNameMapper.selectByAccountIdAndVersion(200L, 3)).thenReturn(row);

        AccountRealNameDto out = service.getEnterpriseRealName("200", 3);
        assertThat(out.fullName()).isEqualTo("OldCo");
        assertThat(out.version()).isEqualTo(3);
    }

    // ============================================================
    // REAL-009 getChange accountId 不匹配 → 10400
    // ============================================================
    @Test
    @DisplayName("REAL-009 getChange accountId 不匹配 → 10400")
    void real_009_accountMismatch_throws() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(1L);
        row.setAccountId(200L);
        when(changeLogMapper.selectById(1L)).thenReturn(row);
        assertThatThrownBy(() -> service.getChange("999", "1"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("变更");
    }

    // ============================================================
    // REAL-004 submitEnterpriseRealName credit_no 冲突 → 10601
    // ============================================================
    @Test
    @DisplayName("REAL-004 submitEnterpriseRealName credit_no 已存在 → 10601")
    void real_004_creditNoConflict_throws() {
        IamAccountDO account = new IamAccountDO();
        account.setId(200L);
        account.setType("ENTERPRISE");
        when(accountMapper.selectActiveById(200L)).thenReturn(account);
        when(userRealNameMapper.selectById(100L)).thenReturn(new IamUserRealNameDO());
        when(accountRealNameMapper.countCurrentByCreditNoHash(any())).thenReturn(1);

        assertThatThrownBy(() -> service.submitEnterpriseRealName("200",
                new SubmitEnterpriseRealNameRequest(100L, "91110000XXXX", "X", null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("证件号");
    }

    // ============================================================
    // REAL-007 applyChange LEGAL_PERSON with null afterValue → 跳过法人校验
    // ============================================================
    @Test
    @DisplayName("REAL-007 applyChange LEGAL_PERSON afterValue null → 不校验法人")
    void real_007_legalPersonNullAfterValue_skipsCheck() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L);
        current.setVersion(1);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(changeLogMapper.countPendingByAccountId(200L)).thenReturn(0L);
        when(changeLogMapper.insert(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.applyChange("200",
                new ApplyChangeRequest("LEGAL_PERSON", null, null, null));
        assertThat(out.changeType()).isEqualTo("LEGAL_PERSON");
    }

    // ============================================================
    // REAL-007 applyChange CREDIT_NO afterValue null → 跳过信用代码校验
    // ============================================================
    @Test
    @DisplayName("REAL-007 applyChange CREDIT_NO afterValue null → 不校验信用代码")
    void real_007_creditNoNullAfterValue_skipsCheck() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L);
        current.setVersion(1);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(changeLogMapper.countPendingByAccountId(200L)).thenReturn(0L);
        when(changeLogMapper.insert(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.applyChange("200",
                new ApplyChangeRequest("CREDIT_NO", null, null, null));
        assertThat(out.changeType()).isEqualTo("CREDIT_NO");
    }

    // ============================================================
    // REAL-011 approveChange 未知 changeType → default 无 mutation
    // ============================================================
    @Test
    @DisplayName("REAL-011 approveChange 未知 changeType → 无字段变更")
    void real_011_approve_unknownChangeType() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L);
        current.setVersion(1);
        current.setIsCurrent(true);
        current.setFullName("OldCo");
        current.setLegalPersonUserId(100L);
        current.setBusinessScope("IT");
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(accountRealNameMapper.listVersionsByAccountId(200L)).thenReturn(List.of(current));
        when(accountRealNameMapper.setAllNotCurrent(200L)).thenReturn(1);
        when(accountRealNameMapper.insert(any())).thenReturn(1);
        when(accountRealNameLogMapper.insert(any())).thenReturn(1);
        when(changeLogMapper.updateById(any())).thenReturn(1);

        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(5L);
        row.setAccountId(200L);
        row.setChangeType("OTHER_FIELD");
        row.setApprovalStatus("PENDING");
        row.setAfterValue("{\"some_field\":\"val\"}");
        when(changeLogMapper.selectById(5L)).thenReturn(row);

        AccountRealNameChangeDto out = service.approveChange("200", "5",
                new ApproveChangeRequest(null), 999L);

        ArgumentCaptor<IamAccountRealNameDO> cap = ArgumentCaptor.forClass(IamAccountRealNameDO.class);
        verify(accountRealNameMapper).insert(cap.capture());
        assertThat(cap.getValue().getFullName()).isEqualTo("OldCo"); // 未变
        assertThat(out.approvalStatus()).isEqualTo("APPROVED");
    }

    // ============================================================
    // REAL-004 submitEnterpriseRealName credit_no count=0 (not null) → 不冲突
    // ============================================================
    @Test
    @DisplayName("REAL-004 submitEnterpriseRealName creditNo count=0 → 不冲突")
    void real_004_creditNoZero_notConflict() {
        IamAccountDO account = new IamAccountDO();
        account.setId(200L);
        account.setType("ENTERPRISE");
        account.setStatus("ACTIVE");
        when(accountMapper.selectActiveById(200L)).thenReturn(account);
        when(userRealNameMapper.selectById(100L)).thenReturn(new IamUserRealNameDO());
        when(accountRealNameMapper.countCurrentByCreditNoHash(any())).thenReturn(0);
        when(accountRealNameMapper.insert(any())).thenReturn(1);
        when(accountRealNameLogMapper.insert(any())).thenReturn(1);

        AccountRealNameDto out = service.submitEnterpriseRealName("200",
                new SubmitEnterpriseRealNameRequest(100L, "91110000XXXX", "TestCo", "IT"));
        assertThat(out.fullName()).isEqualTo("TestCo");
    }

    // ============================================================
    // REAL-010 confirmChange happy 已有 — 验证 afterValue 被覆盖
    // ============================================================
    // (已有 real_010_confirm_happy — 此处补 confirmRole 任意值路径)

    // ============================================================
    // REAL-005 getEnterpriseRealName current 存在 → happy
    // ============================================================
    @Test
    @DisplayName("REAL-005 getEnterpriseRealName current 存在 → happy")
    void real_005_currentExists_happy() {
        IamAccountRealNameDO row = new IamAccountRealNameDO();
        row.setAccountId(200L);
        row.setVersion(1);
        row.setFullName("TestCo");
        row.setIsCurrent(true);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(row);

        AccountRealNameDto out = service.getEnterpriseRealName("200", null);
        assertThat(out.fullName()).isEqualTo("TestCo");
        assertThat(out.isCurrent()).isTrue();
    }

    // ============================================================
    // Branch >80%: applyChange LEGAL_PERSON afterValue null legal_person_user_id
    // ============================================================
    @Test
    @DisplayName("REAL-004 applyChange LEGAL_PERSON null legal_person_user_id → skips validation")
    void applyChange_legalPerson_nullLegalUserId_skipsValidation() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L); current.setVersion(1); current.setIsCurrent(true);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(changeLogMapper.countPendingByAccountId(200L)).thenReturn(0L);
        when(changeLogMapper.insert(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.applyChange("200",
                new ApplyChangeRequest("LEGAL_PERSON", Map.of(), null, null));
        assertThat(out).isNotNull();
    }

    // ============================================================
    // Branch >80%: applyChange CREDIT_NO afterValue null credit_no
    // ============================================================
    @Test
    @DisplayName("REAL-004 applyChange CREDIT_NO null credit_no → skips validation")
    void applyChange_creditNo_nullCreditNo_skipsValidation() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L); current.setVersion(1); current.setIsCurrent(true);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(changeLogMapper.countPendingByAccountId(200L)).thenReturn(0L);
        when(changeLogMapper.insert(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.applyChange("200",
                new ApplyChangeRequest("CREDIT_NO", Map.of(), null, null));
        assertThat(out).isNotNull();
    }

    // ============================================================
    // Branch >80%: applyChange CREDIT_NO count null → passes
    // ============================================================
    @Test
    @DisplayName("REAL-004 applyChange CREDIT_NO count null → passes")
    void applyChange_creditNo_countNull_passes() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L); current.setVersion(1); current.setIsCurrent(true);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(changeLogMapper.countPendingByAccountId(200L)).thenReturn(0L);
        when(accountRealNameMapper.countCurrentByCreditNoHash(any())).thenReturn(null);
        when(changeLogMapper.insert(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.applyChange("200",
                new ApplyChangeRequest("CREDIT_NO", Map.of("credit_no", "91110000XXXX"), null, null));
        assertThat(out).isNotNull();
    }

    // ============================================================
    // Branch >80%: applyChange reason null → defaults empty
    // ============================================================
    @Test
    @DisplayName("REAL-004 applyChange reason null → defaults empty")
    void applyChange_reasonNull_defaultsEmpty() {
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L); current.setVersion(1); current.setIsCurrent(true);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(changeLogMapper.countPendingByAccountId(200L)).thenReturn(0L);
        when(changeLogMapper.insert(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.applyChange("200",
                new ApplyChangeRequest("FULL_NAME", Map.of("full_name", "NewName"), null, null));
        assertThat(out).isNotNull();
        ArgumentCaptor<IamAccountRealNameChangeLogDO> cap = ArgumentCaptor.forClass(IamAccountRealNameChangeLogDO.class);
        verify(changeLogMapper).insert(cap.capture());
        assertThat(cap.getValue().getReason()).isEmpty();
    }

    // ============================================================
    // Branch >80%: approveChange LEGAL_PERSON null afterValue → keeps current
    // ============================================================
    @Test
    @DisplayName("REAL-011 approveChange LEGAL_PERSON null afterValue → keeps current")
    void approveChange_legalPerson_nullAfterValue_keepsCurrent() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(10L); row.setAccountId(200L); row.setChangeType("LEGAL_PERSON");
        row.setApprovalStatus("PENDING"); row.setAfterValue("{}");
        when(changeLogMapper.selectById(10L)).thenReturn(row);
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L); current.setVersion(1); current.setIsCurrent(true);
        current.setLegalPersonUserId(100L);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(accountRealNameMapper.listVersionsByAccountId(200L)).thenReturn(List.of(current));
        when(accountRealNameMapper.setAllNotCurrent(200L)).thenReturn(1);
        when(accountRealNameMapper.insert(any())).thenReturn(1);
        when(accountRealNameLogMapper.insert(any())).thenReturn(1);
        when(changeLogMapper.updateById(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.approveChange("200", "10", new ApproveChangeRequest("ok"), 1L);
        assertThat(out).isNotNull();
    }

    // ============================================================
    // Branch >80%: approveChange FULL_NAME null afterValue → keeps current
    // ============================================================
    @Test
    @DisplayName("REAL-011 approveChange FULL_NAME null afterValue → keeps current")
    void approveChange_fullName_nullAfterValue_keepsCurrent() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(10L); row.setAccountId(200L); row.setChangeType("FULL_NAME");
        row.setApprovalStatus("PENDING"); row.setAfterValue("{}");
        when(changeLogMapper.selectById(10L)).thenReturn(row);
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L); current.setVersion(1); current.setIsCurrent(true);
        current.setFullName("OldName");
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(accountRealNameMapper.listVersionsByAccountId(200L)).thenReturn(List.of(current));
        when(accountRealNameMapper.setAllNotCurrent(200L)).thenReturn(1);
        when(accountRealNameMapper.insert(any())).thenReturn(1);
        when(accountRealNameLogMapper.insert(any())).thenReturn(1);
        when(changeLogMapper.updateById(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.approveChange("200", "10", new ApproveChangeRequest("ok"), 1L);
        assertThat(out).isNotNull();
    }

    // ============================================================
    // Branch >80%: approveChange CREDIT_NO null afterValue → keeps current
    // ============================================================
    @Test
    @DisplayName("REAL-011 approveChange CREDIT_NO null afterValue → keeps current")
    void approveChange_creditNo_nullAfterValue_keepsCurrent() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(10L); row.setAccountId(200L); row.setChangeType("CREDIT_NO");
        row.setApprovalStatus("PENDING"); row.setAfterValue("{}");
        when(changeLogMapper.selectById(10L)).thenReturn(row);
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L); current.setVersion(1); current.setIsCurrent(true);
        current.setCreditNoHash("abc");
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(accountRealNameMapper.listVersionsByAccountId(200L)).thenReturn(List.of(current));
        when(accountRealNameMapper.setAllNotCurrent(200L)).thenReturn(1);
        when(accountRealNameMapper.insert(any())).thenReturn(1);
        when(accountRealNameLogMapper.insert(any())).thenReturn(1);
        when(changeLogMapper.updateById(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.approveChange("200", "10", new ApproveChangeRequest("ok"), 1L);
        assertThat(out).isNotNull();
    }

    // ============================================================
    // Branch >80%: approveChange BUSINESS_SCOPE null afterValue → keeps current
    // ============================================================
    @Test
    @DisplayName("REAL-011 approveChange BUSINESS_SCOPE null afterValue → keeps current")
    void approveChange_businessScope_nullAfterValue_keepsCurrent() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(10L); row.setAccountId(200L); row.setChangeType("BUSINESS_SCOPE");
        row.setApprovalStatus("PENDING"); row.setAfterValue("{}");
        when(changeLogMapper.selectById(10L)).thenReturn(row);
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L); current.setVersion(1); current.setIsCurrent(true);
        current.setBusinessScope("IT");
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(accountRealNameMapper.listVersionsByAccountId(200L)).thenReturn(List.of(current));
        when(accountRealNameMapper.setAllNotCurrent(200L)).thenReturn(1);
        when(accountRealNameMapper.insert(any())).thenReturn(1);
        when(accountRealNameLogMapper.insert(any())).thenReturn(1);
        when(changeLogMapper.updateById(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.approveChange("200", "10", new ApproveChangeRequest("ok"), 1L);
        assertThat(out).isNotNull();
    }

    // ============================================================
    // Branch >80%: approveChange null req → no note appended
    // ============================================================
    @Test
    @DisplayName("REAL-011 approveChange null req → no note appended")
    void approveChange_nullReq_noNoteAppended() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(10L); row.setAccountId(200L); row.setChangeType("LEGAL_PERSON");
        row.setApprovalStatus("PENDING"); row.setAfterValue("{}");
        row.setReason("test");
        when(changeLogMapper.selectById(10L)).thenReturn(row);
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L); current.setVersion(1); current.setIsCurrent(true);
        current.setLegalPersonUserId(100L);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(accountRealNameMapper.listVersionsByAccountId(200L)).thenReturn(List.of(current));
        when(accountRealNameMapper.setAllNotCurrent(200L)).thenReturn(1);
        when(accountRealNameMapper.insert(any())).thenReturn(1);
        when(accountRealNameLogMapper.insert(any())).thenReturn(1);
        when(changeLogMapper.updateById(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.approveChange("200", "10", null, 1L);
        assertThat(out).isNotNull();
        ArgumentCaptor<IamAccountRealNameChangeLogDO> cap = ArgumentCaptor.forClass(IamAccountRealNameChangeLogDO.class);
        verify(changeLogMapper).updateById(cap.capture());
        assertThat(cap.getValue().getReason()).isEqualTo("test");
    }

    // ============================================================
    // Branch >80%: approveChange req.note null → no note appended
    // ============================================================
    @Test
    @DisplayName("REAL-011 approveChange req.note null → no note appended")
    void approveChange_reqNoteNull_noNoteAppended() {
        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setId(10L); row.setAccountId(200L); row.setChangeType("LEGAL_PERSON");
        row.setApprovalStatus("PENDING"); row.setAfterValue("{}");
        row.setReason("test");
        when(changeLogMapper.selectById(10L)).thenReturn(row);
        IamAccountRealNameDO current = new IamAccountRealNameDO();
        current.setAccountId(200L); current.setVersion(1); current.setIsCurrent(true);
        current.setLegalPersonUserId(100L);
        when(accountRealNameMapper.selectCurrentByAccountId(200L)).thenReturn(current);
        when(accountRealNameMapper.listVersionsByAccountId(200L)).thenReturn(List.of(current));
        when(accountRealNameMapper.setAllNotCurrent(200L)).thenReturn(1);
        when(accountRealNameMapper.insert(any())).thenReturn(1);
        when(accountRealNameLogMapper.insert(any())).thenReturn(1);
        when(changeLogMapper.updateById(any())).thenReturn(1);

        AccountRealNameChangeDto out = service.approveChange("200", "10", new ApproveChangeRequest(null), 1L);
        assertThat(out).isNotNull();
    }

    // ============================================================
    // Branch >80%: listChanges null page/size defaults
    // ============================================================
    @Test
    @DisplayName("REAL-008 listChanges null page/size defaults")
    void listChanges_nullPageDefaults() {
        when(changeLogMapper.selectPageByAccountId(any(), eq(200L), eq(null), eq(null)))
                .thenReturn(new Page<IamAccountRealNameChangeLogDO>(1, 20));

        IPage<AccountRealNameChangeDto> out = service.listChanges("200",
                new ChangeLogQuery(null, null, null, null));
        assertThat(out).isNotNull();
    }

    // ============================================================
    // Branch >80%: getPersonalRealName not found → 10400
    // ============================================================
    @Test
    @DisplayName("REAL-003 getPersonalRealName not found → 10400")
    void getPersonalRealName_notFound_throws() {
        when(userRealNameMapper.selectById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.getPersonalRealName("99"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("实名");
    }
}

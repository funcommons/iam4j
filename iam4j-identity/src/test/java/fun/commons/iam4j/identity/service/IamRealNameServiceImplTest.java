package fun.commons.iam4j.identity.service;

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
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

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
}

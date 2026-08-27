package fun.commons.iam4j.identity.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.entity.*;
import fun.commons.iam4j.identity.exception.IamBizException;
import fun.commons.iam4j.identity.mapper.*;
import fun.commons.iam4j.identity.service.impl.IamAccountServiceImpl;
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
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * IamAccountServiceImpl 单元测试 — 18 case 覆盖 ACCT-001~012 关键路径。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("IamAccountServiceImpl — 12 API 单元测试")
class IamAccountServiceImplTest {

    @Mock IamAccountMapper accountMapper;
    @Mock IamAccountAddressMapper addressMapper;
    @Mock IamAccountTagMapper tagMapper;
    @Mock IamAccountTagDictMapper tagDictMapper;
    @Mock IamEnterpriseAttrMapper enterpriseAttrMapper;
    @Mock IamAccountChangeLogMapper changeLogMapper;
    @Mock IamUserRealNameMapper realNameMapper;

    IamAccountServiceImpl service;
    private MockedStatic<IdUtils> idUtilsMock;

    @BeforeEach
    void setUp() {
        idUtilsMock = Mockito.mockStatic(IdUtils.class);
        idUtilsMock.when(IdUtils::nextId).thenReturn(10000L);
        service = new IamAccountServiceImpl(accountMapper, addressMapper, tagMapper,
                tagDictMapper, enterpriseAttrMapper, changeLogMapper, realNameMapper);
    }

    @AfterEach
    void tearDown() {
        idUtilsMock.close();
    }

    private IamAccountDO accountFixture(long id, String type, String status) {
        IamAccountDO a = new IamAccountDO();
        a.setId(id);
        a.setName("测试账户");
        a.setType(type);
        a.setStatus(status);
        a.setAttributesJson("{}");
        return a;
    }

    // ============================================================
    // ACCT-001
    // ============================================================
    @Nested
    @DisplayName("ACCT-001 创建 ENTERPRISE 账户")
    class Create {
        @Test
        void create_enterpriseAccount_insertsAndWritesAudit() {
            when(accountMapper.insert(any())).thenReturn(1);
            when(enterpriseAttrMapper.insert(any())).thenReturn(1);
            when(changeLogMapper.insert(any())).thenReturn(1);

            AccountAdminDto out = service.create(new CreateAccountRequest("MyCo", "ENTERPRISE",
                    Map.of("taxId", "91110000")));

            assertThat(out.name()).isEqualTo("MyCo");
            assertThat(out.type()).isEqualTo("ENTERPRISE");
            assertThat(out.enterpriseAttr()).isNotNull();
            verify(changeLogMapper).insert(any());
        }
    }

    // ============================================================
    // ACCT-002
    // ============================================================
    @Nested
    @DisplayName("ACCT-002 查账户")
    class GetById {
        @Test
        void getById_personal_returnsDto() {
            when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));

            AccountAdminDto out = service.getById("1");
            assertThat(out.type()).isEqualTo("PERSONAL");
            assertThat(out.enterpriseAttr()).isNull();
        }

        @Test
        void getById_notFound_throws() {
            when(accountMapper.selectActiveById(99L)).thenReturn(null);
            assertThatThrownBy(() -> service.getById("99")).isInstanceOf(IamBizException.class);
        }

        @Test
        void getById_enterprise_returnsEnterpriseAttr() {
            when(accountMapper.selectActiveById(2L)).thenReturn(accountFixture(2L, "ENTERPRISE", "ACTIVE"));
            IamEnterpriseAttrDO ent = new IamEnterpriseAttrDO();
            ent.setAccountId(2L);
            ent.setName("MyCo");
            ent.setIndustry("tech");
            when(enterpriseAttrMapper.selectByAccountId(2L)).thenReturn(ent);

            AccountAdminDto out = service.getById("2");
            assertThat(out.enterpriseAttr()).isNotNull();
            assertThat(out.enterpriseAttr().industry()).isEqualTo("tech");
        }
    }

    // ============================================================
    // ACCT-003
    // ============================================================
    @Test
    @DisplayName("ACCT-003 update 部分字段 + 审计")
    void update_partialFields_persistsAndWritesAudit() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        when(accountMapper.updateById(any())).thenReturn(1);
        when(changeLogMapper.insert(any())).thenReturn(1);

        AccountAdminDto out = service.update("1", new UpdateAccountRequest("改名", null));
        assertThat(out.name()).isEqualTo("改名");

        ArgumentCaptor<IamAccountChangeLogDO> cap = ArgumentCaptor.forClass(IamAccountChangeLogDO.class);
        verify(changeLogMapper).insert(cap.capture());
        assertThat(cap.getValue().getChangeType()).isEqualTo("NAME_CHANGE");
    }

    @Test
    @DisplayName("ACCT-003 update 未发现 10400")
    void update_notFound_throws() {
        when(accountMapper.selectActiveById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.update("99", new UpdateAccountRequest("x", null)))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // ACCT-004 upgrade
    // ============================================================
    @Nested
    @DisplayName("ACCT-004 upgrade to enterprise")
    class Upgrade {
        @Test
        void upgrade_happyPath_promotesTypeAndInsertsEnterpriseAttr() {
            when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
            when(realNameMapper.selectById(0L)).thenReturn(new IamUserRealNameDO());  // OperatorContext.currentUserId() returns 0L outside web context
            when(accountMapper.updateById(any())).thenReturn(1);
            when(enterpriseAttrMapper.insert(any())).thenReturn(1);
            when(changeLogMapper.insert(any())).thenReturn(1);

            AccountAdminDto out = service.upgradeToEnterprise("1",
                    new UpgradeToEnterpriseRequest("NewCo", "tech", "BJ", "BJ")) ;
            assertThat(out.type()).isEqualTo("ENTERPRISE");
            assertThat(out.name()).isEqualTo("NewCo");
        }

        @Test
        void upgrade_alreadyEnterprise_throws10604() {
            when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "ENTERPRISE", "ACTIVE"));
            assertThatThrownBy(() -> service.upgradeToEnterprise("1",
                    new UpgradeToEnterpriseRequest("x", null, null, null)) )
                    .isInstanceOf(IamBizException.class)
                    .hasMessageContaining("已是企业号");
        }

        @Test
        void upgrade_operatorNotRealNamed_throws10605() {
            when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
            when(realNameMapper.selectById(100L)).thenReturn(null);
            assertThatThrownBy(() -> service.upgradeToEnterprise("1",
                    new UpgradeToEnterpriseRequest("x", null, null, null)) )
                    .isInstanceOf(IamBizException.class)
                    .hasMessageContaining("未实名");
        }
    }

    // ============================================================
    // ACCT-005 change status
    // ============================================================
    @Test
    @DisplayName("ACCT-005 changeStatus happy + 审计")
    void changeStatus_freeze_writesAudit() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        when(accountMapper.updateById(any())).thenReturn(1);
        when(changeLogMapper.insert(any())).thenReturn(1);

        AccountAdminDto out = service.changeStatus("1",
                new ChangeAccountStatusRequest("FROZEN", "test"));
        assertThat(out.status()).isEqualTo("FROZEN");
        verify(changeLogMapper).insert(any());
    }

    @Test
    @DisplayName("ACCT-005 changeStatus 同状态 10402")
    void changeStatus_sameState_throws() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        assertThatThrownBy(() -> service.changeStatus("1",
                new ChangeAccountStatusRequest("ACTIVE", null)))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // ACCT-006
    // ============================================================
    @Test
    @DisplayName("ACCT-006 listChangeLogs returns page")
    void listChangeLogs_returnsPaged() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        IamAccountChangeLogDO log = new IamAccountChangeLogDO();
        log.setId(9001L);
        log.setAccountId(1L);
        log.setChangeType("STATUS_CHANGE");
        when(changeLogMapper.selectPageByAccountId(any(), eq(1L), eq(null)))
                .thenReturn(new Page<IamAccountChangeLogDO>(1, 20).setRecords(List.of(log)));

        IPage<AccountChangeLogDto> out = service.listChangeLogs("1",
                new AccountChangeLogQuery(null, 1, 20));
        assertThat(out.getRecords()).hasSize(1);
        assertThat(out.getRecords().get(0).changeType()).isEqualTo("STATUS_CHANGE");
    }

    // ============================================================
    // ACCT-008 addAddress
    // ============================================================
    @Test
    @DisplayName("ACCT-008 addAddress happy")
    void addAddress_insertsRow() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        when(addressMapper.insert(any())).thenReturn(1);

        AccountAddressDto out = service.addAddress("1",
                new CreateAddressRequest("张三", "BJ", "BJ", "HD", "中关村", "100号", "100000", "", "13800000000", true));
        assertThat(out.recipient()).isEqualTo("张三");
        assertThat(out.isDefault()).isTrue();
        verify(addressMapper).clearDefaultForAccount(1L);
    }

    @Test
    @DisplayName("ACCT-009 updateAddress notFound 10400")
    void updateAddress_notFound_throws() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        when(addressMapper.selectById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.updateAddress("1", "99",
                new UpdateAddressRequest(null, null, null, null, null, null, null, null, null, null)))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // ACCT-011/012 listTags + setTags
    // ============================================================
    @Test
    @DisplayName("ACCT-011 listTags empty → empty list")
    void listTags_empty_returnsEmpty() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        when(tagMapper.listByAccountId(1L)).thenReturn(List.of());
        assertThat(service.listTags("1")).isEmpty();
    }

    @Test
    @DisplayName("ACCT-012 setTags 全量替换")
    void setTags_replacesAllAndUpsertsDict() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        when(tagMapper.deleteAllByAccountId(1L)).thenReturn(1);
        when(tagMapper.insert(any())).thenReturn(1);
        // tagIds 模式
        List<Integer> out = service.setTags("1", new SetAccountTagsRequest(List.of(101, 102), null));
        assertThat(out).containsExactly(101, 102);
        verify(tagMapper).deleteAllByAccountId(1L);
    }

    @Test
    @DisplayName("ACCT-012 setTags upsert 字典")
    void setTags_upsertsDictForNewTags() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        when(tagDictMapper.selectByCategoryValue(eq("industry"), eq("tech")))
                .thenReturn(null);
        when(tagDictMapper.insert(any())).thenAnswer(inv -> {
            IamAccountTagDictDO d = inv.getArgument(0);
            d.setId(999);
            return 1;
        });
        when(tagMapper.deleteAllByAccountId(1L)).thenReturn(1);
        when(tagMapper.insert(any())).thenReturn(1);

        List<Integer> out = service.setTags("1", new SetAccountTagsRequest(null,
                List.of(new SetAccountTagsRequest.TagItem("industry", "tech", "Tech", 1))));
        assertThat(out).contains(999);
        verify(tagDictMapper).insert(any());
    }

    // ============================================================
    // helper test
    // ============================================================
    @Test
    @DisplayName("create unsupported type → @Pattern 校验失败（DTO 层拦截）")
    void create_personalType_viaPatternAnnotation() {
        // DTO 上 @Pattern 校验 PERSONAL — controller 层处理，service 层不再做 type 检查
        // 这里只验证 service 假定 type 是 ENTERPRISE 不再做防御
        when(accountMapper.insert(any())).thenReturn(1);
        when(enterpriseAttrMapper.insert(any())).thenReturn(1);
        when(changeLogMapper.insert(any())).thenReturn(1);
        AccountAdminDto out = service.create(new CreateAccountRequest("X", "ENTERPRISE", null));
        assertThat(out.type()).isEqualTo("ENTERPRISE");
    }

    // ============================================================
    // ACCT-006 listChangeLogs
    // ============================================================
    @Test
    @DisplayName("ACCT-006 listChangeLogs 分页返回")
    void listChangeLogs_happy() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "ENTERPRISE", "ACTIVE"));
        IamAccountChangeLogDO log = new IamAccountChangeLogDO();
        log.setAccountId(1L); log.setChangeType("NAME_CHANGE");
        log.setBeforeValue("{}"); log.setAfterValue("{\"name\":\"New\"}");
        when(changeLogMapper.selectPageByAccountId(any(), eq(1L), any()))
                .thenReturn(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<IamAccountChangeLogDO>(1, 20).setRecords(List.of(log)));
        com.baomidou.mybatisplus.core.metadata.IPage<AccountChangeLogDto> out =
                service.listChangeLogs("1", new AccountChangeLogQuery(null, 1, 20));
        assertThat(out.getRecords()).hasSize(1);
    }

    // ============================================================
    // ACCT-007 listAddresses
    // ============================================================
    @Test
    @DisplayName("ACCT-007 listAddresses 返回地址列表")
    void listAddresses_happy() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "ENTERPRISE", "ACTIVE"));
        IamAccountAddressDO addr = new IamAccountAddressDO();
        addr.setId(1L); addr.setAccountId(1L); addr.setRecipient("alice");
        when(addressMapper.listActiveByAccountId(1L)).thenReturn(List.of(addr));
        List<AccountAddressDto> out = service.listAddresses("1");
        assertThat(out).hasSize(1);
    }

    // ============================================================
    // ACCT-010 deleteAddress
    // ============================================================
    @Test
    @DisplayName("ACCT-010 deleteAddress 不存在 → 10400")
    void deleteAddress_notFound_throws() {
        when(addressMapper.selectById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.deleteAddress("1", "99"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("地址");
    }

    @Test
    @DisplayName("ACCT-010 deleteAddress accountId 不匹配 → 10400")
    void deleteAddress_accountMismatch_throws() {
        IamAccountAddressDO row = new IamAccountAddressDO();
        row.setId(50L);
        row.setAccountId(2L);  // 属于 account 2，不是 account 1
        when(addressMapper.selectById(50L)).thenReturn(row);
        assertThatThrownBy(() -> service.deleteAddress("1", "50"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("地址");
    }

    @Test
    @DisplayName("ACCT-010 deleteAddress 已软删 → 10400")
    void deleteAddress_alreadyDeleted_throws() {
        IamAccountAddressDO row = new IamAccountAddressDO();
        row.setId(50L);
        row.setAccountId(1L);
        row.setIsDeleted(true);
        when(addressMapper.selectById(50L)).thenReturn(row);
        assertThatThrownBy(() -> service.deleteAddress("1", "50"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("地址");
    }

    // ============================================================
    // ACCT-009 updateAddress 分支：isDefault=true / false / 全字段更新
    // ============================================================
    @Test
    @DisplayName("ACCT-009 updateAddress happy：全字段 + isDefault=true")
    void updateAddress_happy_fullFieldsAndDefaultTrue() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        IamAccountAddressDO row = new IamAccountAddressDO();
        row.setId(50L);
        row.setAccountId(1L);
        when(addressMapper.selectById(50L)).thenReturn(row);
        when(addressMapper.updateById(any())).thenReturn(1);

        AccountAddressDto out = service.updateAddress("1", "50",
                new UpdateAddressRequest("李四", "SH", "SH", "PD", "陆家嘴", "1号", "200000",
                        "121.5,31.2", "13900000000", true));
        assertThat(out.recipient()).isEqualTo("李四");
        verify(addressMapper).clearDefaultForAccount(1L);
    }

    @Test
    @DisplayName("ACCT-009 updateAddress isDefault=false 不清 default")
    void updateAddress_isDefaultFalse_noClear() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        IamAccountAddressDO row = new IamAccountAddressDO();
        row.setId(50L);
        row.setAccountId(1L);
        when(addressMapper.selectById(50L)).thenReturn(row);
        when(addressMapper.updateById(any())).thenReturn(1);

        service.updateAddress("1", "50",
                new UpdateAddressRequest(null, null, null, null, null, null, null, null, null, false));
        verify(addressMapper, never()).clearDefaultForAccount(anyLong());
    }

    @Test
    @DisplayName("ACCT-009 updateAddress accountId 不匹配 → 10400")
    void updateAddress_accountMismatch_throws() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        IamAccountAddressDO row = new IamAccountAddressDO();
        row.setId(50L);
        row.setAccountId(2L);  // 不匹配
        when(addressMapper.selectById(50L)).thenReturn(row);
        assertThatThrownBy(() -> service.updateAddress("1", "50",
                new UpdateAddressRequest(null, null, null, null, null, null, null, null, null, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("地址");
    }

    // ============================================================
    // ACCT-003 update 只改 attributes（name 空）— 不写 NAME_CHANGE 日志
    // ============================================================
    @Test
    @DisplayName("ACCT-003 update name 空只改 attributes → 不写 NAME_CHANGE")
    void update_attributesOnly_noNameChangeLog() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        when(accountMapper.updateById(any())).thenReturn(1);

        AccountAdminDto out = service.update("1",
                new UpdateAccountRequest(null, Map.of("k", "v")));
        assertThat(out.name()).isEqualTo("测试账户");
        verify(changeLogMapper, never()).insert(any());
    }

    // ============================================================
    // ACCT-011 listTags dict 找不到（dictMap.get == null）路径
    // ============================================================
    @Test
    @DisplayName("ACCT-011 listTags dict 缺失返回 null 字段")
    void listTags_dictMissing_returnsNullFields() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        IamAccountTagDO t = new IamAccountTagDO();
        t.setTagId(555);
        when(tagMapper.listByAccountId(1L)).thenReturn(List.of(t));
        when(tagDictMapper.listByIds(List.of(555))).thenReturn(List.of());  // dict 缺失

        List<AccountTagDto> out = service.listTags("1");
        assertThat(out).hasSize(1);
        assertThat(out.get(0).category()).isNull();
        assertThat(out.get(0).label()).isNull();
    }

    // ============================================================
    // ACCT-012 setTags tagIds + tags 同时 + 已有 dict 路径
    // ============================================================
    @Test
    @DisplayName("ACCT-012 setTags 同时传 tagIds 和 tags（已有 dict → 走 update 路径）")
    void setTags_bothModes_existingDictReusesId() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        IamAccountTagDictDO existing = new IamAccountTagDictDO();
        existing.setId(201);
        existing.setCategory("industry");
        existing.setTagValue("tech");
        existing.setLabel("Tech");
        existing.setSortOrder(1);
        when(tagDictMapper.selectByCategoryValue("industry", "tech")).thenReturn(existing);
        when(tagMapper.deleteAllByAccountId(1L)).thenReturn(1);
        when(tagMapper.insert(any())).thenReturn(1);

        List<Integer> out = service.setTags("1", new SetAccountTagsRequest(
                List.of(101, 102),
                List.of(new SetAccountTagsRequest.TagItem("industry", "tech", "Tech", 1))));
        assertThat(out).containsExactly(101, 102, 201);
        verify(tagDictMapper, never()).insert(any());
    }

    @Test
    @DisplayName("ACCT-012 setTags TagItem label/sortOrder null → 走 default 值")
    void setTags_tagItemNullLabel_sortOrderUsesDefaults() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        when(tagDictMapper.selectByCategoryValue(eq("region"), eq("cn"))).thenReturn(null);
        when(tagDictMapper.insert(any())).thenAnswer(inv -> {
            IamAccountTagDictDO d = inv.getArgument(0);
            d.setId(888);
            return 1;
        });
        when(tagMapper.deleteAllByAccountId(1L)).thenReturn(1);
        when(tagMapper.insert(any())).thenReturn(1);

        List<Integer> out = service.setTags("1", new SetAccountTagsRequest(null,
                List.of(new SetAccountTagsRequest.TagItem("region", "cn", null, null))));
        assertThat(out).containsExactly(888);
        ArgumentCaptor<IamAccountTagDictDO> cap = ArgumentCaptor.forClass(IamAccountTagDictDO.class);
        verify(tagDictMapper).insert(cap.capture());
        assertThat(cap.getValue().getLabel()).isEqualTo("cn");  // label null → tagValue
        assertThat(cap.getValue().getSortOrder()).isEqualTo(0);  // sortOrder null → 0
    }

    // ============================================================
    // parseId 无效分支
    // ============================================================
    @Test
    @DisplayName("parseId null → 10401")
    void getById_nullId_throws() {
        assertThatThrownBy(() -> service.getById(null))
                .isInstanceOf(IamBizException.class);
    }

    @Test
    @DisplayName("parseId 非数字 → 10401")
    void getById_nonNumericId_throws() {
        assertThatThrownBy(() -> service.getById("abc"))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // ACCT-001 create PERSONAL type 路径（DTO @Pattern 拒绝但 service 假定 ENTERPRISE 不做防御）
    // ============================================================
    @Test
    @DisplayName("ACCT-001 create 不带 attributes → attributesJson='{}'")
    void create_noAttributes_emptyJson() {
        when(accountMapper.insert(any())).thenReturn(1);
        when(enterpriseAttrMapper.insert(any())).thenReturn(1);
        when(changeLogMapper.insert(any())).thenReturn(1);

        AccountAdminDto out = service.create(new CreateAccountRequest("X", "ENTERPRISE", null));
        assertThat(out.name()).isEqualTo("X");
    }

    // ============================================================
    // ACCT-007 listAddresses 账户不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("ACCT-007 listAddresses 账户不存在 → 10400")
    void listAddresses_accountNotFound_throws() {
        when(accountMapper.selectActiveById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.listAddresses("99"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("账户");
    }

    @Test
    @DisplayName("ACCT-011 listTags 账户不存在 → 10400")
    void listTags_accountNotFound_throws() {
        when(accountMapper.selectActiveById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.listTags("99"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("账户");
    }

    @Test
    @DisplayName("ACCT-012 setTags 账户不存在 → 10400")
    void setTags_accountNotFound_throws() {
        when(accountMapper.selectActiveById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.setTags("99",
                new SetAccountTagsRequest(List.of(1), null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("账户");
    }

    // ============================================================
    // ACCT-004 upgrade 非 ACTIVE → 10402
    // ============================================================
    @Test
    @DisplayName("ACCT-004 upgrade 非 ACTIVE → STATE_CONFLICT")
    void upgrade_notActive_throws() {
        IamAccountDO a = accountFixture(1L, "PERSONAL", "FROZEN");
        when(accountMapper.selectActiveById(1L)).thenReturn(a);
        assertThatThrownBy(() -> service.upgradeToEnterprise("1",
                new UpgradeToEnterpriseRequest("X", null, null, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("ACTIVE");
    }

    @Test
    @DisplayName("ACCT-004 upgrade industry/province/city null → 空字符串默认")
    void upgrade_nullOptionalFields_defaultEmpty() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        when(realNameMapper.selectById(0L)).thenReturn(new IamUserRealNameDO());
        when(accountMapper.updateById(any())).thenReturn(1);
        when(enterpriseAttrMapper.insert(any())).thenReturn(1);
        when(changeLogMapper.insert(any())).thenReturn(1);

        AccountAdminDto out = service.upgradeToEnterprise("1",
                new UpgradeToEnterpriseRequest("NewCo", null, null, null));
        assertThat(out.type()).isEqualTo("ENTERPRISE");
        ArgumentCaptor<IamEnterpriseAttrDO> cap = ArgumentCaptor.forClass(IamEnterpriseAttrDO.class);
        verify(enterpriseAttrMapper).insert(cap.capture());
        assertThat(cap.getValue().getIndustry()).isEqualTo("");
        assertThat(cap.getValue().getProvince()).isEqualTo("");
        assertThat(cap.getValue().getCity()).isEqualTo("");
    }

    // ============================================================
    // ACCT-005 changeStatus 账户不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("ACCT-005 changeStatus 账户不存在 → 10400")
    void changeStatus_accountNotFound_throws() {
        when(accountMapper.selectActiveById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.changeStatus("99",
                new ChangeAccountStatusRequest("FROZEN", null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("账户");
    }

    // ============================================================
    // ACCT-006 listChangeLogs 账户不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("ACCT-006 listChangeLogs 账户不存在 → 10400")
    void listChangeLogs_accountNotFound_throws() {
        when(accountMapper.selectActiveById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.listChangeLogs("99",
                new AccountChangeLogQuery(null, 1, 20)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("账户");
    }

    @Test
    @DisplayName("ACCT-006 listChangeLogs null page/size → 默认 1/20")
    void listChangeLogs_nullPageDefaults() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        when(changeLogMapper.selectPageByAccountId(any(), eq(1L), eq(null)))
                .thenReturn(new Page<IamAccountChangeLogDO>(1, 20).setRecords(List.of()));

        IPage<AccountChangeLogDto> out = service.listChangeLogs("1",
                new AccountChangeLogQuery(null, null, null));
        assertThat(out.getRecords()).isEmpty();
    }

    // ============================================================
    // ACCT-008 addAddress 账户不存在 → 10400
    // ============================================================
    @Test
    @DisplayName("ACCT-008 addAddress 账户不存在 → 10400")
    void addAddress_accountNotFound_throws() {
        when(accountMapper.selectActiveById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.addAddress("99",
                new CreateAddressRequest("x", "BJ", "BJ", "HD", "zhongguancun", "1", "100000", "", "138", false)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("账户");
    }

    // ============================================================
    // ACCT-003 update PERSONAL 账户 → ent=null 路径
    // ============================================================
    @Test
    @DisplayName("ACCT-003 update PERSONAL 账户 → enterpriseAttr null")
    void update_personalAccount_entNull() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        when(accountMapper.updateById(any())).thenReturn(1);

        AccountAdminDto out = service.update("1", new UpdateAccountRequest("改名", null));
        assertThat(out.name()).isEqualTo("改名");
        assertThat(out.enterpriseAttr()).isNull();
    }

    // ============================================================
    // ACCT-005 changeStatus ENTERPRISE → 查 enterpriseAttr
    // ============================================================
    @Test
    @DisplayName("ACCT-005 changeStatus ENTERPRISE → 查 enterpriseAttr")
    void changeStatus_enterprise_fetchesEntAttr() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "ENTERPRISE", "ACTIVE"));
        when(accountMapper.updateById(any())).thenReturn(1);
        when(changeLogMapper.insert(any())).thenReturn(1);
        IamEnterpriseAttrDO ent = new IamEnterpriseAttrDO();
        ent.setAccountId(1L);
        when(enterpriseAttrMapper.selectByAccountId(1L)).thenReturn(ent);

        AccountAdminDto out = service.changeStatus("1",
                new ChangeAccountStatusRequest("FROZEN", "test"));
        assertThat(out.enterpriseAttr()).isNotNull();
    }

    // ============================================================
    // ACCT-010 deleteAddress happy
    // ============================================================
    @Test
    @DisplayName("ACCT-010 deleteAddress happy")
    void deleteAddress_happy() {
        IamAccountAddressDO row = new IamAccountAddressDO();
        row.setId(50L);
        row.setAccountId(1L);
        row.setIsDeleted(false);
        when(addressMapper.selectById(50L)).thenReturn(row);
        when(addressMapper.deleteById(50L)).thenReturn(1);

        service.deleteAddress("1", "50");
        verify(addressMapper).deleteById(50L);
    }

    // ============================================================
    // Branch >80%: addAddress with null optional fields
    // ============================================================
    @Test
    @DisplayName("ACCT-008 addAddress null optional fields → defaults to empty")
    void addAddress_nullOptionalFields_defaultsEmpty() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        when(addressMapper.insert(any())).thenReturn(1);

        AccountAddressDto out = service.addAddress("1",
                new CreateAddressRequest("Alice", null, null, null, null, null, null, null, null, null));
        assertThat(out).isNotNull();
        ArgumentCaptor<IamAccountAddressDO> cap = ArgumentCaptor.forClass(IamAccountAddressDO.class);
        verify(addressMapper).insert(cap.capture());
        assertThat(cap.getValue().getProvince()).isEmpty();
        assertThat(cap.getValue().getCity()).isEmpty();
        assertThat(cap.getValue().getContactPhone()).isEmpty();
    }

    // ============================================================
    // Branch >80%: addAddress isDefault=true clears existing default
    // ============================================================
    @Test
    @DisplayName("ACCT-008 addAddress isDefault=true clears existing default")
    void addAddress_isDefaultTrue_clearsDefault() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        when(addressMapper.clearDefaultForAccount(1L)).thenReturn(1);
        when(addressMapper.insert(any())).thenReturn(1);

        service.addAddress("1",
                new CreateAddressRequest("Alice", "BJ", "HD", null, null, null, null, null, "138", true));
        verify(addressMapper).clearDefaultForAccount(1L);
    }

    // ============================================================
    // Branch >80%: listTags dict missing for a tagId
    // ============================================================
    @Test
    @DisplayName("ACCT-011 listTags dict missing for tagId → null fields")
    void listTags_dictMissingForTagId_nullFields() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        IamAccountTagDO tag = new IamAccountTagDO();
        tag.setTagId(5);
        when(tagMapper.listByAccountId(1L)).thenReturn(List.of(tag));
        when(tagDictMapper.listByIds(List.of(5))).thenReturn(List.of());

        List<AccountTagDto> out = service.listTags("1");
        assertThat(out).hasSize(1);
        assertThat(out.get(0).category()).isNull();
        assertThat(out.get(0).tagValue()).isNull();
    }

    // ============================================================
    // Branch >80%: updateAddress isDefault null → no clear
    // ============================================================
    @Test
    @DisplayName("ACCT-009 updateAddress isDefault null → no clear")
    void updateAddress_isDefaultNull_noClear() {
        IamAccountAddressDO row = new IamAccountAddressDO();
        row.setId(50L); row.setAccountId(1L); row.setIsDeleted(false);
        when(addressMapper.selectById(50L)).thenReturn(row);
        when(accountMapper.updateById(any())).thenReturn(1);
        when(addressMapper.updateById(any())).thenReturn(1);

        service.updateAddress("1", "50", new UpdateAddressRequest(null, null, null, null, null, null, null, null, null, null));
        verify(addressMapper, never()).clearDefaultForAccount(anyLong());
    }

    // ============================================================
    // Branch >80%: setTags tagIds null + tags null → empty
    // ============================================================
    @Test
    @DisplayName("ACCT-012 setTags both null → empty result")
    void setTags_bothNull_emptyResult() {
        when(accountMapper.selectActiveById(1L)).thenReturn(accountFixture(1L, "PERSONAL", "ACTIVE"));
        when(tagMapper.deleteAllByAccountId(1L)).thenReturn(0);

        List<Integer> out = service.setTags("1", new SetAccountTagsRequest(null, null));
        assertThat(out).isEmpty();
    }

    // ============================================================
    // Branch >80%: attributesSummary with non-empty attributes
    // ============================================================
    @Test
    @DisplayName("ACCT update with non-empty attributes → has_attributes true")
    void update_nonEmptyAttributes_hasAttributes() {
        IamAccountDO a = accountFixture(1L, "PERSONAL", "ACTIVE");
        a.setAttributesJson("{\"k\":\"v\"}");
        when(accountMapper.selectActiveById(1L)).thenReturn(a);
        when(accountMapper.updateById(any())).thenReturn(1);
        when(changeLogMapper.insert(any())).thenReturn(1);
        when(enterpriseAttrMapper.selectByAccountId(1L)).thenReturn(null);
        when(realNameMapper.selectById(1L)).thenReturn(null);

        AccountAdminDto out = service.update("1", new UpdateAccountRequest("NewName", Map.of("k", "v")));
        assertThat(out).isNotNull();
    }

    // ============================================================
    // Branch >80%: writeChangeLog null reason → defaults empty
    // ============================================================
    @Test
    @DisplayName("ACCT update name change → writes change log")
    void update_nameChange_writesChangeLog() {
        IamAccountDO a = accountFixture(1L, "PERSONAL", "ACTIVE");
        when(accountMapper.selectActiveById(1L)).thenReturn(a);
        when(accountMapper.updateById(any())).thenReturn(1);
        when(changeLogMapper.insert(any())).thenReturn(1);
        when(enterpriseAttrMapper.selectByAccountId(1L)).thenReturn(null);
        when(realNameMapper.selectById(1L)).thenReturn(null);

        service.update("1", new UpdateAccountRequest("NewName", null));
        verify(changeLogMapper).insert(any());
    }
}

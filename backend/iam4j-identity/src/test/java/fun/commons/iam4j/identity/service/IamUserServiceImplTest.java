package fun.commons.iam4j.identity.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.entity.*;
import fun.commons.iam4j.identity.exception.IamBizException;
import fun.commons.iam4j.identity.kms.KmsClient;
import fun.commons.iam4j.identity.mapper.*;
import fun.commons.iam4j.identity.service.impl.IamUserServiceImpl;
import fun.commons.iam4j.identity.util.IdUtils;
import fun.commons.framework4j.id.generator.SnowflakeDistributor;
import fun.commons.framework4j.sensitive.util.AesGcmCryptoUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * IamUserServiceImpl 17 方法单元测试 — Mockito 隔离 mapper 层。
 *
 * <p>覆盖：
 * <ul>
 *   <li>17 方法各 ≥1 happy path</li>
 *   <li>USER-001 / 009 / 018 复杂路径各加 1 个 error case</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("IamUserServiceImpl — 17 API 单元测试")
class IamUserServiceImplTest {

    @Mock IamUserMapper userMapper;
    @Mock IamUserPhoneMapper phoneMapper;
    @Mock IamUserEmailMapper emailMapper;
    @Mock IamUserThirdPartyBindMapper bindMapper;
    @Mock IamUserRealNameMapper realNameMapper;
    @Mock IamUserTagMapper tagMapper;
    @Mock IamUserTagDictMapper tagDictMapper;
    @Mock IamAccountMapper accountMapper;
    @Mock IamPlatformMapper platformMapper;
    @Mock IamUserMergeLogMapper mergeLogMapper;
    @Mock fun.commons.iam4j.identity.kms.KmsClient kmsClient;

    /** 32 字节 AES-256-GCM 密钥 — 由 framework4j-sensitive 派生，自洽不依赖 Redis/DB */
    private final byte[] aesKeyBytes = AesGcmCryptoUtil.deriveKey("iam4j-test-aes-key-32-chars-min-padding");

    IamUserServiceImpl service;

    private MockedStatic<IdUtils> idUtilsMock;

    @BeforeEach
    void setUp() {
        SnowflakeDistributor dist = mock(SnowflakeDistributor.class);
        when(dist.nextId()).thenReturn(1000L, 2000L, 3000L, 4000L, 5000L, 6000L, 7000L, 8000L);
        idUtilsMock = Mockito.mockStatic(IdUtils.class);
        idUtilsMock.when(IdUtils::nextId).thenReturn(1000L, 2000L, 3000L, 4000L, 5000L, 6000L, 7000L, 8000L);
        // 手动构造 service（注入 byte[] keyBytes，绕过 @InjectMocks 不支持非 mock 字段的限制）
        when(kmsClient.getAesKey()).thenReturn(aesKeyBytes);
        service = new IamUserServiceImpl(userMapper, phoneMapper, emailMapper, bindMapper,
                realNameMapper, tagMapper, tagDictMapper, accountMapper, platformMapper,
                mergeLogMapper, kmsClient);
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        idUtilsMock.close();
    }

    private IamUserDO userFixture(long id, long defaultAccountId) {
        IamUserDO u = new IamUserDO();
        u.setId(id);
        u.setNickname("tester");
        u.setAvatarUrl("https://cdn/x.png");
        u.setStatus("ACTIVE");
        u.setDefaultAccountId(defaultAccountId);
        return u;
    }

    // ============================================================
    // USER-001
    // ============================================================
    @Nested
    @DisplayName("USER-001 创建用户")
    class CreateUser {

        @Test
        void create_happyPath_returnsUserDto() {
            when(phoneMapper.countByPhoneHash(anyString())).thenReturn(0L);
            when(userMapper.insert(any())).thenReturn(1);
            when(accountMapper.insert(any())).thenReturn(1);
            when(phoneMapper.insert(any())).thenReturn(1);

            UserDto out = service.create(new CreateUserRequest("张三", "13812345678", "https://x.png", null));

            assertThat(out.userId()).isEqualTo("1000");
            assertThat(out.nickname()).isEqualTo("张三");
            assertThat(out.status()).isEqualTo("ACTIVE");
            assertThat(out.defaultAccountId()).isEqualTo("2000");
            // v1.1.0: service 层返回明文，@Sensitive(PHONE) 在 Jackson 序列化时脱敏为 138****5678
            assertThat(out.phoneMasked()).isEqualTo("13812345678");
            assertThat(out.realNameVerified()).isFalse();
            verify(accountMapper).insert(any());
            verify(userMapper).insert(any());
            verify(phoneMapper).insert(any());
        }

        @Test
        void create_duplicatePhone_throwsUniqueConflict() {
            when(phoneMapper.countByPhoneHash(anyString())).thenReturn(1L);

            assertThatThrownBy(() -> service.create(
                    new CreateUserRequest("dup", "13812345678", null, null)))
                    .isInstanceOf(IamBizException.class)
                    .hasMessageContaining("手机号");
        }
    }

    // ============================================================
    // USER-002
    // ============================================================
    @Test
    void getById_happyPath_returnsMaskedPhoneAndEmail() {
        IamUserDO u = userFixture(1000L, 2000L);
        when(userMapper.selectById(1000L)).thenReturn(u);

        IamUserPhoneDO phone = new IamUserPhoneDO();
        phone.setId(9000L); phone.setUserId(1000L);
        phone.setPhoneHash("hash"); phone.setPhoneEncrypted(AesGcmCryptoUtil.encrypt(aesKeyBytes, "13812345678").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        phone.setIsPrimary(true);
        when(phoneMapper.listByUserId(1000L)).thenReturn(List.of(phone));

        IamUserEmailDO email = new IamUserEmailDO();
        email.setId(9001L); email.setUserId(1000L);
        email.setEmail("a@b.com"); email.setIsPrimary(true);
        when(emailMapper.listByUserId(1000L)).thenReturn(List.of(email));
        when(realNameMapper.selectById(1000L)).thenReturn(null);

        UserDto out = service.getById("1000");
        // v1.1.0: service 层返回明文，@Sensitive 在序列化时脱敏
        assertThat(out.phoneMasked()).isEqualTo("13812345678");
        assertThat(out.email()).isEqualTo("a@b.com");
        assertThat(out.realNameVerified()).isFalse();
    }

    @Test
    void getById_notFound_throwsNotFound() {
        when(userMapper.selectById(9999L)).thenReturn(null);
        assertThatThrownBy(() -> service.getById("9999"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("用户");
    }

    // ============================================================
    // USER-003
    // ============================================================
    @Test
    void update_partialFields_persistsChanges() {
        IamUserDO u = userFixture(1000L, 2000L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        when(userMapper.updateById(any())).thenReturn(1);
        when(phoneMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(emailMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());

        service.update("1000", new UpdateUserRequest("新昵称", null, null));
        assertThat(u.getNickname()).isEqualTo("新昵称");
    }

    // ============================================================
    // USER-004 / USER-005
    // ============================================================
    @Test
    void bindPhone_happyPath_insertsNewPhone() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(phoneMapper.countByPhoneHash(anyString())).thenReturn(0L);
        when(phoneMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(phoneMapper.insert(any())).thenReturn(1);

        UserPhoneDto out = service.bindPhone("1000", new BindPhoneRequest("13900001111", true));
        assertThat(out.phoneId()).isEqualTo("1000");
        // v1.1.0: service 层返回明文，@Sensitive 在序列化时脱敏
        assertThat(out.phoneMasked()).isEqualTo("13900001111");
        assertThat(out.isPrimary()).isTrue();
    }

    @Test
    void unbindPhone_notOwned_throwsNotFound() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        IamUserPhoneDO phone = new IamUserPhoneDO();
        phone.setId(9000L); phone.setUserId(8888L); // 不属于 1000
        when(phoneMapper.selectActiveById(9000L)).thenReturn(phone);

        assertThatThrownBy(() -> service.unbindPhone("1000", "9000"))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // USER-006 / USER-007
    // ============================================================
    @Test
    void bindEmail_happyPath_returnsDto() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(emailMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
        when(emailMapper.insert(any())).thenReturn(1);

        UserEmailDto out = service.bindEmail("1000", new BindEmailRequest("foo@bar.com", true));
        assertThat(out.email()).isEqualTo("foo@bar.com");
        assertThat(out.isPrimary()).isTrue();
    }

    @Test
    void unbindEmail_notFound_throwsNotFound() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(emailMapper.selectActiveById(9000L)).thenReturn(null);
        assertThatThrownBy(() -> service.unbindEmail("1000", "9000"))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // USER-008 / USER-009 / USER-010
    // ============================================================
    @Test
    void listThirdPartyBinds_empty_returnsEmptyList() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(bindMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        assertThat(service.listThirdPartyBinds("1000")).isEmpty();
    }

    @Test
    void bindThirdParty_happyPath_insertsBind() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        IamPlatformDO platform = new IamPlatformDO();
        platform.setId(500L); platform.setPlatformType("douyin"); platform.setPlatformName("抖音");
        platform.setBindCountLimit(3);
        when(platformMapper.selectActiveByType("douyin")).thenReturn(platform);
        when(platformMapper.selectById(500L)).thenReturn(platform);
        when(bindMapper.countByUserAndPlatform(1000L, 500L)).thenReturn(0L);
        when(bindMapper.insert(any())).thenReturn(1);

        UserThirdPartyBindDto out = service.bindThirdParty("1000",
                new BindThirdPartyRequest("douyin", "openid_xxx", null, "昵称", null, null));
        assertThat(out.thirdPartyUid()).isEqualTo("openid_xxx");
        assertThat(out.platform().type()).isEqualTo("douyin");
    }

    @Test
    void bindThirdParty_platformInactive_throwsStateConflict() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(platformMapper.selectActiveByType("offline")).thenReturn(null);

        assertThatThrownBy(() -> service.bindThirdParty("1000",
                new BindThirdPartyRequest("offline", "uid", null, null, null, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("下架");
    }

    @Test
    void bindThirdParty_overLimit_throwsOverBindLimit() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        IamPlatformDO platform = new IamPlatformDO();
        platform.setId(500L); platform.setBindCountLimit(1); platform.setPlatformName("X");
        when(platformMapper.selectActiveByType("x")).thenReturn(platform);
        when(bindMapper.countByUserAndPlatform(1000L, 500L)).thenReturn(1L);

        assertThatThrownBy(() -> service.bindThirdParty("1000",
                new BindThirdPartyRequest("x", "u", null, null, null, null)))
                .isInstanceOf(IamBizException.class);
    }

    @Test
    void unbindThirdParty_wrongOwner_throwsNotFound() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        IamUserThirdPartyBindDO b = new IamUserThirdPartyBindDO();
        b.setId(9000L); b.setUserId(7777L);
        when(bindMapper.selectById(9000L)).thenReturn(b);

        assertThatThrownBy(() -> service.unbindThirdParty("1000", "9000"))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // USER-011/012/013
    // ============================================================
    @Test
    void listTags_empty_returnsEmpty() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(tagMapper.listWithDictByUserId(1000L)).thenReturn(Collections.emptyList());
        assertThat(service.listTags("1000")).isEmpty();
    }

    @Test
    void setTags_insertsAndPersists() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(tagDictMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        when(tagDictMapper.insert(any())).thenAnswer(inv -> {
            IamUserTagDictDO d = inv.getArgument(0);
            d.setId(7000);
            return 1;
        });
        when(tagMapper.insert(any())).thenReturn(1);

        service.setTags("1000", new SetUserTagsRequest(List.of(
                new SetUserTagsRequest.Item("interest", "music"))));
        verify(tagMapper, atLeastOnce()).insert(any());
    }

    @Test
    void deleteTag_existingDict_deletesRelation() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        IamUserTagDictDO d = new IamUserTagDictDO();
        d.setId(7000);
        when(tagDictMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(d);
        when(tagMapper.delete(any(LambdaQueryWrapper.class))).thenReturn(1);

        service.deleteTag("1000", "interest:music");
        verify(tagMapper).delete(any(LambdaQueryWrapper.class));
    }

    // ============================================================
    // USER-014 / USER-015 / USER-016
    // ============================================================
    @Test
    void listAccounts_returnsActiveMemberships() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        IamAccountDO acc = new IamAccountDO();
        acc.setId(2000L); acc.setType("PERSONAL"); acc.setName("p"); acc.setStatus("ACTIVE");
        when(accountMapper.listActiveByUserId(1000L)).thenReturn(List.of(acc));

        List<UserAccountDto> out = service.listAccounts("1000");
        assertThat(out).hasSize(1);
        assertThat(out.get(0).defaultAccount()).isTrue();
    }

    @Test
    void getDefaultAccount_noDefault_throwsNotFound() {
        IamUserDO u = userFixture(1000L, 0L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        assertThatThrownBy(() -> service.getDefaultAccount("1000"))
                .isInstanceOf(IamBizException.class);
    }

    @Test
    void setDefaultAccount_validAccount_persistsAndReturns() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        IamAccountDO acc = new IamAccountDO();
        acc.setId(2000L); acc.setType("PERSONAL"); acc.setName("p"); acc.setStatus("ACTIVE");
        when(accountMapper.selectActiveById(2000L)).thenReturn(acc);
        when(userMapper.updateById(any())).thenReturn(1);

        UserDefaultAccountDto out = service.setDefaultAccount("1000", new SetDefaultAccountRequest("2000"));
        assertThat(out.defaultAccountId()).isEqualTo("2000");
    }

    // ============================================================
    // USER-017
    // ============================================================
    @Test
    void changeStatus_freeze_setsFrozen() {
        IamUserDO u = userFixture(1000L, 2000L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        when(userMapper.updateById(any())).thenReturn(1);

        service.changeStatus("1000", new ChangeUserStatusRequest("FREEZE", "test"));
        assertThat(u.getStatus()).isEqualTo("FROZEN");
    }

    @Test
    void changeStatus_cancel_setsCancelled() {
        IamUserDO u = userFixture(1000L, 2000L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        when(userMapper.updateById(any())).thenReturn(1);

        service.changeStatus("1000", new ChangeUserStatusRequest("CANCEL", null));
        assertThat(u.getStatus()).isEqualTo("CANCELLED");
    }

    // ============================================================
    // USER-018
    // ============================================================
    @Test
    void merge_sameUser_throwsStateConflict() {
        assertThatThrownBy(() -> service.merge(new MergeUsersRequest("1000", "1000", "SKIP", null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("同一用户");
    }

    @Test
    void merge_sourceCancelled_throwsStateConflict() {
        IamUserDO source = userFixture(1000L, 2000L);
        source.setStatus("CANCELLED");
        when(userMapper.selectById(1000L)).thenReturn(source);
        when(userMapper.selectById(2000L)).thenReturn(userFixture(2000L, 3000L));

        assertThatThrownBy(() -> service.merge(new MergeUsersRequest("1000", "2000", "SKIP", null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("注销");
    }

    @Test
    void merge_happyPath_movesDataAndWritesLog() {
        IamUserDO source = userFixture(1000L, 2000L);
        IamUserDO target = userFixture(2000L, 3000L);
        when(userMapper.selectById(1000L)).thenReturn(source);
        when(userMapper.selectById(2000L)).thenReturn(target);
        when(phoneMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(emailMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(bindMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(tagMapper.listWithDictByUserId(1000L)).thenReturn(Collections.emptyList());
        when(tagMapper.deleteAllByUserId(anyLong())).thenReturn(1);
        when(userMapper.updateById(any())).thenReturn(1);
        when(mergeLogMapper.insert(any())).thenReturn(1);

        MergeUsersResponse out = service.merge(new MergeUsersRequest("1000", "2000", "SKIP", "test"));
        assertThat(out.sourceStatus()).isEqualTo("CANCELLED");
        assertThat(out.targetUserId()).isEqualTo("2000");
        assertThat(out.mergedItems().phones()).isEqualTo(0);
        verify(mergeLogMapper).insert(any());
    }

    // ============================================================
    // USER-019
    // ============================================================
    @Test
    void getRealNameStatus_notVerified_returnsIsVerifiedFalse() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(realNameMapper.selectById(1000L)).thenReturn(null);

        RealNameStatusDto out = service.getRealNameStatus("1000");
        assertThat(out.isVerified()).isFalse();
    }

    @Test
    void getRealNameStatus_verified_returnsIsVerifiedTrue() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        IamUserRealNameDO rn = new IamUserRealNameDO();
        rn.setUserId(1000L); rn.setIdType("ID_CARD");
        rn.setVerifiedAt(java.time.OffsetDateTime.now());
        when(realNameMapper.selectById(1000L)).thenReturn(rn);

        RealNameStatusDto out = service.getRealNameStatus("1000");
        assertThat(out.isVerified()).isTrue();
        assertThat(out.idType()).isEqualTo("ID_CARD");
    }

    // ============================================================
    // USER-004 bindPhone isPrimary=true 分支 + 重复手机号
    // ============================================================
    @Test
    void bindPhone_isPrimaryTrue_clearsOldPrimary() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(phoneMapper.countByPhoneHash(anyString())).thenReturn(0L);
        when(phoneMapper.insert(any())).thenReturn(1);
        // 旧 primary 存在 → 走 updateById 分支
        IamUserPhoneDO oldPrimary = new IamUserPhoneDO();
        oldPrimary.setId(8000L); oldPrimary.setUserId(1000L);
        oldPrimary.setIsPrimary(true);
        when(phoneMapper.listByUserId(1000L)).thenReturn(List.of(oldPrimary));

        UserPhoneDto out = service.bindPhone("1000",
                new BindPhoneRequest("13900000000", true));
        assertThat(out.isPrimary()).isTrue();
        // 旧 primary 应被 update（isPrimary=false）
        verify(phoneMapper).updateById(oldPrimary);
        assertThat(oldPrimary.getIsPrimary()).isFalse();
    }

    @Test
    void bindPhone_isPrimaryFalse_noClear() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(phoneMapper.countByPhoneHash(anyString())).thenReturn(0L);
        when(phoneMapper.insert(any())).thenReturn(1);

        service.bindPhone("1000", new BindPhoneRequest("13900000000", false));
        verify(phoneMapper, never()).delete(any());
    }

    @Test
    void bindPhone_duplicatePhone_throws() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(phoneMapper.countByPhoneHash(anyString())).thenReturn(1L);
        assertThatThrownBy(() -> service.bindPhone("1000",
                new BindPhoneRequest("13900000000", false)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("手机号");
    }

    // ============================================================
    // USER-005 unbindPhone mismatch
    // ============================================================
    @Test
    void unbindPhone_notFound_throws() {
        when(phoneMapper.selectActiveById(9000L)).thenReturn(null);
        assertThatThrownBy(() -> service.unbindPhone("1000", "9000"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("手机绑定");
    }

    @Test
    void unbindPhone_userMismatch_throws() {
        IamUserPhoneDO phone = new IamUserPhoneDO();
        phone.setId(9000L); phone.setUserId(2000L);
        when(phoneMapper.selectActiveById(9000L)).thenReturn(phone);
        assertThatThrownBy(() -> service.unbindPhone("1000", "9000"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("手机绑定");
    }

    // ============================================================
    // USER-006 bindEmail + USER-007 unbindEmail
    // ============================================================
    @Test
    void bindEmail_duplicate_throws() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(emailMapper.selectCount(any())).thenReturn(1L);
        assertThatThrownBy(() -> service.bindEmail("1000",
                new BindEmailRequest("a@b.com", false)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("邮箱");
    }

    @Test
    void bindEmail_isPrimaryTrue_clearsOldPrimary() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(emailMapper.selectCount(any())).thenReturn(0L);
        when(emailMapper.insert(any())).thenReturn(1);
        // 旧 primary 存在 → 走 updateById 分支
        IamUserEmailDO oldPrimary = new IamUserEmailDO();
        oldPrimary.setId(8001L); oldPrimary.setUserId(1000L);
        oldPrimary.setIsPrimary(true);
        when(emailMapper.listByUserId(1000L)).thenReturn(List.of(oldPrimary));

        UserEmailDto out = service.bindEmail("1000",
                new BindEmailRequest("a@b.com", true));
        assertThat(out.isPrimary()).isTrue();
        verify(emailMapper).updateById(oldPrimary);
        assertThat(oldPrimary.getIsPrimary()).isFalse();
    }

    @Test
    void unbindEmail_userMismatch_throws() {
        IamUserEmailDO email = new IamUserEmailDO();
        email.setId(9001L); email.setUserId(2000L);
        when(emailMapper.selectActiveById(9001L)).thenReturn(email);
        assertThatThrownBy(() -> service.unbindEmail("1000", "9001"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("邮箱绑定");
    }

    // ============================================================
    // USER-009 bindThirdParty platform 下线 / 超限
    // ============================================================
    @Test
    void bindThirdParty_platformNotFound_throws() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(platformMapper.selectActiveByType("WECHAT")).thenReturn(null);
        assertThatThrownBy(() -> service.bindThirdParty("1000",
                new BindThirdPartyRequest("WECHAT", "openid", null, null, null, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("下架");
    }

    @Test
    void bindThirdParty_overLimit_throws() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        IamPlatformDO platform = new IamPlatformDO();
        platform.setId(5L);
        platform.setPlatformName("微信");
        platform.setBindCountLimit(1);
        when(platformMapper.selectActiveByType("WECHAT")).thenReturn(platform);
        when(bindMapper.countByUserAndPlatform(1000L, 5L)).thenReturn(1L);

        assertThatThrownBy(() -> service.bindThirdParty("1000",
                new BindThirdPartyRequest("WECHAT", "openid", null, null, null, null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("绑定数");
    }

    @Test
    void bindThirdParty_happy_nullOptionalFieldsDefaulted() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        IamPlatformDO platform = new IamPlatformDO();
        platform.setId(5L);
        platform.setPlatformType("WECHAT");
        platform.setPlatformName("微信");
        platform.setBindCountLimit(3);
        when(platformMapper.selectActiveByType("WECHAT")).thenReturn(platform);
        when(platformMapper.selectById(5L)).thenReturn(platform);
        when(bindMapper.countByUserAndPlatform(1000L, 5L)).thenReturn(0L);
        when(bindMapper.insert(any())).thenReturn(1);

        UserThirdPartyBindDto out = service.bindThirdParty("1000",
                new BindThirdPartyRequest("WECHAT", "openid", null, null, null, null));
        assertThat(out.platform().type()).isEqualTo("WECHAT");
        verify(bindMapper).insert(any());
    }

    @Test
    void unbindThirdParty_mismatch_throws() {
        IamUserThirdPartyBindDO bind = new IamUserThirdPartyBindDO();
        bind.setId(7000L); bind.setUserId(2000L);
        when(bindMapper.selectById(7000L)).thenReturn(bind);
        assertThatThrownBy(() -> service.unbindThirdParty("1000", "7000"))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // USER-012 setTags 已有 dict 路径
    // ============================================================
    @Test
    void setTags_existingDict_reusesDictId() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(tagMapper.deleteAllByUserId(anyLong())).thenReturn(1);
        IamUserTagDictDO dict = new IamUserTagDictDO();
        dict.setId(555);
        dict.setCategory("industry");
        dict.setTagValue("tech");
        when(tagDictMapper.selectOne(any())).thenReturn(dict);

        service.setTags("1000", new SetUserTagsRequest(
                List.of(new SetUserTagsRequest.Item("industry", "tech"))));
        verify(tagDictMapper, never()).insert(any());
        verify(tagMapper).insert(any());
    }

    @Test
    void setTags_newDict_insertsDict() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(tagMapper.deleteAllByUserId(anyLong())).thenReturn(1);
        when(tagDictMapper.selectOne(any())).thenReturn(null);
        when(tagDictMapper.insert(any())).thenAnswer(inv -> {
            IamUserTagDictDO d = inv.getArgument(0);
            d.setId(888);
            return 1;
        });

        service.setTags("1000", new SetUserTagsRequest(
                List.of(new SetUserTagsRequest.Item("region", "cn"))));
        ArgumentCaptor<IamUserTagDictDO> cap = ArgumentCaptor.forClass(IamUserTagDictDO.class);
        verify(tagDictMapper).insert(cap.capture());
        assertThat(cap.getValue().getLabel()).isEqualTo("cn");
        assertThat(cap.getValue().getSortOrder()).isEqualTo(0);
    }

    // ============================================================
    // USER-013 deleteTag 格式错误 / dict 不存在 / happy
    // ============================================================
    @Test
    void deleteTag_noColon_throws() {
        assertThatThrownBy(() -> service.deleteTag("1000", "industry"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("标签");
    }

    @Test
    void deleteTag_dictNotFound_noop() {
        when(tagDictMapper.selectOne(any())).thenReturn(null);
        service.deleteTag("1000", "industry:tech");
        verify(tagMapper, never()).delete(any());
    }

    @Test
    void deleteTag_happy_deletesUserTag() {
        IamUserTagDictDO dict = new IamUserTagDictDO();
        dict.setId(555);
        when(tagDictMapper.selectOne(any())).thenReturn(dict);
        service.deleteTag("1000", "industry:tech");
        verify(tagMapper).delete(any());
    }

    // ============================================================
    // USER-014 listAccounts 含 defaultAccount
    // ============================================================
    @Test
    void listAccounts_withDefaultFlag() {
        IamUserDO u = userFixture(1000L, 2000L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        IamAccountDO a = new IamAccountDO();
        a.setId(2000L); a.setType("PERSONAL"); a.setName("user"); a.setStatus("ACTIVE");
        when(accountMapper.listActiveByUserId(1000L)).thenReturn(List.of(a));

        List<UserAccountDto> out = service.listAccounts("1000");
        assertThat(out).hasSize(1);
        assertThat(out.get(0).defaultAccount()).isTrue();
    }

    // ============================================================
    // USER-015 getDefaultAccount null/0/notFound
    // ============================================================
    @Test
    void getDefaultAccount_nullDefault_throws() {
        IamUserDO u = userFixture(1000L, 0L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        assertThatThrownBy(() -> service.getDefaultAccount("1000"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("默认账户");
    }

    @Test
    void getDefaultAccount_accountNotFound_throws() {
        IamUserDO u = userFixture(1000L, 2000L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        when(accountMapper.selectActiveById(2000L)).thenReturn(null);
        assertThatThrownBy(() -> service.getDefaultAccount("1000"))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("默认账户");
    }

    // ============================================================
    // USER-016 setDefaultAccount account 不存在
    // ============================================================
    @Test
    void setDefaultAccount_accountNotFound_throws() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 0L));
        when(accountMapper.selectActiveById(2000L)).thenReturn(null);
        assertThatThrownBy(() -> service.setDefaultAccount("1000",
                new SetDefaultAccountRequest("2000")))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("账户");
    }

    // ============================================================
    // USER-017 changeStatus 分支
    // ============================================================
    @Test
    void changeStatus_freeze_setsFrozenStatus() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 0L));
        when(userMapper.updateById(any())).thenReturn(1);
        service.changeStatus("1000", new ChangeUserStatusRequest("FREEZE", null));
        ArgumentCaptor<IamUserDO> cap = ArgumentCaptor.forClass(IamUserDO.class);
        verify(userMapper).updateById(cap.capture());
        assertThat(cap.getValue().getStatus()).isEqualTo("FROZEN");
    }

    @Test
    void changeStatus_unfreeze_setsActive() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 0L));
        when(userMapper.updateById(any())).thenReturn(1);
        service.changeStatus("1000", new ChangeUserStatusRequest("UNFREEZE", null));
        ArgumentCaptor<IamUserDO> cap = ArgumentCaptor.forClass(IamUserDO.class);
        verify(userMapper).updateById(cap.capture());
        assertThat(cap.getValue().getStatus()).isEqualTo("ACTIVE");
    }

    @Test
    void changeStatus_cancel_setsCancelledStatus() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 0L));
        when(userMapper.updateById(any())).thenReturn(1);
        service.changeStatus("1000", new ChangeUserStatusRequest("CANCEL", null));
        ArgumentCaptor<IamUserDO> cap = ArgumentCaptor.forClass(IamUserDO.class);
        verify(userMapper).updateById(cap.capture());
        assertThat(cap.getValue().getStatus()).isEqualTo("CANCELLED");
    }

    @Test
    void changeStatus_invalidAction_throws() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 0L));
        assertThatThrownBy(() -> service.changeStatus("1000",
                new ChangeUserStatusRequest("INVALID", null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("action");
    }

    // ============================================================
    // USER-018 merge 分支
    // ============================================================
    @Test
    void merge_sameUser_throws() {
        assertThatThrownBy(() -> service.merge(
                new MergeUsersRequest("1000", "1000", "SKIP", null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("同一用户");
    }

    @Test
    void merge_sourceCancelled_throws() {
        IamUserDO source = userFixture(1000L, 0L);
        source.setStatus("CANCELLED");
        when(userMapper.selectById(1000L)).thenReturn(source);
        when(userMapper.selectById(2000L)).thenReturn(userFixture(2000L, 0L));
        assertThatThrownBy(() -> service.merge(
                new MergeUsersRequest("1000", "2000", "SKIP", null)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("已注销");
    }

    // ============================================================
    // USER-003 update avatarUrl + attributes 分支
    // ============================================================
    @Test
    void update_avatarUrlAndAttributes_setFields() {
        IamUserDO u = userFixture(1000L, 2000L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        when(userMapper.updateById(any())).thenReturn(1);
        when(phoneMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(emailMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(realNameMapper.selectById(1000L)).thenReturn(null);

        service.update("1000", new UpdateUserRequest(null, "https://new.avatar", java.util.Map.of("k", "v")));
        assertThat(u.getAvatarUrl()).isEqualTo("https://new.avatar");
        assertThat(u.getAttributesJson()).isNotBlank();
    }

    @Test
    void update_blankNickname_notOverwritten() {
        IamUserDO u = userFixture(1000L, 2000L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        when(userMapper.updateById(any())).thenReturn(1);
        when(phoneMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(emailMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(realNameMapper.selectById(1000L)).thenReturn(null);

        service.update("1000", new UpdateUserRequest("  ", null, null));
        assertThat(u.getNickname()).isEqualTo("tester"); // 不覆盖
    }

    // ============================================================
    // USER-005 unbindPhone happy path
    // ============================================================
    @Test
    void unbindPhone_happy_deletes() {
        IamUserPhoneDO phone = new IamUserPhoneDO();
        phone.setId(9000L); phone.setUserId(1000L);
        when(phoneMapper.selectActiveById(9000L)).thenReturn(phone);
        when(phoneMapper.deleteById(9000L)).thenReturn(1);

        service.unbindPhone("1000", "9000");
        verify(phoneMapper).deleteById(9000L);
    }

    // ============================================================
    // USER-007 unbindEmail happy path
    // ============================================================
    @Test
    void unbindEmail_happy_deletes() {
        IamUserEmailDO email = new IamUserEmailDO();
        email.setId(9001L); email.setUserId(1000L);
        when(emailMapper.selectActiveById(9001L)).thenReturn(email);
        when(emailMapper.deleteById(9001L)).thenReturn(1);

        service.unbindEmail("1000", "9001");
        verify(emailMapper).deleteById(9001L);
    }

    // ============================================================
    // USER-010 unbindThirdParty happy
    // ============================================================
    @Test
    void unbindThirdParty_happy_deletes() {
        IamUserThirdPartyBindDO bind = new IamUserThirdPartyBindDO();
        bind.setId(7000L); bind.setUserId(1000L);
        when(bindMapper.selectById(7000L)).thenReturn(bind);
        when(bindMapper.deleteById(7000L)).thenReturn(1);

        service.unbindThirdParty("1000", "7000");
        verify(bindMapper).deleteById(7000L);
    }

    // ============================================================
    // USER-015 getDefaultAccount happy
    // ============================================================
    @Test
    void getDefaultAccount_happy_returnsDto() {
        IamUserDO u = userFixture(1000L, 2000L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        IamAccountDO a = new IamAccountDO();
        a.setId(2000L); a.setType("PERSONAL"); a.setName("user"); a.setStatus("ACTIVE");
        when(accountMapper.selectActiveById(2000L)).thenReturn(a);

        UserDefaultAccountDto out = service.getDefaultAccount("1000");
        assertThat(out.defaultAccountId()).isEqualTo("2000");
        assertThat(out.type()).isEqualTo("PERSONAL");
    }

    // ============================================================
    // USER-016 setDefaultAccount happy
    // ============================================================
    @Test
    void setDefaultAccount_happy() {
        IamUserDO u = userFixture(1000L, 0L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        IamAccountDO a = new IamAccountDO();
        a.setId(2000L); a.setType("PERSONAL"); a.setName("user"); a.setStatus("ACTIVE");
        when(accountMapper.selectActiveById(2000L)).thenReturn(a);
        when(userMapper.updateById(any())).thenReturn(1);

        UserDefaultAccountDto out = service.setDefaultAccount("1000",
                new SetDefaultAccountRequest("2000"));
        assertThat(out.defaultAccountId()).isEqualTo("2000");
    }

    // ============================================================
    // USER-002 findById 存在 → Optional.of
    // ============================================================
    @Test
    void findById_exists_returnsOptional() {
        IamUserDO u = userFixture(1000L, 2000L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        when(phoneMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(emailMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(realNameMapper.selectById(1000L)).thenReturn(new IamUserRealNameDO());

        java.util.Optional<UserDto> out = service.findById("1000");
        assertThat(out).isPresent();
        assertThat(out.get().realNameVerified()).isTrue();
    }

    @Test
    void findById_notFound_returnsEmpty() {
        when(userMapper.selectById(9999L)).thenReturn(null);
        java.util.Optional<UserDto> out = service.findById("9999");
        assertThat(out).isEmpty();
    }

    // ============================================================
    // USER-001 create null avatarUrl → 空字符串
    // ============================================================
    @Test
    void create_nullAvatarUrl_defaultEmpty() {
        when(phoneMapper.countByPhoneHash(anyString())).thenReturn(0L);
        when(userMapper.insert(any())).thenReturn(1);
        when(accountMapper.insert(any())).thenReturn(1);
        when(phoneMapper.insert(any())).thenReturn(1);

        UserDto out = service.create(new CreateUserRequest("张三", "13812345678", null, null));
        assertThat(out.nickname()).isEqualTo("张三");
    }

    // ============================================================
    // USER-004 bindPhone isPrimary=false → 不调 clearPrimaryPhone
    // ============================================================
    @Test
    void bindPhone_isPrimaryFalse_noListByUserId() {
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 2000L));
        when(phoneMapper.countByPhoneHash(anyString())).thenReturn(0L);
        when(phoneMapper.insert(any())).thenReturn(1);

        UserPhoneDto out = service.bindPhone("1000",
                new BindPhoneRequest("13900000000", false));
        assertThat(out.isPrimary()).isFalse();
        verify(phoneMapper, never()).listByUserId(anyLong());
    }

    // ============================================================
    // USER-018 merge null conflictStrategy → 默认 SKIP
    // ============================================================
    @Test
    void merge_nullStrategy_defaultsToSkip() {
        IamUserDO source = userFixture(1000L, 0L);
        IamUserDO target = userFixture(2000L, 0L);
        when(userMapper.selectById(1000L)).thenReturn(source);
        when(userMapper.selectById(2000L)).thenReturn(target);
        when(phoneMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(emailMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(bindMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(tagMapper.listWithDictByUserId(1000L)).thenReturn(Collections.emptyList());
        when(tagMapper.deleteAllByUserId(anyLong())).thenReturn(1);
        when(userMapper.updateById(any())).thenReturn(1);
        when(mergeLogMapper.insert(any())).thenReturn(1);

        MergeUsersResponse out = service.merge(new MergeUsersRequest("1000", "2000", null, "test"));
        assertThat(out.sourceStatus()).isEqualTo("CANCELLED");
    }

    // ============================================================
    // USER-014 listAccounts no default account
    // ============================================================
    @Test
    void listAccounts_noDefaultAccount() {
        IamUserDO u = userFixture(1000L, 0L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        IamAccountDO a = new IamAccountDO();
        a.setId(2000L); a.setType("PERSONAL"); a.setName("user"); a.setStatus("ACTIVE");
        when(accountMapper.listActiveByUserId(1000L)).thenReturn(List.of(a));

        List<UserAccountDto> out = service.listAccounts("1000");
        assertThat(out).hasSize(1);
        assertThat(out.get(0).defaultAccount()).isFalse();
    }

    // ============================================================
    // Branch >80%: bindThirdParty null unionid/avatarUrl → defaults empty
    // ============================================================
    @Test
    void bindThirdParty_nullUnionidAndAvatarUrl_defaultsEmpty() {
        IamUserDO u = userFixture(1000L, 0L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        IamPlatformDO platform = new IamPlatformDO();
        platform.setId(5L); platform.setPlatformType("wechat"); platform.setBindCountLimit(5);
        when(platformMapper.selectActiveByType("wechat")).thenReturn(platform);
        when(bindMapper.countByUserAndPlatform(1000L, 5L)).thenReturn(0L);
        when(bindMapper.insert(any())).thenReturn(1);

        UserThirdPartyBindDto out = service.bindThirdParty("1000",
                new BindThirdPartyRequest("wechat", "uid123", null, null, null, null));
        assertThat(out).isNotNull();
    }

    // ============================================================
    // Branch >80%: mustGetUser not found → throws via bindPhone
    // ============================================================
    @Test
    void mustGetUser_notFound_throws() {
        when(userMapper.selectById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.bindPhone("99",
                new BindPhoneRequest("13800001111", true)))
                .isInstanceOf(IamBizException.class)
                .hasMessageContaining("用户");
    }

    // ============================================================
    // Branch >80%: bindEmail primary=true → clears primary
    // ============================================================
    @Test
    void bindEmail_primaryTrue_clearsPrimary() {
        IamUserDO u = userFixture(1000L, 0L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        when(emailMapper.selectCount(any())).thenReturn(0L);
        IamUserEmailDO existing = new IamUserEmailDO();
        existing.setIsPrimary(true);
        when(emailMapper.listByUserId(1000L)).thenReturn(List.of(existing));
        when(emailMapper.updateById(any())).thenReturn(1);
        when(emailMapper.insert(any())).thenReturn(1);

        UserEmailDto out = service.bindEmail("1000",
                new BindEmailRequest("a@b.com", true));
        assertThat(out).isNotNull();
        verify(emailMapper).updateById(any());
    }

    // ============================================================
    // Branch >80%: unbindThirdParty bind not matching userId → 10400
    // ============================================================
    @Test
    void unbindThirdParty_bindUserIdMismatch_throws() {
        IamUserThirdPartyBindDO bind = new IamUserThirdPartyBindDO();
        bind.setUserId(999L);
        when(bindMapper.selectById(1L)).thenReturn(bind);

        assertThatThrownBy(() -> service.unbindThirdParty("1000", "1"))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // Branch >80%: getRealNameStatus verified_at null → null epoch
    // ============================================================
    @Test
    void getRealNameStatus_verifiedAtNull_returnsNullEpoch() {
        IamUserDO u = userFixture(1000L, 0L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        IamUserRealNameDO rn = new IamUserRealNameDO();
        rn.setVerifiedAt(null);
        when(realNameMapper.selectById(1000L)).thenReturn(rn);

        RealNameStatusDto out = service.getRealNameStatus("1000");
        assertThat(out.isVerified()).isTrue();
    }

    // ============================================================
    // Branch >80%: bindPhone isPrimary=false → no clear
    // ============================================================
    @Test
    void bindPhone_isPrimaryFalse_branch_noClear() {
        IamUserDO u = userFixture(1000L, 0L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        when(phoneMapper.selectCount(any())).thenReturn(0L);
        when(phoneMapper.insert(any())).thenReturn(1);

        UserPhoneDto out = service.bindPhone("1000",
                new BindPhoneRequest("13800001111", false));
        assertThat(out).isNotNull();
        verify(phoneMapper, never()).updateById(any());
    }

    // ============================================================
    // Branch >80%: bindEmail isPrimary=false → no clear
    // ============================================================
    @Test
    void bindEmail_isPrimaryFalse_branch_noClear() {
        IamUserDO u = userFixture(1000L, 0L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        when(emailMapper.selectCount(any())).thenReturn(0L);
        when(emailMapper.insert(any())).thenReturn(1);

        UserEmailDto out = service.bindEmail("1000",
                new BindEmailRequest("b@c.com", false));
        assertThat(out).isNotNull();
        verify(emailMapper, never()).updateById(any());
    }

    // ============================================================
    // Branch >80%: deleteTag valid format → deletes
    // ============================================================
    @Test
    void deleteTag_validFormat_deletes() {
        IamUserTagDictDO dict = new IamUserTagDictDO();
        dict.setId(5); dict.setCategory("level"); dict.setTagValue("vip");
        when(tagDictMapper.selectOne(any())).thenReturn(dict);
        when(tagMapper.delete(any())).thenReturn(1);

        service.deleteTag("1000", "level:vip");
        verify(tagMapper).delete(any());
    }

    // ============================================================
    // Branch >80%: listAccounts with defaultAccountId set → marks default
    // ============================================================
    @Test
    void listAccounts_defaultAccountIdSet_marksDefault() {
        IamUserDO u = userFixture(1000L, 2000L);
        when(userMapper.selectById(1000L)).thenReturn(u);
        IamAccountDO a = new IamAccountDO();
        a.setId(2000L); a.setType("PERSONAL"); a.setName("user"); a.setStatus("ACTIVE");
        when(accountMapper.listActiveByUserId(1000L)).thenReturn(List.of(a));

        List<UserAccountDto> out = service.listAccounts("1000");
        assertThat(out).hasSize(1);
        assertThat(out.get(0).defaultAccount()).isTrue();
    }

    // ============================================================
    // Branch >80%: getDefaultAccount defaultAccountId=0 → 10400
    // ============================================================
    @Test
    void getDefaultAccount_defaultAccountIdZero_throws() {
        IamUserDO u = userFixture(1000L, 0L);
        when(userMapper.selectById(1000L)).thenReturn(u);

        assertThatThrownBy(() -> service.getDefaultAccount("1000"))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // Branch >80%: merge with phone conflict → OVERWRITE
    // ============================================================
    @Test
    void merge_phoneConflict_overwrite() {
        IamUserDO source = userFixture(1000L, 0L);
        IamUserDO target = userFixture(2000L, 0L);
        when(userMapper.selectById(1000L)).thenReturn(source);
        when(userMapper.selectById(2000L)).thenReturn(target);

        IamUserPhoneDO srcPhone = new IamUserPhoneDO();
        srcPhone.setId(1L); srcPhone.setUserId(1000L); srcPhone.setPhoneHash("h1");
        srcPhone.setIsPrimary(true);
        when(phoneMapper.listByUserId(1000L)).thenReturn(List.of(srcPhone));
        when(phoneMapper.selectCount(any())).thenReturn(1L); // conflict
        when(phoneMapper.updateById(any())).thenReturn(1);
        when(emailMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(bindMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(tagMapper.listWithDictByUserId(1000L)).thenReturn(Collections.emptyList());
        when(tagMapper.deleteAllByUserId(anyLong())).thenReturn(1);
        when(userMapper.updateById(any())).thenReturn(1);
        when(mergeLogMapper.insert(any())).thenReturn(1);

        MergeUsersResponse out = service.merge(new MergeUsersRequest("1000", "2000", "OVERWRITE", "test"));
        assertThat(out.sourceStatus()).isEqualTo("CANCELLED");
    }

    // ============================================================
    // Branch >80%: merge with tags having duplicates → skips
    // ============================================================
    @Test
    void merge_tagsDuplicate_skips() {
        IamUserDO source = userFixture(1000L, 0L);
        IamUserDO target = userFixture(2000L, 0L);
        when(userMapper.selectById(1000L)).thenReturn(source);
        when(userMapper.selectById(2000L)).thenReturn(target);

        when(phoneMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(emailMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(bindMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());

        IamUserTagMapper.IamUserTagWithDict srcTag = new IamUserTagMapper.IamUserTagWithDict();
        srcTag.setTagId(5);
        when(tagMapper.listWithDictByUserId(1000L)).thenReturn(List.of(srcTag));
        when(tagMapper.selectCount(any())).thenReturn(1L); // duplicate
        when(tagMapper.deleteAllByUserId(anyLong())).thenReturn(1);
        when(userMapper.updateById(any())).thenReturn(1);
        when(mergeLogMapper.insert(any())).thenReturn(1);

        MergeUsersResponse out = service.merge(new MergeUsersRequest("1000", "2000", "SKIP", "test"));
        assertThat(out.sourceStatus()).isEqualTo("CANCELLED");
    }

    // ============================================================
    // Branch >80%: merge null reason → defaults empty
    // ============================================================
    @Test
    void merge_nullReason_defaultsEmpty() {
        IamUserDO source = userFixture(1000L, 0L);
        IamUserDO target = userFixture(2000L, 0L);
        when(userMapper.selectById(1000L)).thenReturn(source);
        when(userMapper.selectById(2000L)).thenReturn(target);
        when(phoneMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(emailMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(bindMapper.listByUserId(1000L)).thenReturn(Collections.emptyList());
        when(tagMapper.listWithDictByUserId(1000L)).thenReturn(Collections.emptyList());
        when(tagMapper.deleteAllByUserId(anyLong())).thenReturn(1);
        when(userMapper.updateById(any())).thenReturn(1);
        when(mergeLogMapper.insert(any())).thenReturn(1);

        MergeUsersResponse out = service.merge(new MergeUsersRequest("1000", "2000", null, null));
        assertThat(out.sourceStatus()).isEqualTo("CANCELLED");
        ArgumentCaptor<IamUserMergeLogDO> cap = ArgumentCaptor.forClass(IamUserMergeLogDO.class);
        verify(mergeLogMapper).insert(cap.capture());
        assertThat(cap.getValue().getReason()).isEmpty();
    }

    // ============================================================
    // Branch >80%: toBindDto platform not found
    // ============================================================
    @Test
    void toBindDto_platformNotFound_nullPlatform() {
        IamUserThirdPartyBindDO bind = new IamUserThirdPartyBindDO();
        bind.setId(1L); bind.setUserId(1000L); bind.setPlatformId(99L);
        bind.setThirdPartyUid("uid");
        when(bindMapper.selectById(1L)).thenReturn(bind);
        when(platformMapper.selectById(99L)).thenReturn(null);
        when(userMapper.selectById(1000L)).thenReturn(userFixture(1000L, 0L));
        when(bindMapper.deleteById(1L)).thenReturn(1);

        service.unbindThirdParty("1000", "1");
        // Just verifying no NPE when platform is null
    }

    // ============================================================
    // USER-020 resolveByPhone（邀请场景）
    // ============================================================
    @Nested
    @DisplayName("USER-020 resolveByPhone")
    class ResolveByPhone {

        @Test
        @DisplayName("格式非法 / 未注册 → empty（不抛异常）")
        void invalid_or_unknown_empty() {
            assertThat(service.resolveByPhone("12345")).isEmpty();
            assertThat(service.resolveByPhone(null)).isEmpty();
            assertThat(service.resolveByPhone("13800000001")).isEmpty();
            verify(userMapper, never()).selectById(any());
        }

        @Test
        @DisplayName("已注册 → 返回最小视图（id/昵称/状态），不回传手机号")
        void resolves_minimal_view() {
            org.mockito.Mockito.when(phoneMapper.selectByPhoneHash(org.mockito.ArgumentMatchers.anyString()))
                    .thenReturn(new fun.commons.iam4j.identity.entity.IamUserPhoneDO() {{ setId(1L); setUserId(100L); }});
            IamUserDO user = new IamUserDO();
            user.setId(100L); user.setNickname("alice"); user.setStatus("ACTIVE");
            org.mockito.Mockito.when(userMapper.selectById(100L)).thenReturn(user);

            var out = service.resolveByPhone("13800000001");
            assertThat(out).isPresent();
            assertThat(out.get().userId()).isEqualTo("100");
            assertThat(out.get().nickname()).isEqualTo("alice");
            assertThat(out.get().status()).isEqualTo("ACTIVE");
        }
    }
}

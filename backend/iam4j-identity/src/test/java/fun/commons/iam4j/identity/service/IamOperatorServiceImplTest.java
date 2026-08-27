package fun.commons.iam4j.identity.service.impl;

import fun.commons.framework4j.api.ApiCode;
import fun.commons.framework4j.web.ApiException;
import fun.commons.iam4j.identity.entity.IamOperatorDO;
import fun.commons.iam4j.identity.mapper.IamOperatorMapper;
import fun.commons.iam4j.identity.properties.IamAuthProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * IamOperatorServiceImpl — 操作员凭证认证 / 播种。
 *
 * <ul>
 *   <li>authenticate：无效 key → 10204；停用 → STATE_CONFLICT；有效 → 服务端固定角色 + markLogin</li>
 *   <li>seedFromConfig：operators 名单 insert-or-refresh 且不覆盖人工停用状态；
 *       旧版 operator-key 兼容播种 console-admin 全角色；异常不外抛</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("操作员凭证服务")
class IamOperatorServiceImplTest {

    @Mock
    IamOperatorMapper mapper;
    @Mock
    IamAuthProperties props;

    @InjectMocks
    IamOperatorServiceImpl service;

    private static final String KEY = "op-secret";
    /** 与实现同源对拍（不硬编码摘要） */
    private static final String HASH = IamOperatorServiceImpl.sha256Hex(KEY);

    private IamOperatorDO activeOp(String name, String rolesCsv) {
        IamOperatorDO op = new IamOperatorDO();
        op.setId(1L);
        op.setName(name);
        op.setRoles(rolesCsv);
        op.setStatus("ACTIVE");
        return op;
    }

    @Nested
    @DisplayName("authenticate")
    class Authenticate {

        @Test
        @DisplayName("空 key / 未知 key → 10204，且不回写登录时间")
        void invalid_key_10204() {
            assertThatThrownBy(() -> service.authenticate(" "))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getCode())
                    .isEqualTo(10204);

            when(mapper.selectByKeyHash(HASH)).thenReturn(null);
            assertThatThrownBy(() -> service.authenticate(KEY))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getCode())
                    .isEqualTo(10204);
            verify(mapper, never()).markLogin(any(), any());
        }

        @Test
        @DisplayName("停用凭证 → ApiCode.STATE_CONFLICT（非 10204）")
        void disabled_operator_conflict() {
            IamOperatorDO op = activeOp("bob", "ACCOUNT_ADMIN");
            op.setStatus("DISABLED");
            when(mapper.selectByKeyHash(HASH)).thenReturn(op);

            assertThatThrownBy(() -> service.authenticate(KEY))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getCode())
                    .isEqualTo(ApiCode.STATE_CONFLICT.getCode());
        }

        @Test
        @DisplayName("有效凭证 → 解析角色 CSV（去空项）并回写 last_login_at")
        void valid_operator_authenticates() {
            when(mapper.selectByKeyHash(HASH)).thenReturn(activeOp("alice", "SUPER_ADMIN, PLATFORM_ADMIN,,"));

            var out = service.authenticate(KEY);

            assertThat(out.id()).isEqualTo(1L);
            assertThat(out.name()).isEqualTo("alice");
            assertThat(out.roles()).containsExactly("SUPER_ADMIN", "PLATFORM_ADMIN");
            ArgumentCaptor<Long> idCap = ArgumentCaptor.forClass(Long.class);
            verify(mapper).markLogin(idCap.capture(), any());
            assertThat(idCap.getValue()).isEqualTo(1L);
        }

        @Test
        @DisplayName("角色集为空 → 默认 PLATFORM_ADMIN")
        void blank_roles_default_platform_admin() {
            when(mapper.selectByKeyHash(HASH)).thenReturn(activeOp("c", null));
            assertThat(service.authenticate(KEY).roles()).containsExactly("PLATFORM_ADMIN");
        }
    }

    @Nested
    @DisplayName("seedFromConfig")
    class Seed {

        @Test
        @DisplayName("新名单 + 旧单 key 均不存在 → 各插一行；console-admin 为全量角色")
        void inserts_new_and_legacy() {
            IamAuthProperties.OperatorSeed seed = new IamAuthProperties.OperatorSeed();
            seed.setName("alice");
            seed.setKey("k-alice");
            seed.setRoles(List.of("ACCOUNT_ADMIN"));
            when(props.getOperators()).thenReturn(List.of(seed));
            when(props.getOperatorKey()).thenReturn("legacy-key");
            when(mapper.selectByKeyHash(any())).thenReturn(null);

            service.seedFromConfig();

            ArgumentCaptor<IamOperatorDO> cap = ArgumentCaptor.forClass(IamOperatorDO.class);
            verify(mapper, times(2)).insert(cap.capture());
            List<IamOperatorDO> rows = cap.getAllValues();
            assertThat(rows).hasSize(2);
            assertThat(rows).extracting(IamOperatorDO::getName)
                    .containsExactlyInAnyOrder("alice", "console-admin");
            var legacy = rows.stream().filter(r -> r.getName().equals("console-admin")).findFirst().orElseThrow();
            assertThat(legacy.getRoles()).contains("SUPER_ADMIN", "PLATFORM_ADMIN", "ACCOUNT_ADMIN");
        }

        @Test
        @DisplayName("已存在且配置未变 → 不覆盖（含人工 DISABLED 状态不被复活）")
        void identical_row_untouched() {
            IamAuthProperties.OperatorSeed seed = new IamAuthProperties.OperatorSeed();
            seed.setName("alice");
            seed.setKey("k-alice");
            seed.setRoles(List.of("PLATFORM_ADMIN"));
            when(props.getOperators()).thenReturn(List.of(seed));
            when(props.getOperatorKey()).thenReturn("");
            IamOperatorDO existing = new IamOperatorDO();
            existing.setId(9L);
            existing.setName("alice");
            existing.setKeyHash(IamOperatorServiceImpl.sha256Hex("k-alice"));
            existing.setRoles("PLATFORM_ADMIN");
            existing.setStatus("DISABLED");
            when(mapper.selectByKeyHash(existing.getKeyHash())).thenReturn(existing);

            service.seedFromConfig();

            verify(mapper, never()).insert(any());
            verify(mapper, never()).updateById(any());
        }

        @Test
        @DisplayName("配置读取抛异常（如表缺失）→ 吞掉不阻断启动")
        void seeding_failure_swallowed() {
            when(props.getOperators()).thenThrow(new IllegalStateException("relation does not exist"));
            service.seedFromConfig(); // 不应抛出
            verifyNoInteractions(mapper);
        }
    }
}

package fun.commons.iam4j.identity.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import fun.commons.framework4j.api.ApiCode;
import fun.commons.framework4j.web.ApiException;
import fun.commons.iam4j.identity.entity.IamUserDO;
import fun.commons.iam4j.identity.mapper.IamUserEmailMapper;
import fun.commons.iam4j.identity.mapper.IamUserMapper;
import fun.commons.iam4j.identity.mapper.IamUserPhoneMapper;
import fun.commons.iam4j.identity.mapper.IamUserThirdPartyBindMapper;
import fun.commons.iam4j.identity.properties.IamRetentionProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * IamRetentionServiceImpl — 注销用户 PII 匿名化（P2-3）。
 *
 * <ul>
 *   <li>未启用 → STATE_CONFLICT；候选入参 cutoff=now-N 天、limit=batch-size</li>
 *   <li>匿名化：昵称/头像抹除 + 手机/邮箱/绑定三表物理删除 + updated_at 刷新（幂等）</li>
 *   <li>无候选 → 0 且不触碰子表</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("数据留存服务")
class IamRetentionServiceImplTest {

    @Mock IamUserMapper userMapper;
    @Mock IamUserPhoneMapper phoneMapper;
    @Mock IamUserEmailMapper emailMapper;
    @Mock IamUserThirdPartyBindMapper bindMapper;
    @Mock IamRetentionProperties props;

    @InjectMocks IamRetentionServiceImpl service;

    @BeforeEach
    void setUp() {
        // props 是 @Mock — 用 stub 而非 setter
        org.mockito.Mockito.lenient().when(props.getAnonymizeAfterDays()).thenReturn(90);
        org.mockito.Mockito.lenient().when(props.getBatchSize()).thenReturn(500);
        org.mockito.Mockito.lenient().when(props.isEnabled()).thenReturn(true);
    }

    private IamUserDO cancelled(long id) {
        IamUserDO u = new IamUserDO();
        u.setId(id);
        u.setNickname("张三");
        u.setAvatarUrl("http://a/x.png");
        u.setStatus("CANCELLED");
        return u;
    }

    @Test
    @DisplayName("未启用 → STATE_CONFLICT，不查不删")
    void disabled_conflict() {
        org.mockito.Mockito.when(props.isEnabled()).thenReturn(false);
        assertThatThrownBy(() -> service.anonymizeExpiredCancelledUsers())
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo(ApiCode.STATE_CONFLICT.getCode());
        verify(userMapper, never()).selectExpiredCancelled(any(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    @DisplayName("候选：cutoff=now-90d、limit=batchSize；命中后抹昵称头像 + 三表物理删除")
    void anonymizes_candidates() {
        when(userMapper.selectExpiredCancelled(any(OffsetDateTime.class), org.mockito.ArgumentMatchers.eq(500)))
                .thenReturn(List.of(cancelled(1L), cancelled(2L)));
        when(phoneMapper.delete(any())).thenReturn(1);
        when(emailMapper.delete(any())).thenReturn(1);
        when(bindMapper.delete(any())).thenReturn(1);

        int out = service.anonymizeExpiredCancelledUsers();

        assertThat(out).isEqualTo(2);
        ArgumentCaptor<IamUserDO> cap = ArgumentCaptor.forClass(IamUserDO.class);
        verify(userMapper, times(2)).updateById(cap.capture());
        for (IamUserDO patch : cap.getAllValues()) {
            assertThat(patch.getNickname()).isEqualTo("已注销用户");
            assertThat(patch.getAvatarUrl()).isEmpty();
        }
        // 每用户三张子表各一次物理删除
        verify(phoneMapper, times(2)).delete(any(Wrapper.class));
        verify(emailMapper, times(2)).delete(any(Wrapper.class));
        verify(bindMapper, times(2)).delete(any(Wrapper.class));
    }

    @Test
    @DisplayName("无候选 → 0，不触碰任何子表")
    void no_candidates_noop() {
        when(userMapper.selectExpiredCancelled(any(OffsetDateTime.class), org.mockito.ArgumentMatchers.eq(500)))
                .thenReturn(List.of());

        assertThat(service.anonymizeExpiredCancelledUsers()).isZero();
        verify(phoneMapper, never()).delete(any(Wrapper.class));
        verify(emailMapper, never()).delete(any(Wrapper.class));
        verify(bindMapper, never()).delete(any(Wrapper.class));
        verify(userMapper, never()).updateById(any());
    }
}

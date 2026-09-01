package fun.commons.iam4j.identity.service.impl;

import fun.commons.framework4j.api.ApiCode;
import fun.commons.framework4j.web.ApiException;
import fun.commons.iam4j.identity.dto.PlatformCredentialDto;
import fun.commons.iam4j.identity.entity.IamPlatformCredentialDO;
import fun.commons.iam4j.identity.mapper.IamPlatformCredentialMapper;
import org.junit.jupiter.api.DisplayName;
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
import static org.mockito.Mockito.when;

/**
 * IamPlatformCredentialServiceImpl — 签发 / 轮换 / 吊销安全语义。
 *
 * <ul>
 *   <li>issue：已有 ACTIVE → STATE_CONFLICT；secret 只返回一次且库存 hash</li>
 *   <li>rotate：吊销旧 + 新签（rotated_from_id 链、scopes/callback 沿袭）</li>
 *   <li>revoke：不存在 → NOT_FOUND；已吊销 → STATE_CONFLICT</li>
 *   <li>scopes 归一化（去空白/去重/空→read）</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("平台接入凭证服务")
class IamPlatformCredentialServiceImplTest {

    @Mock
    IamPlatformCredentialMapper mapper;
    @Mock
    fun.commons.iam4j.identity.kms.KmsClient kmsClient;

    @InjectMocks
    IamPlatformCredentialServiceImpl service;

    private IamPlatformCredentialDO active(Long id, Long platformId) {
        IamPlatformCredentialDO row = new IamPlatformCredentialDO();
        row.setId(id);
        row.setPlatformId(platformId);
        row.setAccessKey("pk_old");
        row.setSecretHash(IamPlatformCredentialServiceImpl.sha256Hex("sk_old"));
        row.setScopes("read,user:write");
        row.setCallbackDomains("a.com,b.com");
        row.setStatus(IamPlatformCredentialDO.STATUS_ACTIVE);
        return row;
    }

    @Test
    @DisplayName("签发：secret 明文返回一次，库存 SHA-256，access_key 前缀 pk_")
    void issue_returns_secret_once() {
        when(kmsClient.getAesKey()).thenAnswer(inv -> new fun.commons.iam4j.identity.kms.LocalKmsClient().getAesKey());
        when(mapper.selectActiveByPlatform(9L)).thenReturn(null);

        var dto = service.issue(9L, new PlatformCredentialDto.IssueRequest("read , account:write ,", "a.com"), 7L);

        assertThat(dto.secret()).startsWith("sk_").hasSize(3 + 48);
        assertThat(dto.accessKey()).startsWith("pk_");
        assertThat(dto.scopes()).isEqualTo("read,account:write");
        assertThat(dto.status()).isEqualTo("ACTIVE");

        ArgumentCaptor<IamPlatformCredentialDO> cap = ArgumentCaptor.forClass(IamPlatformCredentialDO.class);
        verify(mapper).insert(cap.capture());
        assertThat(cap.getValue().getSecretHash())
                .isEqualTo(IamPlatformCredentialServiceImpl.sha256Hex(dto.secret()));
        assertThat(cap.getValue().getCreatedBy()).isEqualTo(7L);
    }

    @Test
    @DisplayName("签发：已有 ACTIVE 凭证 → STATE_CONFLICT（强制走轮换）")
    void issue_rejected_when_active_exists() {
        when(mapper.selectActiveByPlatform(9L)).thenReturn(active(1L, 9L));
        assertThatThrownBy(() -> service.issue(9L,
                new PlatformCredentialDto.IssueRequest("read", ""), 7L))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo(ApiCode.STATE_CONFLICT.getCode());
        verify(mapper, never()).insert(any());
    }

    @Test
    @DisplayName("轮换：旧 REVOKED + 新 ACTIVE 沿袭 scopes/callback，rotated_from_id 指向旧行")
    void rotate_revokes_old_and_links() {
        when(kmsClient.getAesKey()).thenAnswer(inv -> new fun.commons.iam4j.identity.kms.LocalKmsClient().getAesKey());
        IamPlatformCredentialDO old = active(5L, 9L);
        when(mapper.selectById(5L)).thenReturn(old);

        var dto = service.rotate(5L, 7L);

        assertThat(old.getStatus()).isEqualTo("REVOKED");
        verify(mapper).updateById(old);
        ArgumentCaptor<IamPlatformCredentialDO> cap = ArgumentCaptor.forClass(IamPlatformCredentialDO.class);
        verify(mapper).insert(cap.capture());
        IamPlatformCredentialDO created = cap.getValue();
        assertThat(created.getRotatedFromId()).isEqualTo(5L);
        assertThat(created.getScopes()).isEqualTo("read,user:write");
        assertThat(created.getCallbackDomains()).isEqualTo("a.com,b.com");
        assertThat(dto.secret()).startsWith("sk_");
    }

    @Test
    @DisplayName("吊销：不存在 → NOT_FOUND；重复吊销 → STATE_CONFLICT")
    void revoke_state_guards() {
        when(mapper.selectById(404L)).thenReturn(null);
        assertThatThrownBy(() -> service.revoke(404L, 7L))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo(ApiCode.NOT_FOUND.getCode());

        IamPlatformCredentialDO revoked = active(6L, 9L);
        revoked.setStatus(IamPlatformCredentialDO.STATUS_REVOKED);
        when(mapper.selectById(6L)).thenReturn(revoked);
        assertThatThrownBy(() -> service.revoke(6L, 7L))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo(ApiCode.STATE_CONFLICT.getCode());
        verify(mapper, times(0)).updateById(any());
    }

    @Test
    @DisplayName("列表：不暴露 secret（恒为 null）")
    void list_never_exposes_secret() {
        when(mapper.listByPlatform(9L)).thenReturn(List.of(active(1L, 9L)));
        assertThat(service.listByPlatform(9L).get(0).secret()).isNull();
    }
}

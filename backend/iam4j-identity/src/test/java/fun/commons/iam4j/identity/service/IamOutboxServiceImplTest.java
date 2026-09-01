package fun.commons.iam4j.identity.service.impl;

import fun.commons.framework4j.api.ApiCode;
import fun.commons.framework4j.web.ApiException;
import fun.commons.iam4j.identity.entity.IamEventOutboxDO;
import fun.commons.iam4j.identity.entity.IamWebhookSubscriberDO;
import fun.commons.iam4j.identity.mapper.IamEventOutboxMapper;
import fun.commons.iam4j.identity.mapper.IamWebhookSubscriberMapper;
import fun.commons.iam4j.identity.properties.IamOutboxProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * IamOutboxServiceImpl — record/dispatch 安全语义（P1-1）。
 *
 * <ul>
 *   <li>record：disabled no-op；enabled 落 PENDING 且 payload 含事件契约字段</li>
 *   <li>dispatch：disabled STATE_CONFLICT；无订阅者 → DELIVERED(no subscriber)；
 *       全成功 → DELIVERED + 签名头；失败 → retry+退避；超限 → DEAD；events CSV 过滤</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("事件外发服务")
class IamOutboxServiceImplTest {

    @Mock IamEventOutboxMapper outboxMapper;
    @Mock IamWebhookSubscriberMapper subscriberMapper;
    @Mock IamOutboxProperties props;
    @Mock RestTemplate restTemplate;

    @InjectMocks IamOutboxServiceImpl service;

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.lenient().when(props.isEnabled()).thenReturn(true);
        org.mockito.Mockito.lenient().when(props.getBatchSize()).thenReturn(50);
        org.mockito.Mockito.lenient().when(props.getMaxRetry()).thenReturn(5);
        org.mockito.Mockito.lenient().when(props.getBackoffBaseMs()).thenReturn(30_000L);
    }

    private IamWebhookSubscriberDO subscriber(String events) {
        IamWebhookSubscriberDO s = new IamWebhookSubscriberDO();
        s.setId(1L); s.setName("sub-a"); s.setUrl("https://hook.example/cb");
        s.setSecret("sec"); s.setEvents(events); s.setIsActive(true);
        s.setAccessKey("ak_sub_a");
        return s;
    }

    private IamEventOutboxDO due(Long id, String type, int retry) {
        IamEventOutboxDO e = new IamEventOutboxDO();
        e.setId(id); e.setEventType(type);
        e.setAggregateType("user"); e.setAggregateId("100");
        e.setPayloadJson("{\"type\":\"" + type + "\"}");
        e.setStatus(IamEventOutboxDO.STATUS_PENDING);
        e.setRetryCount(retry);
        e.setNextAttemptAt(OffsetDateTime.now().minusSeconds(1));
        return e;
    }

    @Test
    @DisplayName("record：disabled → no-op")
    void record_disabled_noop() {
        when(props.isEnabled()).thenReturn(false);
        service.record("user.created", "user", "1", Map.of());
        verify(outboxMapper, never()).insert(any());
    }

    @Test
    @DisplayName("record：enabled → PENDING，payload 含 type/aggregate/occurred_at")
    void record_writes_pending() {
        service.record("user.created", "user", "100", Map.of("nickname", "alice"));
        ArgumentCaptor<IamEventOutboxDO> cap = ArgumentCaptor.forClass(IamEventOutboxDO.class);
        verify(outboxMapper).insert(cap.capture());
        IamEventOutboxDO row = cap.getValue();
        assertThat(row.getStatus()).isEqualTo("PENDING");
        assertThat(row.getPayloadJson()).contains("\"user.created\"").contains("alice").contains("occurred_at");
    }

    @Test
    @DisplayName("dispatch：disabled → STATE_CONFLICT")
    void dispatch_disabled_conflict() {
        when(props.isEnabled()).thenReturn(false);
        assertThatThrownBy(() -> service.dispatchBatch())
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo(ApiCode.STATE_CONFLICT.getCode());
    }

    @Test
    @DisplayName("无匹配订阅者 → DELIVERED（last_error=no subscriber），不发 HTTP")
    void no_subscriber_marks_delivered() {
        when(outboxMapper.selectDue(any(OffsetDateTime.class), eq(50)))
                .thenReturn(List.of(due(1L, "user.created", 0)));
        when(outboxMapper.claimForDispatch(eq(1L), eq(0), any(OffsetDateTime.class), eq(600_000L))).thenReturn(1);
        when(subscriberMapper.selectActive()).thenReturn(List.of(subscriber("account.created")));

        assertThat(service.dispatchBatch()).isEqualTo(1);

        verify(restTemplate, never()).postForEntity(anyString(), any(), eq(String.class));
        ArgumentCaptor<IamEventOutboxDO> cap = ArgumentCaptor.forClass(IamEventOutboxDO.class);
        verify(outboxMapper).transition(eq(1L), cap.capture());
        assertThat(cap.getValue().getStatus()).isEqualTo("DELIVERED");
        assertThat(cap.getValue().getLastError()).isEqualTo("no subscriber");
    }

    @Test
    @DisplayName("投递成功 → DELIVERED；请求带签名三头")
    void dispatch_success_signed() {
        when(outboxMapper.selectDue(any(OffsetDateTime.class), eq(50)))
                .thenReturn(List.of(due(2L, "user.created", 0)));
        when(outboxMapper.claimForDispatch(eq(2L), eq(0), any(OffsetDateTime.class), eq(600_000L))).thenReturn(1);
        when(subscriberMapper.selectActive()).thenReturn(List.of(subscriber("user.created,membership.invited")));
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenReturn(new ResponseEntity<>("ok", HttpStatus.OK));

        assertThat(service.dispatchBatch()).isEqualTo(1);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<String>> httpCap = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).postForEntity(eq("https://hook.example/cb"), httpCap.capture(), eq(String.class));
        var headers = httpCap.getValue().getHeaders();
        // mc-java-security §6：X-Signature=BASE64(HMAC_SHA256(secret, METHOD\nPATH\nTS\nNONCE\nBODY_MD5))
        assertThat(headers.get("X-Signature")).isNotEmpty();
        assertThat(headers.get("X-Access-Key")).containsExactly("ak_sub_a");
        assertThat(headers.get("X-Timestamp")).isNotEmpty();
        assertThat(headers.get("X-Nonce")).isNotEmpty();
        assertThat(headers.get("X-Iam-Event-Type")).containsExactly("user.created");
        // 请求体未被改动，MD5 可由订阅方复算
        assertThat(httpCap.getValue().getBody()).contains("user.created");

        ArgumentCaptor<IamEventOutboxDO> cap = ArgumentCaptor.forClass(IamEventOutboxDO.class);
        verify(outboxMapper).transition(eq(2L), cap.capture());
        assertThat(cap.getValue().getStatus()).isEqualTo("DELIVERED");
        assertThat(cap.getValue().getDeliveredAt()).isNotNull();
    }

    @Test
    @DisplayName("CAS 认领失败（其他实例已认领）→ 跳过且不发 HTTP")
    void cas_claim_lost_skips() {
        when(outboxMapper.selectDue(any(OffsetDateTime.class), eq(50)))
                .thenReturn(List.of(due(9L, "user.created", 0)));
        when(outboxMapper.claimForDispatch(eq(9L), eq(0), any(OffsetDateTime.class), eq(600_000L))).thenReturn(0);
        when(subscriberMapper.selectActive()).thenReturn(List.of(subscriber("*")));

        assertThat(service.dispatchBatch()).isZero();
        verify(restTemplate, never()).postForEntity(anyString(), any(), eq(String.class));
        verify(outboxMapper, never()).transition(any(), any());
    }

    @Test
    @DisplayName("投递失败 → retry_count+1 + 指数退避；超限 → DEAD")
    void dispatch_failure_backoff_then_dead() {
        when(subscriberMapper.selectActive()).thenReturn(List.of(subscriber("*")));
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenThrow(new RestClientException("conn refused"));
        when(outboxMapper.claimForDispatch(any(), org.mockito.ArgumentMatchers.anyInt(),
                any(OffsetDateTime.class), org.mockito.ArgumentMatchers.eq(600_000L))).thenReturn(1);

        // 首败：retry 0→1，退避 30s
        when(outboxMapper.selectDue(any(OffsetDateTime.class), eq(50)))
                .thenReturn(List.of(due(3L, "user.created", 0)));
        service.dispatchBatch();
        ArgumentCaptor<IamEventOutboxDO> cap1 = ArgumentCaptor.forClass(IamEventOutboxDO.class);
        verify(outboxMapper).transition(eq(3L), cap1.capture());
        assertThat(cap1.getValue().getStatus()).isEqualTo("PENDING");
        assertThat(cap1.getValue().getRetryCount()).isEqualTo(1);
        assertThat(cap1.getValue().getNextAttemptAt()).isAfter(OffsetDateTime.now().plusSeconds(29));

        // 第 5 次（retry=4 失败）→ DEAD
        IamEventOutboxDO dying = due(4L, "user.created", 4);
        when(outboxMapper.selectDue(any(OffsetDateTime.class), eq(50))).thenReturn(List.of(dying));
        service.dispatchBatch();
        ArgumentCaptor<IamEventOutboxDO> cap2 = ArgumentCaptor.forClass(IamEventOutboxDO.class);
        verify(outboxMapper).transition(eq(4L), cap2.capture());
        assertThat(cap2.getValue().getStatus()).isEqualTo("DEAD");
        assertThat(cap2.getValue().getLastError()).contains("conn refused");
    }
}

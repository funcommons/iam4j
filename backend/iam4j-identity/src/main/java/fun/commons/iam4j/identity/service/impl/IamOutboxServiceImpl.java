package fun.commons.iam4j.identity.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import fun.commons.iam4j.identity.dto.ErrorCode;
import fun.commons.iam4j.identity.entity.IamEventOutboxDO;
import fun.commons.iam4j.identity.entity.IamWebhookSubscriberDO;
import fun.commons.iam4j.identity.exception.IamBizException;
import fun.commons.iam4j.identity.mapper.IamEventOutboxMapper;
import fun.commons.iam4j.identity.mapper.IamWebhookSubscriberMapper;
import fun.commons.iam4j.identity.properties.IamOutboxProperties;
import fun.commons.iam4j.identity.service.IamOutboxService;
import fun.commons.framework4j.signature.util.SignatureUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class IamOutboxServiceImpl implements IamOutboxService {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final IamEventOutboxMapper outboxMapper;
    private final IamWebhookSubscriberMapper subscriberMapper;
    private final IamOutboxProperties properties;
    private final RestTemplate restTemplate;

    public IamOutboxServiceImpl(IamEventOutboxMapper outboxMapper,
                                IamWebhookSubscriberMapper subscriberMapper,
                                IamOutboxProperties properties,
                                @Qualifier("identityRestTemplate") RestTemplate restTemplate) {
        this.outboxMapper = outboxMapper;
        this.subscriberMapper = subscriberMapper;
        this.properties = properties;
        this.restTemplate = restTemplate;
    }

    // ============================================================
    // record — 与业务同事务写入 PENDING（disabled 时 no-op）
    // ============================================================
    @Override
    public void record(String eventType, String aggregateType, String aggregateId, Map<String, Object> data) {
        if (!properties.isEnabled()) return;

        IamEventOutboxDO row = new IamEventOutboxDO();
        row.setEventType(eventType);
        row.setAggregateType(aggregateType);
        row.setAggregateId(aggregateId);
        row.setPayloadJson(toJson(Map.of(
                "type", eventType,
                "aggregate", Map.of("type", aggregateType, "id", aggregateId),
                "data", data == null ? Map.of() : data,
                "occurred_at", OffsetDateTime.now().toString())));
        row.setStatus(IamEventOutboxDO.STATUS_PENDING);
        row.setRetryCount(0);
        row.setNextAttemptAt(OffsetDateTime.now());
        outboxMapper.insert(row);
    }

    // ============================================================
    // dispatch — 签名外发 + 退避重试 / DEAD
    // ============================================================
    @Override
    public int dispatchBatch() {
        if (!properties.isEnabled()) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "outbox");
        }
        List<IamEventOutboxDO> due =
                outboxMapper.selectDue(OffsetDateTime.now(), properties.getBatchSize());
        if (due.isEmpty()) return 0;

        List<IamWebhookSubscriberDO> subscribers = subscriberMapper.selectActive();
        int processed = 0;
        for (IamEventOutboxDO event : due) {
            if (deliver(event, subscribers)) processed++;
        }
        return processed;
    }

    /** @return true=本实例认领并处理；false=CAS 认领失败（其他实例持有），不计数 */
    private boolean deliver(IamEventOutboxDO event, List<IamWebhookSubscriberDO> subscribers) {
        // CAS 认领：多实例并发 dispatch 只有一个赢者（借鉴 benefit4j OutboxPublisher）
        if (outboxMapper.claimForDispatch(event.getId(), event.getRetryCount(),
                OffsetDateTime.now(), 600_000L) == 0) {
            return false; // 已被其他实例认领
        }
        List<IamWebhookSubscriberDO> matched = subscribers.stream()
                .filter(s -> "*".equals(s.getEvents()) || List.of(s.getEvents().split(",")).contains(event.getEventType()))
                .toList();

        if (matched.isEmpty()) {
            // 无订阅者 = 无需外发，直接置 DELIVERED 防止事件永久滞留 PENDING
            IamEventOutboxDO patch = new IamEventOutboxDO();
            patch.setStatus(IamEventOutboxDO.STATUS_DELIVERED);
            patch.setDeliveredAt(OffsetDateTime.now());
            patch.setLastError("no subscriber");
            outboxMapper.transition(event.getId(), patch);
            return true;
        }

        String firstError = null;
        for (IamWebhookSubscriberDO sub : matched) {
            try {
                post(sub, event);
            } catch (RuntimeException e) {
                log.warn("[outbox] deliver event={} to {} failed: {}", event.getId(), sub.getName(), e.getMessage());
                if (firstError == null) firstError = e.getMessage();
            }
        }

        OffsetDateTime now = OffsetDateTime.now();
        IamEventOutboxDO patch = new IamEventOutboxDO();
        if (firstError == null) {
            patch.setStatus(IamEventOutboxDO.STATUS_DELIVERED);
            patch.setDeliveredAt(now);
        } else {
            int retry = event.getRetryCount() == null ? 0 : event.getRetryCount();
            if (retry + 1 >= properties.getMaxRetry()) {
                patch.setStatus(IamEventOutboxDO.STATUS_DEAD);
            } else {
                patch.setStatus(IamEventOutboxDO.STATUS_PENDING);
                long backoff = properties.getBackoffBaseMs() * (1L << retry);
                patch.setNextAttemptAt(now.plus(backoff, ChronoUnit.MILLIS));
            }
            patch.setRetryCount(retry + 1);
            patch.setLastError(firstError);
        }
        outboxMapper.transition(event.getId(), patch);
        return true;
    }

    /**
     * 按 mc-java-security §6 规范签名投递：
     * 签名串 = POST\nPATH\nTIMESTAMP\nNONCE\nBODY_MD5（SignatureUtil.buildStringToSign），
     * 签名 = BASE64(HMAC_SHA256(secret, 签名串))（SignatureUtil.sign，BASE64 输出）。
     */
    private void post(IamWebhookSubscriberDO sub, IamEventOutboxDO event) {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String nonce = java.util.UUID.randomUUID().toString();
        String path = java.net.URI.create(sub.getUrl()).getPath();
        String bodyMd5 = org.springframework.util.DigestUtils.md5DigestAsHex(
                event.getPayloadJson().getBytes(StandardCharsets.UTF_8));

        String stringToSign = SignatureUtil.buildStringToSign("POST", path, timestamp, nonce, bodyMd5);
        String signature = SignatureUtil.sign(sub.getSecret(), stringToSign);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Access-Key", sub.getAccessKey());
        headers.set("X-Timestamp", timestamp);
        headers.set("X-Nonce", nonce);
        headers.set("X-Signature", signature);
        headers.set("X-Iam-Event-Type", event.getEventType());

        ResponseEntity<String> resp = restTemplate.postForEntity(
                sub.getUrl(), new HttpEntity<>(event.getPayloadJson(), headers), String.class);
        if (!resp.getStatusCode().is2xxSuccessful()) {
            throw new RestClientException("subscriber responded " + resp.getStatusCode().value());
        }
    }

    private static String toJson(Map<String, Object> payload) {
        try {
            return JSON.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("outbox payload serialize failed", e);
        }
    }
}

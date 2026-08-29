package fun.commons.iam4j.identity.service;

import java.util.Map;

/**
 * 事务性发件箱（P1-1 Outbox 最小方案）。
 *
 * <p>record() 由域服务在与业务<b>同一事务</b>内调用（iam4j.outbox.enabled=false 时 no-op）；
 * dispatch() 由运维端点驱动（部署侧 crontab），对每个匹配订阅者以
 * {@code HMAC-SHA256(secret, timestamp + "." + body)} 签名 POST
 * （头：X-Iam-Timestamp / X-Iam-Signature / X-Iam-Event-Type）。
 */
public interface IamOutboxService {

    /**
     * 记录领域事件（与业务同事务；disabled 时 no-op）。
     *
     * @param data 事件数据快照（值须为 String/Number/Boolean/null，避免序列化歧义）
     */
    void record(String eventType, String aggregateType, String aggregateId, Map<String, Object> data);

    /**
     * 投递一批到期事件。
     *
     * @return 处理条数（含成功与进入重试/DEAD 的）
     * @throws fun.commons.iam4j.identity.exception.IamBizException 未启用时 STATE_CONFLICT
     */
    int dispatchBatch();
}

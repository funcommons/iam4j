package fun.commons.iam4j.identity.schedule;

import fun.commons.iam4j.identity.properties.IamOutboxProperties;
import fun.commons.iam4j.identity.service.IamOutboxService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Outbox 内置调度器（可选）— iam4j.outbox.internal-scheduler=true 时才注册。
 *
 * <p>两种驱动方式二选一：
 * <ul>
 *   <li>内置调度（本类，fixedDelay 可配 iam4j.outbox.dispatch-interval-ms，默认 60s）；</li>
 *   <li>外部 crontab 调 POST /v1/admin/outbox/dispatch（默认推荐，调度策略归部署侧）。</li>
 * </ul>
 * outbox 总开关关闭时静默跳过（不刷告警日志）。
 */
@Slf4j
@Configuration
@EnableScheduling
public class IamOutboxInternalScheduler {

    private final IamOutboxService outboxService;
    private final IamOutboxProperties properties;

    public IamOutboxInternalScheduler(@Autowired(required = false) IamOutboxService outboxService,
                                      IamOutboxProperties properties) {
        this.outboxService = outboxService;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${iam4j.outbox.dispatch-interval-ms:60000}")
    public void dispatchDue() {
        if (!properties.isEnabled() || outboxService == null) return;
        try {
            int n = outboxService.dispatchBatch();
            if (n > 0) log.info("[outbox] dispatched {} events", n);
        } catch (RuntimeException e) {
            log.warn("[outbox] dispatch tick failed: {}", e.getMessage());
        }
    }
}

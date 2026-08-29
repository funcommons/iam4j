package fun.commons.iam4j.identity.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 事件外发配置（P1-1 Outbox 最小方案）— prefix {@code iam4j.outbox}。
 *
 * <p>默认关闭：record() 变 no-op、dispatch 端点拒绝。投递调度不在应用内内置定时器，
 * 由部署侧 crontab 周期调 POST /v1/admin/outbox/dispatch。
 */
@Data
@ConfigurationProperties(prefix = "iam4j.outbox")
public class IamOutboxProperties {

    /** 总开关：false 时 record() no-op、dispatch 拒绝 */
    private boolean enabled = false;

    /** 单次投递批大小 */
    private int batchSize = 50;

    /** 最大重试次数，超过置 DEAD */
    private int maxRetry = 5;

    /** 首次重试退避基数（ms），此后指数 ×2：30s/60s/120s/240s/480s */
    private long backoffBaseMs = 30_000L;
}

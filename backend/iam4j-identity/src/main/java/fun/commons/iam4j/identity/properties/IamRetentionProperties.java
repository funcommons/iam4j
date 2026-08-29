package fun.commons.iam4j.identity.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 数据留存策略（P2-3）— 注销用户 PII 匿名化。
 *
 * <p>默认关闭：合规参数（留存天数）属业务拍板项，启用需显式配置。
 * 触发方式：运维手动调 POST /v1/admin/retention/anonymize-cancelled
 * （SUPER_ADMIN），不做内置定时——调度策略（cron/频率）交由部署侧决定。
 */
@Data
@ConfigurationProperties(prefix = "iam4j.retention")
public class IamRetentionProperties {

    /** 是否启用匿名化端点（默认关闭） */
    private boolean enabled = false;

    /** 注销满 N 天后可匿名化（默认 90） */
    private int anonymizeAfterDays = 90;

    /** 单批最大处理条数（防一次性大事务） */
    private int batchSize = 500;
}

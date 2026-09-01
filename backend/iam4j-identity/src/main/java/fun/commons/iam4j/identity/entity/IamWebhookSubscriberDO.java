package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * Webhook 订阅者 — 对应 iami_webhook_subscriber（V9）。
 *
 * <p>v1 经配置/SQL 维护（无管理界面）；events 为 CSV 白名单或 '*'。
 */
@Getter
@Setter
@TableName("iami_webhook_subscriber")
public class IamWebhookSubscriberDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String url;
    private String secret;
    private String events;
    /** X-Access-Key 标识（签名校验方定位密钥） */
    private String accessKey;
    private Boolean isActive;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}

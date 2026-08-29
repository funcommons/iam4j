package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import fun.commons.iam4j.identity.handler.JsonbTypeHandler;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * 事务性发件箱事件 — 对应 iami_event_outbox（V9）。
 *
 * <p>域服务与业务同一事务写入 PENDING；投递器外发成功置 DELIVERED，
 * 失败退避重试（next_attempt_at），超 max-retry 置 DEAD。
 */
@Getter
@Setter
@TableName(value = "iami_event_outbox", autoResultMap = true)
public class IamEventOutboxDO {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_DELIVERED = "DELIVERED";
    public static final String STATUS_DEAD = "DEAD";

    @TableId(type = IdType.AUTO)
    private Long id;
    /** 事件类型：user.created / account.status_changed / membership.role_changed … */
    private String eventType;
    private String aggregateType;
    private String aggregateId;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String payloadJson;

    private String status;
    private Integer retryCount;
    private OffsetDateTime nextAttemptAt;
    private String lastError;
    private OffsetDateTime createdAt;
    private OffsetDateTime deliveredAt;
}

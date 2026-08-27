package fun.commons.iam4j.identity.entity;

import fun.commons.iam4j.identity.handler.JsonbTypeHandler;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * 账户变更审计 — iami_account_change_log。
 * <p>action 受 DB CHECK 约束：TYPE_UPGRADE / NAME_CHANGE / STATUS_CHANGE / OTHER。
 * before_value / after_value 存 JSONB 快照。
 */
@Getter
@Setter
@TableName(value = "iami_account_change_log", autoResultMap = true)
public class IamAccountChangeLogDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long accountId;
    private String changeType;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String beforeValue;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String afterValue;

    private Long operatorId;
    private String reason;
    private OffsetDateTime createdAt;
}

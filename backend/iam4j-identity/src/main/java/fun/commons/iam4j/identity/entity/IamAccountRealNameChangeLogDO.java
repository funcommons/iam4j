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
 * 账户实名变更历史 — iami_account_real_name_change_log。
 *
 * <p>action 受 DB CHECK 约束：LEGAL_PERSON / FULL_NAME / CREDIT_NO / BUSINESS_SCOPE。
 * <p>approval_status 受 DB CHECK：PENDING / APPROVED / REJECTED。
 * <p>attachments JSONB；dual-confirm payload 存 before_value/after_value。
 */
@Getter
@Setter
@TableName(value = "iami_account_real_name_change_log", autoResultMap = true)
public class IamAccountRealNameChangeLogDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long accountId;
    private String changeType;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String beforeValue;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String afterValue;

    private Long operatorId;
    private Long approverId;
    private String approvalStatus;
    private OffsetDateTime approvalAt;
    private String reason;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String attachments;

    private OffsetDateTime createdAt;
}

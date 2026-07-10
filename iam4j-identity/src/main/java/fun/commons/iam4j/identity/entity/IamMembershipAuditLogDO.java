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
 * 成员关系审计 — iami_membership_audit_log（V3 新增）。
 * <p>action 受 DB CHECK 约束：INVITE/ACCEPT/REJECT/SUSPEND/RESUME/REMOVE/LEAVE/ROLE_CHANGE。
 */
@Getter
@Setter
@TableName(value = "iami_membership_audit_log", autoResultMap = true)
public class IamMembershipAuditLogDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long membershipId;
    private Long accountId;
    private Long userId;
    private String action;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String beforeValue;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String afterValue;

    private Long operatorId;
    private String reason;
    private OffsetDateTime createdAt;
}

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
 * 三方平台变更审计 — 对应 iami_platform_audit_log。
 *
 * <p>beforeValue / afterValue 存全行 JSON 快照（不含 platform_ext 明文 → 替换为
 * {@code {hasPlatformExt, platformExtSize}} 摘要），与 iami_account_change_log 风格一致。
 *
 * <p>action 受 DB CHECK 约束：CREATE / UPDATE / ACTIVATE / DEACTIVATE / DELETE。
 */
@Getter
@Setter
@TableName(value = "iami_platform_audit_log", autoResultMap = true)
public class IamPlatformAuditLogDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long platformId;
    private String action;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String beforeValue;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String afterValue;

    private Long operatorId;
    private String operatorIp;
    private OffsetDateTime createdAt;
}

package fun.commons.iam4j.identity.entity;

import fun.commons.iam4j.identity.handler.JsonbTypeHandler;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

@Getter
@Setter
@TableName(value = "iami_user_merge_log", autoResultMap = true)
public class IamUserMergeLogDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long sourceUserId;
    private Long targetUserId;
    private String conflictStrategy;
    private Integer mergedPhones;
    private Integer mergedEmails;
    private Integer mergedBinds;
    private Integer mergedMemberships;

    /** PG JSONB 列 — 必须用 {@link JsonbTypeHandler}（setObject Types.OTHER），不能用 JacksonTypeHandler（写 varchar） */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String skippedConflicts;

    private String reason;
    private Long operatorId;
    private OffsetDateTime createdAt;
}
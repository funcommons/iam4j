package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/** 成员关系 — iami_membership。status: PENDING/ACTIVE/SUSPENDED/REMOVED/REJECTED */
@Getter
@Setter
@TableName(value = "iami_membership", autoResultMap = true)
public class IamMembershipDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long accountId;
    private Long userId;
    private Long roleId;
    private String status;
    private Long invitedBy;
    private String remark;
    private OffsetDateTime joinedAt;
    private OffsetDateTime leftAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    @TableLogic(value = "false", delval = "true")
    @TableField(select = false)
    private Boolean isDeleted;
}

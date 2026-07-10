package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/** 账户角色 — iami_account_role。account_id=0 是系统角色，>0 是账户自定义 */
@Getter
@Setter
@TableName(value = "iami_account_role", autoResultMap = true)
public class IamAccountRoleDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long accountId;
    private String name;
    private String displayName;
    private Boolean isSystem;
    private Integer sortOrder;
    private OffsetDateTime createdAt;

    @TableLogic(value = "false", delval = "true")
    @TableField(select = false)
    private Boolean isDeleted;
}

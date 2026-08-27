package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

@Getter
@Setter
@TableName("iami_user_email")
public class IamUserEmailDO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long userId;
    private String email;
    private Boolean isPrimary;
    private OffsetDateTime createdAt;

    @TableLogic(value = "false", delval = "true")
    @TableField(select = false)
    private Boolean isDeleted;
}